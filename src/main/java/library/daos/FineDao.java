package main.java.library.daos;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import main.java.library.interfaces.CrudService;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineAdjustment;
import main.java.library.models.loans.FineStatus;
import main.java.library.models.loans.PaymentMethod;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/** JDBC persistence and payment recording for fines. */
public class FineDao implements CrudService<Fine> {

    private static final String SELECT_COLUMNS = "f.id, f.loan_id, f.days_overdue, f.amount, f.issued_at, "
            + "f.paid_at, f.status, f.paid_by_staff_id, f.fine_rate, f.payment_method, "
            + "CONCAT(b.title, ' / ', bc.barcode, ' — ', bu.first_name, ' ', bu.last_name) "
            + "AS loan_display_name, CASE WHEN ps.id IS NULL THEN NULL "
            + "ELSE CONCAT(pu.first_name, ' ', pu.last_name) END AS paid_by_staff_name";
    private static final String FROM_JOINED = " FROM fines f JOIN loans l ON l.id = f.loan_id "
            + "JOIN book_copies bc ON bc.id = l.book_copy_id JOIN books b ON b.id = bc.book_id "
            + "JOIN users bu ON bu.id = l.borrower_id LEFT JOIN staff ps ON ps.id = f.paid_by_staff_id "
            + "LEFT JOIN users pu ON pu.id = ps.user_id";

