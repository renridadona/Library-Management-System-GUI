package main.java.library.daos;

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
import main.java.library.interfaces.StaffDao;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/**
 * JDBC persistence for staff profiles. STAFF and ADMIN users both require a
 * staff profile.
 */
public class JdbcStaffDao implements StaffDao {

    private static final String SELECT_COLUMNS = "s.id, s.user_id, s.hired_at, s.position, "
            + "s.max_active_loans, s.salary, u.first_name, u.last_name, u.role, u.email, "
            + "u.gender, u.phone, u.is_active";

    private static final String FROM_JOINED = " FROM staff s JOIN users u ON u.id = s.user_id";

    @Override
    public Staff findById(int id) {
        requireId(id, "staff");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE s.id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapStaff(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find staff profile with id " + id + ".", exception);
        }
    }

    /** Finds the staff profile associated with a user account. */
    public Staff findByUserId(int userId) {
        requireId(userId, "user");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE s.user_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapStaff(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find staff profile for user " + userId + ".", exception);
        }
    }

    @Override
    public List<Staff> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED
                + " ORDER BY CASE u.role WHEN 'ADMIN' THEN 0 WHEN 'STAFF' THEN 1 ELSE 2 END, s.id";
        List<Staff> staffMembers = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                staffMembers.add(mapStaff(resultSet));
            }
            return staffMembers;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list staff profiles.", exception);
        }
    }

    @Override
    public boolean create(Staff entity) {
        int userId = requireStaff(entity, false);
        String sql = "INSERT INTO staff (user_id, hired_at, position, max_active_loans, salary) "
                + "VALUES (?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?)";
        int[] generatedId = { -1 };
        LocalDateTime hiredAt = entity.getHiredAt();

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!hasRequiredUserRole(connection, userId)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, userId);
                setTimestamp(statement, 2, hiredAt);
                statement.setString(3, entity.getPosition());
                statement.setInt(4, entity.getMaxActiveLoans());
                if (entity.getSalary() == null) {
                    statement.setNull(5, Types.NUMERIC);
                } else {
                    statement.setBigDecimal(5, entity.getSalary());
                }

                if (statement.executeUpdate() != 1) {
                    return false;
                }
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated staff id.");
                    }
                    generatedId[0] = keys.getInt(1);
                }
                return true;
            }
        });

        if (created) {
            entity.setId(generatedId[0]);
            entity.setUserId(userId);
            if (entity.getUser() != null) {
                entity.getUser().setId(userId);
            }
            if (hiredAt == null) {
                entity.setHiredAt(LocalDateTime.now());
            }
        }
        return created;
    }

    @Override
    public boolean delete(int id) {
        requireId(id, "staff");
        String sql = "DELETE FROM staff WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            String roleSql = "SELECT u.role FROM users u JOIN staff s ON s.user_id = u.id "
                    + "WHERE s.id = ? FOR UPDATE OF u";
            String role;
            try (PreparedStatement roleStatement = connection.prepareStatement(roleSql)) {
                roleStatement.setInt(1, id);
                try (ResultSet resultSet = roleStatement.executeQuery()) {
                    if (!resultSet.next()) {
                        return false;
                    }
                    role = resultSet.getString("role");
                }
            }
            if (Role.ADMIN.name().equals(role)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean update(Staff entity) {
        int userId = requireStaff(entity, true);
        String sql = "UPDATE staff SET user_id = ?, position = ?, max_active_loans = ?, salary = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            if (!mayUpdateStaffUser(connection, entity.getId(), userId)) {
                return false;
            }
            if (!hasRequiredUserRole(connection, userId)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, userId);
                statement.setString(2, entity.getPosition());
                statement.setInt(3, entity.getMaxActiveLoans());
                if (entity.getSalary() == null) {
                    statement.setNull(4, Types.NUMERIC);
                } else {
                    statement.setBigDecimal(4, entity.getSalary());
                }
                statement.setInt(5, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Creates a STAFF user and profile atomically; the actor must be an active
     * admin.
     */
    public boolean createStaffByAdmin(int actorUserId, User user, Staff staff) {
        requireId(actorUserId, "acting user");
        if (user == null)
            throw new IllegalArgumentException("User must not be null.");
        if (staff == null)
            throw new IllegalArgumentException("Staff profile must not be null.");
        requireText(user.getFirstName(), "First name");
        requireText(user.getLastName(), "Last name");
        requireText(user.getEmail(), "Email");
        requireText(user.getPasswordHash(), "Password hash");
        if (staff.getMaxActiveLoans() < 0)
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        if (staff.getSalary() != null && staff.getSalary().signum() < 0) {
            throw new IllegalArgumentException("Salary must not be negative.");
        }

        String insertUser = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, 'STAFF', ?, ?, ?, ?, TRUE)";
        String insertStaff = "INSERT INTO staff (user_id, hired_at, position, max_active_loans, salary) "
                + "VALUES (?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?)";
        int[] ids = { -1, -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveAdminActor(connection, actorUserId))
                return false;

            try (PreparedStatement statement = connection.prepareStatement(insertUser,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, user.getFirstName().trim());
                statement.setString(2, user.getLastName().trim());
                statement.setString(3, user.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
                if (user.getGender() == null)
                    statement.setNull(4, Types.VARCHAR);
                else
                    statement.setString(4, user.getGender().name());
                if (user.getPhone() == null || user.getPhone().isBlank())
                    statement.setNull(5, Types.VARCHAR);
                else
                    statement.setString(5, user.getPhone().trim());
                statement.setString(6, user.getPasswordHash());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the generated user id.");
                    ids[0] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(insertStaff,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, ids[0]);
                if (staff.getHiredAt() == null)
                    statement.setNull(2, Types.TIMESTAMP);
                else
                    statement.setTimestamp(2, Timestamp.valueOf(staff.getHiredAt()));
                if (staff.getPosition() == null || staff.getPosition().isBlank())
                    statement.setNull(3, Types.VARCHAR);
                else
                    statement.setString(3, staff.getPosition().trim());
                statement.setInt(4, staff.getMaxActiveLoans());
                if (staff.getSalary() == null)
                    statement.setNull(5, Types.NUMERIC);
                else
                    statement.setBigDecimal(5, staff.getSalary());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the generated staff id.");
                    ids[1] = keys.getInt(1);
                }
            }
            return true;
        });

        if (created) {
            user.setId(ids[0]);
            user.setRole(Role.STAFF);
            user.setActive(true);
            staff.setId(ids[1]);
            staff.setUserId(ids[0]);
            staff.setUser(user);
        }
        return created;
    }

    /**
     * Creates a STAFF account and profile, then promotes it to ADMIN in the same
     * transaction.
     */
    public boolean createAdminByAdmin(int actorUserId, User user, Staff staff) {
        requireId(actorUserId, "acting user");
        if (user == null)
            throw new IllegalArgumentException("User must not be null.");
        if (staff == null)
            throw new IllegalArgumentException("Staff profile must not be null.");
        requireText(user.getFirstName(), "First name");
        requireText(user.getLastName(), "Last name");
        requireText(user.getEmail(), "Email");
        requireText(user.getPasswordHash(), "Password hash");
        if (staff.getMaxActiveLoans() < 0)
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        if (staff.getSalary() != null && staff.getSalary().signum() < 0) {
            throw new IllegalArgumentException("Salary must not be negative.");
        }

        String insertUser = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, 'STAFF', ?, ?, ?, ?, TRUE)";
        String insertStaff = "INSERT INTO staff (user_id, hired_at, position, max_active_loans, salary) "
                + "VALUES (?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?)";
        String promote = "UPDATE users SET role = 'ADMIN' WHERE id = ? AND role = 'STAFF'";
        int[] ids = { -1, -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveAdminActor(connection, actorUserId))
                return false;

            try (PreparedStatement statement = connection.prepareStatement(insertUser,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, user.getFirstName().trim());
                statement.setString(2, user.getLastName().trim());
                statement.setString(3, user.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
                if (user.getGender() == null)
                    statement.setNull(4, Types.VARCHAR);
                else
                    statement.setString(4, user.getGender().name());
                if (user.getPhone() == null || user.getPhone().isBlank())
                    statement.setNull(5, Types.VARCHAR);
                else
                    statement.setString(5, user.getPhone().trim());
                statement.setString(6, user.getPasswordHash());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the generated user id.");
                    ids[0] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(insertStaff,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, ids[0]);
                if (staff.getHiredAt() == null)
                    statement.setNull(2, Types.TIMESTAMP);
                else
                    statement.setTimestamp(2, Timestamp.valueOf(staff.getHiredAt()));
                if (staff.getPosition() == null || staff.getPosition().isBlank())
                    statement.setNull(3, Types.VARCHAR);
                else
                    statement.setString(3, staff.getPosition().trim());
                statement.setInt(4, staff.getMaxActiveLoans());
                if (staff.getSalary() == null)
                    statement.setNull(5, Types.NUMERIC);
                else
                    statement.setBigDecimal(5, staff.getSalary());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the generated staff id.");
                    ids[1] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(promote)) {
                statement.setInt(1, ids[0]);
                if (statement.executeUpdate() != 1)
                    return false;
            }
            return true;
        });

        if (created) {
            user.setId(ids[0]);
            user.setRole(Role.ADMIN);
            user.setActive(true);
            staff.setId(ids[1]);
            staff.setUserId(ids[0]);
            staff.setUser(user);
        }
        return created;
    }

    /** Bootstraps the first administrator only while the users table is empty. */
    public boolean bootstrapFirstAdmin(User user, Staff staff) {
        if (user == null)
            throw new IllegalArgumentException("User must not be null.");
        if (staff == null)
            throw new IllegalArgumentException("Staff profile must not be null.");
        requireText(user.getFirstName(), "First name");
        requireText(user.getLastName(), "Last name");
        requireText(user.getEmail(), "Email");
        requireText(user.getPasswordHash(), "Password hash");
        if (staff.getMaxActiveLoans() < 0)
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        if (staff.getSalary() != null && staff.getSalary().signum() < 0) {
            throw new IllegalArgumentException("Salary must not be negative.");
        }

        String insertUser = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, 'STAFF', ?, ?, ?, ?, TRUE)";
        String insertStaff = "INSERT INTO staff (user_id, hired_at, position, max_active_loans, salary) "
                + "VALUES (?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?, ?)";
        String promote = "UPDATE users SET role = 'ADMIN' WHERE id = ? AND role = 'STAFF'";
        int[] ids = { -1, -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (Statement lock = connection.createStatement()) {
                lock.execute("LOCK TABLE users IN SHARE ROW EXCLUSIVE MODE");
            }
            try (PreparedStatement existing = connection.prepareStatement("SELECT EXISTS (SELECT 1 FROM users)")) {
                try (ResultSet resultSet = existing.executeQuery()) {
                    if (!resultSet.next() || resultSet.getBoolean(1))
                        return false;
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(insertUser,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, user.getFirstName().trim());
                statement.setString(2, user.getLastName().trim());
                statement.setString(3, user.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
                if (user.getGender() == null)
                    statement.setNull(4, Types.VARCHAR);
                else
                    statement.setString(4, user.getGender().name());
                if (user.getPhone() == null || user.getPhone().isBlank())
                    statement.setNull(5, Types.VARCHAR);
                else
                    statement.setString(5, user.getPhone().trim());
                statement.setString(6, user.getPasswordHash());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the first admin user id.");
                    ids[0] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(insertStaff,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, ids[0]);
                if (staff.getHiredAt() == null)
                    statement.setNull(2, Types.TIMESTAMP);
                else
                    statement.setTimestamp(2, Timestamp.valueOf(staff.getHiredAt()));
                if (staff.getPosition() == null || staff.getPosition().isBlank())
                    statement.setNull(3, Types.VARCHAR);
                else
                    statement.setString(3, staff.getPosition().trim());
                statement.setInt(4, staff.getMaxActiveLoans());
                if (staff.getSalary() == null)
                    statement.setNull(5, Types.NUMERIC);
                else
                    statement.setBigDecimal(5, staff.getSalary());
                if (statement.executeUpdate() != 1)
                    return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next())
                        throw new SQLException("The database did not return the first admin staff id.");
                    ids[1] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(promote)) {
                statement.setInt(1, ids[0]);
                return statement.executeUpdate() == 1;
            }
        });

        if (created) {
            user.setId(ids[0]);
            user.setRole(Role.ADMIN);
            user.setActive(true);
            staff.setId(ids[1]);
            staff.setUserId(ids[0]);
            staff.setUser(user);
        }
        return created;
    }

    /** Updates a staff profile fields; the actor must be an active admin. */
    public boolean updateByAdmin(int actorUserId, Staff staff) {
        requireId(actorUserId, "acting user");
        if (staff == null)
            throw new IllegalArgumentException("Staff profile must not be null.");
        requireId(staff.getId(), "staff");
        requireId(staff.getUserId(), "user");
        if (staff.getMaxActiveLoans() < 0)
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        if (staff.getSalary() != null && staff.getSalary().signum() < 0) {
            throw new IllegalArgumentException("Salary must not be negative.");
        }

        String sql = "UPDATE staff SET position = ?, max_active_loans = ?, salary = ?, "
                + "hired_at = COALESCE(?, hired_at) WHERE id = ? AND user_id = ?";
        return DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveAdminActor(connection, actorUserId))
                return false;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                if (staff.getPosition() == null || staff.getPosition().isBlank())
                    statement.setNull(1, Types.VARCHAR);
                else
                    statement.setString(1, staff.getPosition().trim());
                statement.setInt(2, staff.getMaxActiveLoans());
                if (staff.getSalary() == null)
                    statement.setNull(3, Types.NUMERIC);
                else
                    statement.setBigDecimal(3, staff.getSalary());
                setTimestamp(statement, 4, staff.getHiredAt());
                statement.setInt(5, staff.getId());
                statement.setInt(6, staff.getUserId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /** Promotes an existing active STAFF account with a staff profile to ADMIN. */
    public boolean promoteToAdminByAdmin(int actorUserId, int staffUserId) {
        requireId(actorUserId, "acting user");
        requireId(staffUserId, "staff user");
        String sql = "UPDATE users u SET role = 'ADMIN' "
                + "WHERE u.id = ? AND u.role = 'STAFF' AND u.is_active = TRUE "
                + "AND EXISTS (SELECT 1 FROM staff s WHERE s.user_id = u.id)";
        return DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveAdminActor(connection, actorUserId))
                return false;
            try (PreparedStatement lock = connection
                    .prepareStatement("SELECT id FROM users WHERE id IN (?, ?) ORDER BY id FOR UPDATE")) {
                lock.setInt(1, actorUserId);
                lock.setInt(2, staffUserId);
                try (ResultSet resultSet = lock.executeQuery()) {
                    int found = 0;
                    while (resultSet.next())
                        found++;
                    if (found != 2)
                        return false;
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, staffUserId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Demotes an active ADMIN to STAFF unless it is the last active administrator.
     */
    public boolean demoteAdminByAdmin(int actorUserId, int adminUserId) {
        requireId(actorUserId, "acting user");
        requireId(adminUserId, "admin user");
        String countSql = "SELECT COUNT(*) FROM users WHERE role = 'ADMIN' AND is_active = TRUE";
        String demoteSql = "UPDATE users u SET role = 'STAFF' "
                + "WHERE u.id = ? AND u.role = 'ADMIN' AND u.is_active = TRUE "
                + "AND EXISTS (SELECT 1 FROM staff s WHERE s.user_id = u.id)";
        return DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveAdminActor(connection, actorUserId))
                return false;
            try (PreparedStatement lock = connection
                    .prepareStatement("SELECT id FROM users WHERE id IN (?, ?) ORDER BY id FOR UPDATE")) {
                lock.setInt(1, actorUserId);
                lock.setInt(2, adminUserId);
                try (ResultSet resultSet = lock.executeQuery()) {
                    int found = 0;
                    while (resultSet.next())
                        found++;
                    if (found != 2)
                        return false;
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(countSql);
                    ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next())
                    return false;
                int activeAdmins = resultSet.getInt(1);
                if (activeAdmins <= 1)
                    return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(demoteSql)) {
                statement.setInt(1, adminUserId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private Staff mapStaff(ResultSet resultSet) throws SQLException {
        Staff staff = new Staff();
        staff.setId(resultSet.getInt("id"));
        staff.setUserId(resultSet.getInt("user_id"));
        Timestamp hiredAt = resultSet.getTimestamp("hired_at");
        staff.setHiredAt(hiredAt == null ? null : hiredAt.toLocalDateTime());
        staff.setPosition(resultSet.getString("position"));
        staff.setMaxActiveLoans(resultSet.getInt("max_active_loans"));
        staff.setSalary(resultSet.getBigDecimal("salary"));

        User user = new User();
        user.setId(staff.getUserId());
        user.setFirstName(resultSet.getString("first_name"));
        user.setLastName(resultSet.getString("last_name"));
        user.setRole(Role.valueOf(resultSet.getString("role")));
        user.setEmail(resultSet.getString("email"));
        String gender = resultSet.getString("gender");
        user.setGender(gender == null ? null : Gender.valueOf(gender));
        user.setPhone(resultSet.getString("phone"));
        user.setActive(resultSet.getBoolean("is_active"));
        staff.setUser(user);
        return staff;
    }

    private boolean hasRequiredUserRole(Connection connection, int userId) throws SQLException {
        String sql = "SELECT role FROM users WHERE id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return false;
                }
                String role = resultSet.getString("role");
                return Role.STAFF.name().equals(role) || Role.ADMIN.name().equals(role);
            }
        }
    }

    private boolean mayUpdateStaffUser(Connection connection, int staffId, int newUserId) throws SQLException {
        String sql = "SELECT s.user_id, u.role FROM staff s JOIN users u ON u.id = s.user_id "
                + "WHERE s.id = ? FOR UPDATE OF u";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, staffId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return false;
                }
                int currentUserId = resultSet.getInt("user_id");
                String currentRole = resultSet.getString("role");
                return !Role.ADMIN.name().equals(currentRole) || currentUserId == newUserId;
            }
        }
    }

    private int requireStaff(Staff staff, boolean requireId) {
        if (staff == null) {
            throw new IllegalArgumentException("Staff profile must not be null.");
        }
        if (requireId) {
            requireId(staff.getId(), "staff");
        }
        if (staff.getMaxActiveLoans() < 0) {
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        }
        if (staff.getSalary() != null && staff.getSalary().signum() < 0) {
            throw new IllegalArgumentException("Salary must not be negative.");
        }
        int userId = staff.getUserId();
        if (staff.getUser() != null) {
            int nestedUserId = staff.getUser().getId();
            if (userId > 0 && nestedUserId > 0 && userId != nestedUserId) {
                throw new IllegalArgumentException("Staff user id does not match the associated user.");
            }
            if (userId <= 0) {
                userId = nestedUserId;
            }
        }
        requireId(userId, "user");
        return userId;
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

    private boolean hasActiveAdminActor(Connection connection, int actorUserId) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM users u JOIN staff s ON s.user_id = u.id "
                + "WHERE u.id = ? AND u.is_active = TRUE AND u.role = 'ADMIN')";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, actorUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
    }
}
