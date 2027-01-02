package main.java.library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import main.java.library.models.loans.Loan;
import main.java.library.models.loans.LoanStatus;
import main.java.library.interfaces.LoanDao;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/**
 * JDBC persistence and checkout/return operations for loans.
 *
 * <p>
 * Expects a {@code loans} table with {@code id}, {@code book_copy_id},
 * {@code borrower_id}, {@code loaned_by_staff_id},
 * {@code received_by_staff_id},
 * {@code loaned_at}, {@code due_at}, and {@code returned_at} columns, plus a
 * {@code book_copies} table with an {@code id} column. Loan status is derived
 * from the loan dates and is not stored separately.
 * </p>
 */
public class JdbcLoanDao implements LoanDao {

    private static final String SELECT_COLUMNS = "l.id, l.book_copy_id, l.borrower_id, "
            + "l.loaned_by_staff_id, l.received_by_staff_id, l.loaned_at, l.due_at, l.returned_at, "
            + "l.fine_rate_per_day, CONCAT(b.title, ' / ', bc.barcode) AS copy_display_name, "
            + "b.title AS book_title, bc.barcode AS barcode, b.author AS book_author, "
            + "CONCAT(bu.first_name, ' ', bu.last_name) AS borrower_name, "
            + "CONCAT(lu.first_name, ' ', lu.last_name) AS loaned_by_staff_name, "
            + "CASE WHEN rs.id IS NULL THEN NULL ELSE CONCAT(ru.first_name, ' ', ru.last_name) END "
            + "AS received_by_staff_name";
    private static final String FROM_JOINED = " FROM loans l JOIN book_copies bc ON bc.id = l.book_copy_id "
            + "JOIN books b ON b.id = bc.book_id JOIN users bu ON bu.id = l.borrower_id "
            + "JOIN staff ls ON ls.id = l.loaned_by_staff_id JOIN users lu ON lu.id = ls.user_id "
            + "LEFT JOIN staff rs ON rs.id = l.received_by_staff_id "
            + "LEFT JOIN users ru ON ru.id = rs.user_id";