    @Override
    public Fine findById(int id) {
        requireId(id, "fine");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE f.id = ?";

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
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE f.loan_id = ? ORDER BY f.id";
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

    /** Lists fines associated with a borrower's loans. */
    public List<Fine> findByBorrowerId(int borrowerUserId) {
        requireId(borrowerUserId, "borrower");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED
                + " WHERE l.borrower_id = ? ORDER BY f.issued_at DESC, f.id DESC";
        List<Fine> fines = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, borrowerUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    fines.add(mapFine(resultSet));
                }
            }
            return fines;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list fines for borrower " + borrowerUserId + ".", exception);
        }
    }

    @Override
    public List<Fine> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " ORDER BY f.id";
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

    /**
     * Calculates or refreshes an overdue fine; returned fines use returned_at as
     * the cutoff.
     */
    public Fine calculateOverdueForLoan(int actorUserId, int loanId, LocalDateTime calculatedAt) {
        requireId(actorUserId, "acting user");
        requireId(loanId, "loan");
        requireTimestamp(calculatedAt);
        boolean processed = DatabaseHelper.inTransaction(connection -> {
            if (lockActiveActorStaffId(connection, actorUserId) == null)
                return false;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id FROM loans WHERE id = ? FOR UPDATE")) {
                statement.setInt(1, loanId);
                try (ResultSet resultSet = statement.executeQuery()) {
                    if (!resultSet.next())
                        return false;
                }
            }
            calculateForLoan(connection, loanId, calculatedAt);
            return true;
        });
        return processed ? findByLoanId(loanId).stream().findFirst().orElse(null) : null;
    }

    /**
     * Recalculates eligible active and returned overdue loans in one transaction.
     */
    public List<Fine> calculateAllOverdue(int actorUserId, LocalDateTime calculatedAt) {
        requireId(actorUserId, "acting user");
        requireTimestamp(calculatedAt);
        List<Integer> processedLoanIds = new ArrayList<>();
        boolean processed = DatabaseHelper.inTransaction(connection -> {
            if (lockActiveActorStaffId(connection, actorUserId) == null)
                return false;
            String sql = "SELECT id FROM loans WHERE due_at::date < ? "
                    + "AND (returned_at IS NULL OR returned_at::date > due_at::date) ORDER BY id FOR UPDATE";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setObject(1, calculatedAt.toLocalDate());
                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next())
                        processedLoanIds.add(resultSet.getInt("id"));
                }
            }
            for (int loanId : processedLoanIds)
                calculateForLoan(connection, loanId, calculatedAt);
            return true;
        });
        if (!processed || processedLoanIds.isEmpty())
            return List.of();

        List<Fine> results = new ArrayList<>();
        for (int loanId : processedLoanIds) {
            Fine fine = findByLoanId(loanId).stream().findFirst().orElse(null);
            if (fine != null)
                results.add(fine);
        }
        return results;
    }

    /** Adjusts only an unpaid fine and appends an immutable audit record. */
    public boolean adjustUnpaidFine(int actorUserId, int fineId, BigDecimal newAmount, String reason) {
        requireId(actorUserId, "acting user");
        requireId(fineId, "fine");
        requireAmount(newAmount, "New fine amount");
        requireText(reason, "Adjustment reason");
        int[] staffId = { -1 };
        return DatabaseHelper.inTransaction(connection -> {
            Integer authorizedStaffId = lockActiveActorStaffId(connection, actorUserId);
            if (authorizedStaffId == null)
                return false;
            staffId[0] = authorizedStaffId;

            BigDecimal previousAmount;
            try (PreparedStatement lock = connection.prepareStatement(
                    "SELECT amount FROM fines WHERE id = ? AND status = 'UNPAID' FOR UPDATE")) {
                lock.setInt(1, fineId);
                try (ResultSet resultSet = lock.executeQuery()) {
                    if (!resultSet.next())
                        return false;
                    previousAmount = resultSet.getBigDecimal("amount");
                }
            }
            if (previousAmount.compareTo(newAmount) == 0)
                return false;

            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE fines SET amount = ? WHERE id = ? AND status = 'UNPAID'")) {
                update.setBigDecimal(1, newAmount);
                update.setInt(2, fineId);
                if (update.executeUpdate() != 1)
                    return false;
            }
            String auditSql = "INSERT INTO fine_adjustments "
                    + "(fine_id, previous_amount, new_amount, adjusted_by_staff_id, reason) VALUES (?, ?, ?, ?, ?)";
            try (PreparedStatement audit = connection.prepareStatement(auditSql)) {
                audit.setInt(1, fineId);
                audit.setBigDecimal(2, previousAmount);
                audit.setBigDecimal(3, newAmount);
                audit.setInt(4, staffId[0]);
                audit.setString(5, reason.trim());
                return audit.executeUpdate() == 1;
            }
        });
    }

    public List<FineAdjustment> findAdjustmentsByFineId(int fineId) {
        requireId(fineId, "fine");
        String sql = "SELECT fa.id, fa.fine_id, fa.previous_amount, fa.new_amount, fa.adjusted_by_staff_id, "
                + "fa.adjusted_at, fa.reason, CONCAT(b.title, ' / ', bc.barcode, ' — ', "
                + "bu.first_name, ' ', bu.last_name) AS fine_display_name, "
                + "CONCAT(au.first_name, ' ', au.last_name) AS adjusted_by_staff_name "
                + "FROM fine_adjustments fa JOIN fines f ON f.id = fa.fine_id "
                + "JOIN loans l ON l.id = f.loan_id JOIN book_copies bc ON bc.id = l.book_copy_id "
                + "JOIN books b ON b.id = bc.book_id JOIN users bu ON bu.id = l.borrower_id "
                + "JOIN staff ast ON ast.id = fa.adjusted_by_staff_id JOIN users au ON au.id = ast.user_id "
                + "WHERE fa.fine_id = ? ORDER BY fa.id";
        List<FineAdjustment> adjustments = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, fineId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next())
                    adjustments.add(mapAdjustment(resultSet));
            }
            return adjustments;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list fine adjustment history.", exception);
        }
    }

    @Override
    public boolean create(Fine entity) {
        throw new UnsupportedOperationException("Fines are created by overdue-loan calculation.");
    }

    @Override
    public boolean update(Fine entity) {
        throw new UnsupportedOperationException("Use an audited fine adjustment or payment operation.");
    }

    /**
     * Marks an unpaid fine paid with an approved method and records its active
     * staff/admin processor.
     */
    public boolean markPaid(int actorUserId, int fineId, PaymentMethod paymentMethod, LocalDateTime paidAt) {
        requireId(actorUserId, "acting user");
        requireId(fineId, "fine");
        if (paymentMethod == null)
            throw new IllegalArgumentException("Payment method is required.");
        requireTimestamp(paidAt);

        return DatabaseHelper.inTransaction(connection -> {
            Integer staffId = lockActiveActorStaffId(connection, actorUserId);
            if (staffId == null)
                return false;
            String sql = "UPDATE fines SET status = 'PAID', paid_at = ?, paid_by_staff_id = ?, payment_method = ? "
                    + "WHERE id = ? AND status = 'UNPAID'";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setTimestamp(1, Timestamp.valueOf(paidAt));
                statement.setInt(2, staffId);
                statement.setString(3, paymentMethod.name());
                statement.setInt(4, fineId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean delete(int id) {
        requireId(id, "fine");
        throw new UnsupportedOperationException("Fines and their financial audit records cannot be deleted.");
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
        fine.setPaidByStaffId(resultSet.wasNull() ? null : paidByStaffId);
        fine.setFineRate(resultSet.getBigDecimal("fine_rate"));
        String paymentMethod = resultSet.getString("payment_method");
        fine.setPaymentMethod(paymentMethod == null ? null : PaymentMethod.valueOf(paymentMethod));
        fine.setLoanDisplayName(resultSet.getString("loan_display_name"));
        fine.setPaidByStaffName(resultSet.getString("paid_by_staff_name"));
        return fine;
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private FineAdjustment mapAdjustment(ResultSet resultSet) throws SQLException {
        FineAdjustment adjustment = new FineAdjustment();
        adjustment.setId(resultSet.getInt("id"));
        adjustment.setFineId(resultSet.getInt("fine_id"));
        adjustment.setFineDisplayName(resultSet.getString("fine_display_name"));
        adjustment.setPreviousAmount(resultSet.getBigDecimal("previous_amount"));
        adjustment.setNewAmount(resultSet.getBigDecimal("new_amount"));
        adjustment.setAdjustedByStaffId(resultSet.getInt("adjusted_by_staff_id"));
        adjustment.setAdjustedByStaffName(resultSet.getString("adjusted_by_staff_name"));
        adjustment.setAdjustedAt(toLocalDateTime(resultSet.getTimestamp("adjusted_at")));
        adjustment.setReason(resultSet.getString("reason"));
        return adjustment;
    }

    static void calculateForLoan(Connection connection, int loanId, LocalDateTime calculatedAt)
            throws SQLException {
        LocalDateTime dueAt;
        LocalDateTime returnedAt;
        BigDecimal rate;
        String loanSql = "SELECT due_at, returned_at, fine_rate_per_day FROM loans WHERE id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(loanSql)) {
            statement.setInt(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next())
                    return;
                dueAt = toDateTime(resultSet.getTimestamp("due_at"));
                returnedAt = toDateTime(resultSet.getTimestamp("returned_at"));
                rate = resultSet.getBigDecimal("fine_rate_per_day");
            }
        }

        LocalDateTime cutoff = returnedAt == null ? calculatedAt : returnedAt;
        long days = ChronoUnit.DAYS.between(dueAt.toLocalDate(), cutoff.toLocalDate());
        if (days <= 0)
            return;
        int daysOverdue = Math.toIntExact(days);
        BigDecimal amount = rate.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);

        Integer fineId = null;
        FineStatus status = null;
        String fineSql = "SELECT id, status FROM fines WHERE loan_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(fineSql)) {
            statement.setInt(1, loanId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    fineId = resultSet.getInt("id");
                    status = FineStatus.valueOf(resultSet.getString("status"));
                }
            }
        }
        if (status == FineStatus.PAID)
            return;
        if (fineId == null && amount.signum() == 0)
            return;

        if (fineId == null) {
            String insertSql = "INSERT INTO fines (loan_id, days_overdue, amount, fine_rate, status) "
                    + "VALUES (?, ?, ?, ?, 'UNPAID')";
            try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
                statement.setInt(1, loanId);
                statement.setInt(2, daysOverdue);
                statement.setBigDecimal(3, amount);
                statement.setBigDecimal(4, rate);
                statement.executeUpdate();
            }
        } else {
            try (PreparedStatement adjustment = connection.prepareStatement(
                    "SELECT 1 FROM fine_adjustments WHERE fine_id = ? LIMIT 1")) {
                adjustment.setInt(1, fineId);
                try (ResultSet resultSet = adjustment.executeQuery()) {
                    if (resultSet.next())
                        return;
                }
            }
            String updateSql = "UPDATE fines SET days_overdue = ?, amount = ? "
                    + "WHERE id = ? AND status = 'UNPAID'";
            try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                statement.setInt(1, daysOverdue);
                statement.setBigDecimal(2, amount);
                statement.setInt(3, fineId);
                statement.executeUpdate();
            }
        }
    }

    private Integer lockActiveActorStaffId(Connection connection, int actorUserId) throws SQLException {
        String sql = "SELECT s.id FROM users u JOIN staff s ON s.user_id = u.id "
                + "WHERE u.id = ? AND u.is_active = TRUE AND u.role IN ('STAFF', 'ADMIN') FOR UPDATE OF u, s";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, actorUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getInt("id") : null;
            }
        }
    }

    private static LocalDateTime toDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private void requireAmount(BigDecimal amount, String label) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException(label + " must be nonnegative.");
        }
    }

    private void requireText(String value, String label) {
        if (value == null || value.isBlank() || value.trim().length() > 2000) {
            throw new IllegalArgumentException(label + " is required and must be at most 2000 characters.");
        }
    }

    private void requireTimestamp(LocalDateTime value) {
        if (value == null)
            throw new IllegalArgumentException("A local timestamp is required.");
    }

    private void requireId(int id, String description) {
        if (id <= 0) {
            throw new IllegalArgumentException("A positive " + description + " id is required.");
        }
    }
}