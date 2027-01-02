package main.java.library.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import main.java.library.daos.JdbcFineDao;
import main.java.library.daos.JdbcLoanDao;
import main.java.library.daos.JdbcUserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.FineDao;
import main.java.library.interfaces.LoanDao;
import main.java.library.interfaces.UserDao;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineAdjustment;
import main.java.library.models.loans.FineStatus;
import main.java.library.models.loans.Loan;
import main.java.library.models.loans.PaymentMethod;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;

/** Fine calculation, adjustment, and payment use cases. */
public final class FineService {

    private final FineDao fineDao;
    private final LoanDao loanDao;
    private final UserDao userDao;
    private final Clock clock;

    public FineService() {
        this(new JdbcFineDao(), new JdbcLoanDao(), new JdbcUserDao(), Clock.systemDefaultZone());
    }

    public FineService(FineDao fineDao, LoanDao loanDao, UserDao userDao) {
        this(fineDao, loanDao, userDao, Clock.systemDefaultZone());
    }

    public FineService(FineDao fineDao, LoanDao loanDao, UserDao userDao, Clock clock) {
        if (fineDao == null || loanDao == null || userDao == null || clock == null) {
            throw new IllegalArgumentException("Fine, loan, user DAOs, and a clock are required.");
        }
        this.fineDao = fineDao;
        this.loanDao = loanDao;
        this.userDao = userDao;
        this.clock = clock;
    }

    public List<Fine> listAll() throws LibraryException {
        try {
            return fineDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fines could not be listed.", exception);
        }
    }

    /** Lists a loan's fines for its borrower or for an active staff/admin account. */
    public List<Fine> listByLoanId(int actorUserId, int loanId) throws LibraryException {
        requireId(actorUserId, "Acting user id");
        requireId(loanId, "Loan id");
        try {
            User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()) {
                throw new LibraryException("An active account is required to view loan fines.");
            }
            Loan loan = loanDao.findById(loanId);
            if (loan == null) {
                throw new LibraryException("Loan does not exist.");
            }
            boolean staffOrAdmin = actor.getRole() == Role.STAFF || actor.getRole() == Role.ADMIN;
            if (actorUserId != loan.getBorrowerId() && !staffOrAdmin) {
                throw new LibraryException("Only staff or administrators may view another borrower's fines.");
            }
            return fineDao.findByLoanId(loanId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Loan fines could not be loaded.", exception);
        }
    }

    /**
     * Lists fines for the requesting user's own borrowing history, or another
     * borrower's history when the requester is active staff or an administrator.
     */
    public List<Fine> listByBorrowerId(int actorUserId, int borrowerUserId) throws LibraryException {
        requireId(actorUserId, "Acting user id");
        requireId(borrowerUserId, "Borrower user id");
        try {
            User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()) {
                throw new LibraryException("An active account is required to view fine history.");
            }
            // Only allow viewing another borrower's fines if the actor is staff or admin.
            boolean isStaffOrAdmin = actor.getRole() == Role.STAFF || actor.getRole() == Role.ADMIN;
            if (actorUserId != borrowerUserId && !isStaffOrAdmin) {
                throw new LibraryException("Only staff or administrators may view another borrower's fine history.");
            }
            return fineDao.findByBorrowerId(borrowerUserId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Borrower fine history could not be loaded.", exception);
        }
    }

    public Fine findById(int fineId) throws LibraryException {
        requireId(fineId, "Fine id");
        try {
            return fineDao.findById(fineId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine could not be loaded.", exception);
        }
    }

    public List<FineAdjustment> getAdjustmentHistory(int actorUserId, int fineId) throws LibraryException {
        requireActiveStaffOrAdmin(actorUserId);
        requireId(fineId, "Fine id");
        try {
            if (fineDao.findById(fineId) == null)
                throw new LibraryException("Fine does not exist.");
            return fineDao.findAdjustmentsByFineId(fineId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine adjustment history could not be loaded.", exception);
        }
    }

    /**
     * Calculates a fine for one loan if overdue; returns null when no fine is due.
     */
    public Fine calculateForLoan(int actorUserId, int loanId) throws LibraryException {
        requireActiveStaffOrAdmin(actorUserId);
        requireId(loanId, "Loan id");
        try {
            if (loanDao.findById(loanId) == null)
                throw new LibraryException("Loan does not exist.");
            return fineDao.calculateOverdueForLoan(actorUserId, loanId, LocalDateTime.now(clock));
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Fine calculation request is invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine could not be calculated.", exception);
        }
    }

    /**
     * Scans all active and returned overdue loans and creates or refreshes unpaid
     * fines.
     */
    public List<Fine> calculateAllOverdue(int actorUserId) throws LibraryException {
        requireActiveStaffOrAdmin(actorUserId);
        try {
            return fineDao.calculateAllOverdue(actorUserId, LocalDateTime.now(clock));
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Overdue fine scan request is invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Overdue fines could not be scanned.", exception);
        }
    }

    /**
     * Adjusts an unpaid fine amount and records actor, timestamp, and required
     * reason.
     */
    public Fine adjustAmount(int actorUserId, int fineId, BigDecimal newAmount, String reason)
            throws LibraryException {
        requireActiveStaffOrAdmin(actorUserId);
        requireId(fineId, "Fine id");
        BigDecimal normalizedAmount = normalizeAmount(newAmount);
        String normalizedReason = normalizeReason(reason);
        try {
            if (!fineDao.adjustUnpaidFine(actorUserId, fineId, normalizedAmount, normalizedReason)) {
                throw new LibraryException("Fine adjustment was not applied; it may be missing, paid, "
                        + "unchanged, or no longer authorized.");
            }
            return fineDao.findById(fineId);
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Fine adjustment details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine amount could not be adjusted.", exception);
        }
    }

    /** Records full payment. Partial payments and refunds are not supported. */
    public Fine markPaid(int actorUserId, int fineId, PaymentMethod paymentMethod) throws LibraryException {
        requireActiveStaffOrAdmin(actorUserId);
        requireId(fineId, "Fine id");
        if (paymentMethod == null)
            throw new LibraryException("Payment method is required.");
        try {
            Fine current = fineDao.findById(fineId);
            if (current == null)
                throw new LibraryException("Fine does not exist.");
            if (current.getStatus() == FineStatus.PAID) {
                throw new LibraryException("Fine has already been paid.");
            }
            if (!fineDao.markPaid(actorUserId, fineId, paymentMethod, LocalDateTime.now(clock))) {
                throw new LibraryException("Fine payment was not recorded; verify its status and staff authorization.");
            }
            return fineDao.findById(fineId);
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Fine payment details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine payment could not be recorded.", exception);
        }
    }

    private void requireActiveStaffOrAdmin(int actorUserId) throws LibraryException {
        requireId(actorUserId, "Acting user id");
        try {
            User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()
                    || (actor.getRole() != Role.STAFF && actor.getRole() != Role.ADMIN)) {
                throw new LibraryException("Only active staff or administrators may manage fines.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Fine permissions could not be verified.", exception);
        }
    }

    private BigDecimal normalizeAmount(BigDecimal amount) throws LibraryException {
        if (amount == null || amount.signum() < 0) {
            throw new LibraryException("Fine amount must be nonnegative.");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private String normalizeReason(String reason) throws LibraryException {
        String normalized = reason == null ? "" : reason.trim();
        if (normalized.isEmpty() || normalized.length() > 2000) {
            throw new LibraryException("Adjustment reason is required and must be at most 2000 characters.");
        }
        return normalized;
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0)
            throw new LibraryException(label + " must be a positive number.");
    }
}