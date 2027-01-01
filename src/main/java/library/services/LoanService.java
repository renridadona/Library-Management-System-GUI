package main.java.library.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import main.java.library.daos.JdbcBookCopyDao;
import main.java.library.daos.JdbcLoanDao;
import main.java.library.daos.JdbcMemberDao;
import main.java.library.daos.JdbcStaffDao;
import main.java.library.daos.JdbcUserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.BookCopyDao;
import main.java.library.interfaces.LoanDao;
import main.java.library.interfaces.MemberDao;
import main.java.library.interfaces.StaffDao;
import main.java.library.interfaces.UserDao;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;
import main.java.library.models.loans.Loan;
import main.java.library.models.loans.LoanStatus;
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.utils.LibrarySettings;

/**
 * Circulation use cases. Checkout and return writes are revalidated atomically
 * by {@link LoanDao}.
 */
public final class LoanService {

    private static final LocalTime DUE_TIME = LocalTime.of(23, 59, 59, 999_999_000);

    private final LoanDao loanDao;
    private final BookCopyDao bookCopyDao;
    private final UserDao userDao;
    private final MemberDao memberDao;
    private final StaffDao staffDao;
    private final int memberLoanDays;
    private final int staffLoanDays;
    private final Clock clock;

    public LoanService() {
        this(new JdbcLoanDao(), new JdbcBookCopyDao(), new JdbcUserDao(), new JdbcMemberDao(), new JdbcStaffDao(),
                LibrarySettings.DEFAULT_MEMBER_LOAN_DAYS, LibrarySettings.DEFAULT_STAFF_LOAN_DAYS,
                Clock.systemDefaultZone());
    }

    /**
     * Creates a service with application-configurable calendar-day durations.
     * The due date is the end of the local calendar day after the configured
     * period.
     */
    public LoanService(LoanDao loanDao, BookCopyDao bookCopyDao, UserDao userDao,
            MemberDao memberDao, StaffDao staffDao,
            int memberLoanDays, int staffLoanDays) {
        this(loanDao, bookCopyDao, userDao, memberDao, staffDao,
                memberLoanDays, staffLoanDays, Clock.systemDefaultZone());
    }

    public LoanService(LoanDao loanDao, BookCopyDao bookCopyDao, UserDao userDao,
            MemberDao memberDao, StaffDao staffDao,
            int memberLoanDays, int staffLoanDays, Clock clock) {
        if (loanDao == null || bookCopyDao == null || userDao == null
                || memberDao == null || staffDao == null || clock == null) {
            throw new IllegalArgumentException("Loan, catalog, and account DAOs and a clock are required.");
        }
        if (memberLoanDays <= 0 || staffLoanDays <= 0) {
            throw new IllegalArgumentException("Member and staff loan durations must be positive calendar days.");
        }
        this.loanDao = loanDao;
        this.bookCopyDao = bookCopyDao;
        this.userDao = userDao;
        this.memberDao = memberDao;
        this.staffDao = staffDao;
        this.memberLoanDays = memberLoanDays;
        this.staffLoanDays = staffLoanDays;
        this.clock = clock;
    }

    public List<Loan> listAll() throws LibraryException {
        try {
            return loanDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("Loans could not be listed.", exception);
        }
    }

    public List<Loan> listByBorrowerId(int actorUserId, int borrowerUserId) throws LibraryException {
        if (actorUserId <= 0 || borrowerUserId <= 0) {
            throw new LibraryException("Acting user and borrower ids must be positive.");
        }
        try {
            main.java.library.models.users.User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()) {
                throw new LibraryException("An active account is required to view borrowing history.");
            }
            boolean staffOrAdmin = actor.getRole() == main.java.library.models.users.Role.STAFF
                    || actor.getRole() == main.java.library.models.users.Role.ADMIN;
            if (actorUserId != borrowerUserId && !staffOrAdmin) {
                throw new LibraryException("Only staff or administrators may view another borrower's history.");
            }
            return findLoansByBorrowerId(borrowerUserId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Borrowing history permissions could not be verified.", exception);
        }
    }

