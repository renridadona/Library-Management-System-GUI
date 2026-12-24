package library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import library.interfaces.CrudService;
import library.models.loans.Fine;
import library.models.loans.FineStatus;
import library.models.loans.Loan;
import library.models.users.Staff;
import library.utils.DatabaseConnection;
import library.utils.DatabaseHelper;

/** JDBC persistence and payment recording for fines. */
public class FineDao implements CrudService<Fine> {

    private static final String SELECT_COLUMNS = "id, loan_id, days_overdue, amount, issued_at, "
            + "paid_at, status, paid_by_staff_id, fine_rate";

    @Override
    public Fine findById(int id) {
        requireId(id, "fine");
        String sql = "SELECT " + SELECT_COLUMNS + " FROM fines WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapFine(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find fine with id " + id + ".", exception);
        }
    }

    /** Lists all fines associated with a loan. */
    public List<Fine> findByLoanId(int loanId) {
        requireId(loanId, "loan");
        String sql = "SELECT " + SELECT_COLUMNS + " FROM fines WHERE loan_id = ? ORDER BY id";
        List<Fine> fines = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    fines.add(mapFine(resultSet));
                }
            }
            return fines;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list fines for loan " + loanId + ".", exception);
        }
    }

    @Override
    public List<Fine> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM fines ORDER BY id";
        List<Fine> fines = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                fines.add(mapFine(resultSet));
            }
            return fines;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list fines.", exception);
        }
    }

    @Override
    public boolean create(Fine entity) {
        requireFine(entity, false);
        String sql = "INSERT INTO fines (loan_id, days_overdue, amount, issued_at, paid_at, status, "
                + "paid_by_staff_id, fine_rate) VALUES (?, ?, ?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?, ?)";
        int[] generatedId = {-1};
        LocalDateTime issuedAt = entity.getIssuedAt();

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindFine(statement, entity, issuedAt);
                if (statement.executeUpdate() != 1) {
                    return false;
                }
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated fine id.");
                    }
                    generatedId[0] = keys.getInt(1);
                }
                return true;
            }
        });

        if (created) {
            entity.setId(generatedId[0]);
            if (issuedAt == null) {
                entity.setIssuedAt(LocalDateTime.now());
            }
        }
        return created;
    }

    @Override
    public boolean update(Fine entity) {
        requireFine(entity, true);
        String sql = "UPDATE fines SET loan_id = ?, days_overdue = ?, amount = ?, issued_at = ?, "
                + "paid_at = ?, status = ?, paid_by_staff_id = ?, fine_rate = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindFine(statement, entity, entity.getIssuedAt());
                statement.setInt(9, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /** Marks an unpaid fine as paid and records the staff member who received payment. */
    public boolean markPaid(int fineId, int staffId) {
        requireId(fineId, "fine");
        requireId(staffId, "staff");
        String sql = "UPDATE fines SET status = 'PAID', paid_at = CURRENT_TIMESTAMP, paid_by_staff_id = ? "
                + "WHERE id = ? AND status = 'UNPAID'";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, staffId);
                statement.setInt(2, fineId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean delete(int id) {
        requireId(id, "fine");
        String sql = "DELETE FROM fines WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private Fine mapFine(ResultSet resultSet) throws SQLException {
        Fine fine = new Fine();
        fine.setId(resultSet.getInt("id"));
        fine.setLoanId(resultSet.getInt("loan_id"));
        fine.setDaysOverdue(resultSet.getInt("days_overdue"));
        fine.setAmount(resultSet.getBigDecimal("amount"));
        fine.setIssuedAt(toLocalDateTime(resultSet.getTimestamp("issued_at")));
        fine.setPaidAt(toLocalDateTime(resultSet.getTimestamp("paid_at")));
        fine.setStatus(FineStatus.valueOf(resultSet.getString("status")));
        int paidByStaffId = resultSet.getInt("paid_by_staff_id");
        if (!resultSet.wasNull()) {
            fine.setPaidByStaffId(paidByStaffId);
            Staff staff = new Staff();
            staff.setId(paidByStaffId);
            fine.setPaidByStaff(staff);
        }
        fine.setFineRate(resultSet.getBigDecimal("fine_rate"));

        Loan loan = new Loan();
        loan.setId(fine.getLoanId());
        fine.setLoan(loan);
        return fine;
    }

    private void bindFine(PreparedStatement statement, Fine fine, LocalDateTime issuedAt) throws SQLException {
        statement.setInt(1, fine.getLoanId());
        statement.setInt(2, fine.getDaysOverdue());
        statement.setBigDecimal(3, fine.getAmount());
        setTimestamp(statement, 4, issuedAt);
        setTimestamp(statement, 5, fine.getPaidAt());
        statement.setString(6, fine.getStatus().name());
        if (fine.getPaidByStaffId() == null) {
            statement.setNull(7, Types.INTEGER);
        } else {
            statement.setInt(7, fine.getPaidByStaffId());
        }
        statement.setBigDecimal(8, fine.getFineRate());
    }

    private void requireFine(Fine fine, boolean requireId) {
        if (fine == null) {
            throw new IllegalArgumentException("Fine must not be null.");
        }
        if (requireId) {
            requireId(fine.getId(), "fine");
        }
        requireId(fine.getLoanId(), "loan");
        if (fine.getDaysOverdue() < 0) {
            throw new IllegalArgumentException("Days overdue must not be negative.");
        }
        if (fine.getAmount() == null || fine.getAmount().signum() < 0) {
            throw new IllegalArgumentException("Fine amount must not be null or negative.");
        }
        if (fine.getFineRate() == null || fine.getFineRate().signum() < 0) {
            throw new IllegalArgumentException("Fine rate must not be null or negative.");
        }
        if (fine.getStatus() == null) {
            throw new IllegalArgumentException("Fine status must not be null.");
        }
        if (fine.getStatus() == FineStatus.PAID && fine.getPaidAt() == null) {
            throw new IllegalArgumentException("A paid fine must have a payment timestamp.");
        }
        if (fine.getStatus() == FineStatus.UNPAID
                && (fine.getPaidAt() != null || fine.getPaidByStaffId() != null)) {
            throw new IllegalArgumentException("An unpaid fine cannot have payment details.");
        }
        if (fine.getPaidByStaffId() != null) {
            requireId(fine.getPaidByStaffId(), "staff");
        }
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private void setTimestamp(PreparedStatement statement, int index, LocalDateTime value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(index, Timestamp.valueOf(value));
        }
    }

    private void requireId(int id, String description) {
        if (id <= 0) {
            throw new IllegalArgumentException("A positive " + description + " id is required.");
        }
    }
}