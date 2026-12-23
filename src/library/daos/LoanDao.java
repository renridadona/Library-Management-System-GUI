package library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import library.models.loans.Loan;
import library.models.loans.LoanStatus;
import library.utils.DatabaseConnection;
import library.utils.DatabaseHelper;

/**
 * JDBC persistence and checkout/return operations for loans.
 *
 * <p>Expects a {@code loans} table with {@code id}, {@code book_copy_id},
 * {@code borrower_id}, {@code loaned_by_staff_id}, {@code received_by_staff_id},
 * {@code loaned_at}, {@code due_at}, and {@code returned_at} columns, plus a
 * {@code book_copies} table with an {@code id} column. Loan status is derived
 * from the loan dates and is not stored separately.</p>
 */
public class LoanDao {

    private static final String SELECT_COLUMNS = "id, book_copy_id, borrower_id, "
            + "loaned_by_staff_id, received_by_staff_id, loaned_at, due_at, returned_at";

    public Loan findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM loans WHERE id = ?";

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
        String sql = "SELECT " + SELECT_COLUMNS + " FROM loans ORDER BY id";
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

    /**
     * Checks out the copy recorded by {@code loan}. Locks the copy row so two
     * concurrent checkouts cannot both create an active loan for the same copy.
     *
     * @return true when the loan was inserted; false if the copy is missing or
     *         already has an active loan
     */
    public boolean checkOut(Loan loan) {
        requireLoan(loan);
        requirePositiveId(loan.getBookCopyId(), "book copy");
        requirePositiveId(loan.getBorrowerId(), "borrower");
        requirePositiveId(loan.getLoanedByStaffId(), "lending staff member");
        if (loan.getDueAt() == null) {
            throw new IllegalArgumentException("A due date is required to check out a loan.");
        }

        LocalDateTime loanedAt = loan.getLoanedAt() == null ? LocalDateTime.now() : loan.getLoanedAt();
        int[] generatedId = {-1};

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!lockExistingCopy(connection, loan.getBookCopyId())) {
                return false;
            }
            if (hasActiveLoan(connection, loan.getBookCopyId())) {
                return false;
            }

            String sql = "INSERT INTO loans (book_copy_id, borrower_id, loaned_by_staff_id, "
                    + "loaned_at, due_at) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, loan.getBookCopyId());
                statement.setInt(2, loan.getBorrowerId());
                statement.setInt(3, loan.getLoanedByStaffId());
                statement.setTimestamp(4, Timestamp.valueOf(loanedAt));
                statement.setTimestamp(5, Timestamp.valueOf(loan.getDueAt()));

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

    /** Marks an active loan as returned and records the staff member receiving it. */
    public boolean returnBook(Loan loan, int receivedByStaffId) {
        requireLoan(loan);
        requirePositiveId(loan.getId(), "loan");
        requirePositiveId(receivedByStaffId, "receiving staff member");

        LocalDateTime returnedAt = LocalDateTime.now();
        String sql = "UPDATE loans SET returned_at = ?, received_by_staff_id = ? "
                + "WHERE id = ? AND returned_at IS NULL";

        boolean returned = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setTimestamp(1, Timestamp.valueOf(returnedAt));
                statement.setInt(2, receivedByStaffId);
                statement.setInt(3, loan.getId());
                return statement.executeUpdate() == 1;
            }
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
        if (isReturned(loan)) return LoanStatus.RETURNED;
        if (isOverdue(loan)) return LoanStatus.OVERDUE;
        return LoanStatus.BORROWED;
    }

    private boolean lockExistingCopy(Connection connection, int bookCopyId) throws SQLException {
        String sql = "SELECT id FROM book_copies WHERE id = ? FOR UPDATE";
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
}