    private List<Loan> findLoansByBorrowerId(int borrowerUserId) throws LibraryException {
        requireId(borrowerUserId, "Borrower user id");
        try {
            return loanDao.findByBorrowerId(borrowerUserId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Borrowing history could not be loaded.", exception);
        }
    }

    public LoanStatus getStatus(Loan loan) {
        return loanDao.getStatus(loan);
    }

    public Loan findById(int loanId) throws LibraryException {
        requireId(loanId, "Loan id");
        try {
            return loanDao.findById(loanId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Loan could not be loaded.", exception);
        }
    }

    /**
     * Checks out an available copy to an eligible member or staff/admin borrower.
     */
    public Loan checkOutBook(int actorUserId, int borrowerUserId, int bookCopyId)
            throws LibraryException {
        return checkOutBook(actorUserId, borrowerUserId, bookCopyId,
                LibrarySettings.DEFAULT_FINE_RATE_PER_DAY);
    }

    /**
     * Checks out a copy with a staff/admin-selected immutable per-day fine-rate
     * override.
     */
    public Loan checkOutBook(int actorUserId, int borrowerUserId, int bookCopyId,
            BigDecimal fineRatePerDay) throws LibraryException {
        requireId(actorUserId, "Acting user id");
        requireId(borrowerUserId, "Borrower user id");
        requireId(bookCopyId, "Book copy id");
        BigDecimal normalizedFineRate = normalizeFineRate(fineRatePerDay);

        Staff actorStaff = requireActiveCirculationActor(actorUserId);
        Borrower borrower = requireEligibleBorrower(borrowerUserId);
        requireCirculatingCopy(bookCopyId);

        LocalDateTime loanedAt = LocalDateTime.now(clock);
        LocalDate dueDate = loanedAt.toLocalDate().plusDays(borrower.loanDays);
        Loan loan = new Loan();
        loan.setBookCopyId(bookCopyId);
        loan.setBorrowerId(borrowerUserId);
        loan.setLoanedByStaffId(actorStaff.getId());
        loan.setLoanedAt(loanedAt);
        loan.setDueAt(LocalDateTime.of(dueDate, DUE_TIME));
        loan.setFineRatePerDay(normalizedFineRate);

        try {
            if (!loanDao.checkOut(loan)) {
                throw new LibraryException("Checkout was not applied; verify borrower eligibility and loan limit, "
                        + "and confirm the copy is still available.");
            }
            return loan;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Checkout details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Checkout could not be completed.", exception);
        }
    }

    /**
     * Returns an active loan. Only active staff/admin accounts may process returns.
     */
    public Loan returnBook(int actorUserId, int loanId) throws LibraryException {
        requireId(actorUserId, "Acting user id");
        requireId(loanId, "Loan id");
        Staff actorStaff = requireActiveCirculationActor(actorUserId);
        Loan loan = findById(loanId);
        if (loan == null)
            throw new LibraryException("Loan does not exist.");
        if (loan.getReturnedAt() != null) {
            throw new LibraryException("This loan has already been returned.");
        }

        try {
            if (!loanDao.returnBook(loan, actorStaff.getId())) {
                throw new LibraryException("Return was not applied; the loan may already be returned "
                        + "or the staff account is no longer authorized.");
            }
            return loan;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Return details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Loan could not be returned.", exception);
        }
    }

    private Staff requireActiveCirculationActor(int actorUserId) throws LibraryException {
        try {
            User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()
                    || (actor.getRole() != Role.STAFF && actor.getRole() != Role.ADMIN)) {
                throw new LibraryException("Only active staff or administrators may process circulation.");
            }
            Staff profile = staffDao.findByUserId(actorUserId);
            if (profile == null) {
                throw new LibraryException("The acting account does not have a staff profile.");
            }
            return profile;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff circulation permissions could not be verified.", exception);
        }
    }

    private Borrower requireEligibleBorrower(int borrowerUserId) throws LibraryException {
        try {
            User user = userDao.findById(borrowerUserId);
            if (user == null || !user.isActive()) {
                throw new LibraryException("Borrower account does not exist or is inactive.");
            }
            if (user.getRole() == Role.MEMBER) {
                Member member = memberDao.findByUserId(borrowerUserId);
                if (member == null || member.getStatus() != MemberStatus.ACTIVE) {
                    throw new LibraryException("Borrower must have an active member profile.");
                }
                return new Borrower(memberLoanDays);
            }
            if (user.getRole() == Role.STAFF || user.getRole() == Role.ADMIN) {
                Staff staff = staffDao.findByUserId(borrowerUserId);
                if (staff == null) {
                    throw new LibraryException("Staff borrowers must have a staff profile.");
                }
                return new Borrower(staffLoanDays);
            }
            throw new LibraryException("This account role is not eligible to borrow items.");
        } catch (IllegalStateException exception) {
            throw new LibraryException("Borrower eligibility could not be verified.", exception);
        }
    }

    private void requireCirculatingCopy(int bookCopyId) throws LibraryException {
        try {
            BookCopy copy = bookCopyDao.findById(bookCopyId);
            if (copy == null)
                throw new LibraryException("Book copy does not exist.");
            if (copy.getStatus() != CopyStatus.INCIRCULATION) {
                throw new LibraryException("Only copies in circulation may be checked out.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Book copy availability could not be verified.", exception);
        }
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0)
            throw new LibraryException(label + " must be a positive number.");
    }

    private BigDecimal normalizeFineRate(BigDecimal rate) throws LibraryException {
        if (rate == null || rate.signum() < 0) {
            throw new LibraryException("Fine rate per day must not be null or negative.");
        }
        return rate.setScale(2, RoundingMode.HALF_UP);
    }

    private static final class Borrower {
        private final int loanDays;

        private Borrower(int loanDays) {
            this.loanDays = loanDays;
        }
    }
}