    public Loan findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE l.id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapLoan(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find loan with id " + id + ".", exception);
        }
    }

    public List<Loan> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " ORDER BY l.id";
        List<Loan> loans = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                loans.add(mapLoan(resultSet));
            }
            return loans;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list loans.", exception);
        }
    }

    public List<Loan> findByBorrowerId(int borrowerUserId) {
        requirePositiveId(borrowerUserId, "borrower");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED
                + " WHERE l.borrower_id = ? ORDER BY l.loaned_at DESC, l.id DESC";
        List<Loan> loans = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowerUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    loans.add(mapLoan(resultSet));
                }
            }
            return loans;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find loans for borrower " + borrowerUserId + ".", exception);
        }
    }

    /**
     * Checks out the copy recorded by {@code loan}. The transaction locks the
     * borrower account/profile and copy, then rechecks account/profile eligibility,
     * the active-loan limit, and copy availability before inserting the loan.
     *
     * @return true when the loan was inserted; false if the actor, borrower, or
     *         copy is ineligible, or the copy already has an active loan
     */
    public boolean checkOut(Loan loan) {
        requireLoan(loan);
        requirePositiveId(loan.getBookCopyId(), "book copy");
        requirePositiveId(loan.getBorrowerId(), "borrower");
        requirePositiveId(loan.getLoanedByStaffId(), "lending staff member");
        if (loan.getDueAt() == null) {
            throw new IllegalArgumentException("A due date is required to check out a loan.");
        }
        if (loan.getFineRatePerDay() == null || loan.getFineRatePerDay().signum() < 0) {
            throw new IllegalArgumentException("A nonnegative per-day fine rate is required for a loan.");
        }

        LocalDateTime loanedAt = loan.getLoanedAt() == null ? LocalDateTime.now() : loan.getLoanedAt();
        if (!loan.getDueAt().isAfter(loanedAt)) {
            throw new IllegalArgumentException("The due date must be after the checkout date and time.");
        }
        int[] generatedId = { -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            Integer actorUserId = findStaffUserId(connection, loan.getLoanedByStaffId());
            if (actorUserId == null
                    || !lockUsers(connection, actorUserId, loan.getBorrowerId())
                    || !isActiveCirculationActor(connection, actorUserId, loan.getLoanedByStaffId())) {
                return false;
            }
            BorrowerProfile profile = lockEligibleBorrowerProfile(connection, loan.getBorrowerId());
            if (profile == null || countActiveLoans(connection, loan.getBorrowerId()) >= profile.maxActiveLoans) {
                return false;
            }
            if (!lockCirculatingCopy(connection, loan.getBookCopyId())
                    || hasActiveLoan(connection, loan.getBookCopyId())) {
                return false;
            }

            String sql = "INSERT INTO loans (book_copy_id, borrower_id, loaned_by_staff_id, "
                    + "loaned_at, due_at, fine_rate_per_day) VALUES (?, ?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, loan.getBookCopyId());
                statement.setInt(2, loan.getBorrowerId());
                statement.setInt(3, loan.getLoanedByStaffId());
                statement.setTimestamp(4, Timestamp.valueOf(loanedAt));
                statement.setTimestamp(5, Timestamp.valueOf(loan.getDueAt()));
                statement.setBigDecimal(6, loan.getFineRatePerDay());

                if (statement.executeUpdate() != 1) {
                    return false;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated loan id.");
                    }
                    generatedId[0] = keys.getInt(1);
                }
                return true;
            }
        });

        if (created) {
            loan.setId(generatedId[0]);
            loan.setLoanedAt(loanedAt);
        }
        return created;
    }

    /** Marks an active loan as returned by an active staff/admin profile. */
    public boolean returnBook(Loan loan, int receivedByStaffId) {
        requireLoan(loan);
        requirePositiveId(loan.getId(), "loan");
        requirePositiveId(receivedByStaffId, "receiving staff member");

        LocalDateTime returnedAt = LocalDateTime.now();
        String sql = "UPDATE loans SET returned_at = ?, received_by_staff_id = ? "
                + "WHERE id = ? AND returned_at IS NULL";

        boolean returned = DatabaseHelper.inTransaction(connection -> {
            Integer actorUserId = findStaffUserId(connection, receivedByStaffId);
            if (actorUserId == null || !lockUsers(connection, actorUserId)
                    || !isActiveCirculationActor(connection, actorUserId, receivedByStaffId)) {
                return false;
            }
            try (PreparedStatement lockLoan = connection.prepareStatement(
                    "SELECT id FROM loans WHERE id = ? AND returned_at IS NULL FOR UPDATE")) {
                lockLoan.setInt(1, loan.getId());
                try (ResultSet resultSet = lockLoan.executeQuery()) {
                    if (!resultSet.next())
                        return false;
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setTimestamp(1, Timestamp.valueOf(returnedAt));
                statement.setInt(2, receivedByStaffId);
                statement.setInt(3, loan.getId());
                if (statement.executeUpdate() != 1)
                    return false;
            }
            JdbcFineDao.calculateForLoan(connection, loan.getId(), returnedAt);
            return true;
        });

        if (returned) {
            loan.setReturnedAt(returnedAt);
            loan.setReceivedByStaffId(receivedByStaffId);
        }
        return returned;
    }

    public boolean isReturned(Loan loan) {
        requireLoan(loan);
        return loan.getReturnedAt() != null;
    }

    public boolean isOverdue(Loan loan) {
        requireLoan(loan);
        return loan.getReturnedAt() == null
                && loan.getDueAt() != null
                && LocalDateTime.now().isAfter(loan.getDueAt());
    }

    public LoanStatus getStatus(Loan loan) {
        if (isReturned(loan))
            return LoanStatus.RETURNED;
        if (isOverdue(loan))
            return LoanStatus.OVERDUE;
        return LoanStatus.BORROWED;
    }

    private Integer findStaffUserId(Connection connection, int staffId) throws SQLException {
        String sql = "SELECT user_id FROM staff WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, staffId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt("user_id") : null;
            }
        }
    }

    private boolean lockUsers(Connection connection, int... userIds) throws SQLException {
        int[] orderedIds = Arrays.stream(userIds).distinct().sorted().toArray();
        StringBuilder placeholders = new StringBuilder();
        for (int index = 0; index < orderedIds.length; index++) {
            if (index > 0)
                placeholders.append(", ");
            placeholders.append("?");
        }
        String sql = "SELECT id FROM users WHERE id IN (" + placeholders + ") ORDER BY id FOR UPDATE";
        int locked = 0;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < orderedIds.length; index++) {
                statement.setInt(index + 1, orderedIds[index]);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next())
                    locked++;
            }
        }
        return locked == orderedIds.length;
    }

    private boolean isActiveCirculationActor(Connection connection, int actorUserId, int staffId)
            throws SQLException {
        String sql = "SELECT 1 FROM users u JOIN staff s ON s.user_id = u.id "
                + "WHERE u.id = ? AND s.id = ? AND u.is_active = TRUE AND u.role IN ('STAFF', 'ADMIN')";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, actorUserId);
            statement.setInt(2, staffId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private BorrowerProfile lockEligibleBorrowerProfile(Connection connection, int borrowerId)
            throws SQLException {
        String userSql = "SELECT role, is_active FROM users WHERE id = ?";
        String role;
        boolean active;
        try (PreparedStatement statement = connection.prepareStatement(userSql)) {
            statement.setInt(1, borrowerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next())
                    return null;
                role = resultSet.getString("role");
                active = resultSet.getBoolean("is_active");
            }
        }
        if (!active)
            return null;

        if ("MEMBER".equals(role)) {
            String sql = "SELECT max_active_loans FROM members "
                    + "WHERE user_id = ? AND status = 'ACTIVE' FOR UPDATE";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, borrowerId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? new BorrowerProfile(resultSet.getInt("max_active_loans")) : null;
                }
            }
        }
        if ("STAFF".equals(role) || "ADMIN".equals(role)) {
            String sql = "SELECT max_active_loans FROM staff WHERE user_id = ? FOR UPDATE";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, borrowerId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    return resultSet.next() ? new BorrowerProfile(resultSet.getInt("max_active_loans")) : null;
                }
            }
        }
        return null;
    }

    private int countActiveLoans(Connection connection, int borrowerId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM loans WHERE borrower_id = ? AND returned_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    private boolean lockCirculatingCopy(Connection connection, int bookCopyId) throws SQLException {
        String sql = "SELECT id FROM book_copies WHERE id = ? AND status = 'INCIRCULATION' FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bookCopyId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean hasActiveLoan(Connection connection, int bookCopyId) throws SQLException {
        String sql = "SELECT 1 FROM loans WHERE book_copy_id = ? AND returned_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bookCopyId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private Loan mapLoan(ResultSet resultSet) throws SQLException {
        Loan loan = new Loan();
        loan.setId(resultSet.getInt("id"));
        loan.setBookCopyId(resultSet.getInt("book_copy_id"));
        loan.setBorrowerId(resultSet.getInt("borrower_id"));
        loan.setLoanedByStaffId(resultSet.getInt("loaned_by_staff_id"));

        int receivedByStaffId = resultSet.getInt("received_by_staff_id");
        loan.setReceivedByStaffId(resultSet.wasNull() ? null : receivedByStaffId);
        loan.setLoanedAt(toLocalDateTime(resultSet.getTimestamp("loaned_at")));
        loan.setDueAt(toLocalDateTime(resultSet.getTimestamp("due_at")));
        loan.setReturnedAt(toLocalDateTime(resultSet.getTimestamp("returned_at")));
        loan.setFineRatePerDay(resultSet.getBigDecimal("fine_rate_per_day"));
        loan.setBookCopyDisplayName(resultSet.getString("copy_display_name"));
        loan.setBookTitle(resultSet.getString("book_title"));
        loan.setBarcode(resultSet.getString("barcode"));
        loan.setBookAuthor(resultSet.getString("book_author"));
        loan.setBorrowerName(resultSet.getString("borrower_name"));
        loan.setLoanedByStaffName(resultSet.getString("loaned_by_staff_name"));
        loan.setReceivedByStaffName(resultSet.getString("received_by_staff_name"));
        return loan;
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private void requireLoan(Loan loan) {
        if (loan == null) {
            throw new IllegalArgumentException("Loan must not be null.");
        }
    }

    private void requirePositiveId(int id, String description) {
        if (id <= 0) {
            throw new IllegalArgumentException("A valid " + description + " id is required.");
        }
    }

    private static final class BorrowerProfile {
        private final int maxActiveLoans;

        private BorrowerProfile(int maxActiveLoans) {
            this.maxActiveLoans = maxActiveLoans;
        }
    }
}
