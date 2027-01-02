package main.java.library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import main.java.library.interfaces.UserDao;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/** JDBC persistence for user accounts. */
public class JdbcUserDao implements UserDao {

    private enum ProfileEditor {
        MEMBER_SELF, STAFF_MEMBER, ADMIN
    }

    private static final String SELECT_COLUMNS = "id, first_name, last_name, role, email, gender, phone, is_active";
    private static final String SELECT_AUTH_COLUMNS = SELECT_COLUMNS + ", password_hash";

    @Override
    public User findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapUser(resultSet, false) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find user with id " + id + ".", exception);
        }
    }

    /**
     * Finds an account for credential verification. The returned user includes
     * its password hash; callers must never expose that value to the UI.
     */
    public User findByEmailForAuthentication(String email) {
        requireText(email, "Email");
        String sql = "SELECT " + SELECT_AUTH_COLUMNS + " FROM users WHERE LOWER(BTRIM(email)) = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                User user = mapUser(resultSet, true);
                if (resultSet.next()) {
                    throw new IllegalStateException("Multiple accounts use the same normalized email address.");
                }
                return user;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find user by email.", exception);
        }
    }

    /** Finds a user by id with its password hash for own-password verification. */
    public User findByIdForAuthentication(int id) {
        requireId(id);
        String sql = "SELECT " + SELECT_AUTH_COLUMNS + " FROM users WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapUser(resultSet, true) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find user for password verification.", exception);
        }
    }

    @Override
    public List<User> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users WHERE is_active = true ORDER BY id";
        List<User> users = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                users.add(mapUser(resultSet, false));
            }
            return users;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list users.", exception);
        }
    }

    @Override
    public boolean create(User entity) {
        requireUser(entity, true);
        if (entity.getRole() == Role.ADMIN) {
            throw new IllegalArgumentException(
                    "Create the account as STAFF, add its staff profile, then promote it to ADMIN.");
        }
        String sql = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int[] generatedId = { -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindUser(statement, entity);
                statement.setString(7, entity.getPasswordHash());
                statement.setBoolean(8, entity.isActive());

                if (statement.executeUpdate() != 1) {
                    return false;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated user id.");
                    }
                    generatedId[0] = keys.getInt(1);
                }
                return true;
            }
        });

        if (created) {
            entity.setId(generatedId[0]);
        }
        return created;
    }

    @Override
    public boolean delete(int id) {
        requireId(id);
        String sql = "DELETE FROM users WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean update(User entity) {
        requireUser(entity, false);
        requireId(entity.getId());
        String sql = "UPDATE users SET first_name = ?, last_name = ?, role = ?, email = ?, "
                + "gender = ?, phone = ?, is_active = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            if (!roleMatchesExistingProfiles(connection, entity.getId(), entity.getRole())) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindUser(statement, entity);
                statement.setBoolean(7, entity.isActive());
                statement.setInt(8, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Updates another account only when the acting user is an active admin
     * with a staff profile. Both accounts are locked in id order so authorization
     * cannot be invalidated between the check and update.
     */
    public boolean updateByAdmin(int adminUserId, User entity) {
        requireId(adminUserId);
        requireUser(entity, false);
        requireId(entity.getId());
        if (adminUserId == entity.getId()) {
            return false;
        }

        String sql = "UPDATE users SET first_name = ?, last_name = ?, role = ?, email = ?, "
                + "gender = ?, phone = ?, is_active = ? WHERE id = ?";
        return DatabaseHelper.inTransaction(connection -> {
            if (!lockActiveAdminAndTarget(connection, adminUserId, entity.getId())
                    || !roleMatchesExistingProfiles(connection, entity.getId(), entity.getRole())) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindUser(statement, entity);
                statement.setBoolean(7, entity.isActive());
                statement.setInt(8, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /** A member may update only their own personal account fields. */
    public boolean updateOwnMemberProfile(User profile) {
        requireProfile(profile);
        return updateProfile(profile.getId(), profile, ProfileEditor.MEMBER_SELF);
    }

    /** Active staff may update personal account fields for a member. */
    public boolean updateMemberProfileByStaff(int staffUserId, int memberUserId, User profile) {
        requireId(staffUserId);
        requireId(memberUserId);
        requireProfile(profile);
        if (profile.getId() != memberUserId)
            return false;
        return updateProfile(staffUserId, profile, ProfileEditor.STAFF_MEMBER);
    }

    /**
     * Active admins may update personal account fields for any account, including
     * their own.
     */
    public boolean updateProfileByAdmin(int adminUserId, int targetUserId, User profile) {
        requireId(adminUserId);
        requireId(targetUserId);
        requireProfile(profile);
        if (profile.getId() != targetUserId)
            return false;
        return updateProfile(adminUserId, profile, ProfileEditor.ADMIN);
    }

    private boolean updateProfile(int actorUserId, User profile, ProfileEditor editor) {
        int targetUserId = profile.getId();
        String sql = "UPDATE users SET first_name = ?, last_name = ?, email = ?, gender = ?, phone = ? WHERE id = ?";
        return DatabaseHelper.inTransaction(connection -> {
            if (!lockProfileAccounts(connection, actorUserId, targetUserId)
                    || !canEditProfile(connection, actorUserId, targetUserId, editor)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, profile.getFirstName());
                statement.setString(2, profile.getLastName());
                statement.setString(3, profile.getEmail());
                if (profile.getGender() == null) {
                    statement.setNull(4, java.sql.Types.VARCHAR);
                } else {
                    statement.setString(4, profile.getGender().name());
                }
                statement.setString(5, profile.getPhone());
                statement.setInt(6, targetUserId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private boolean lockProfileAccounts(Connection connection, int actorUserId, int targetUserId)
            throws SQLException {
        String sql = "SELECT id FROM users WHERE id IN (?, ?) ORDER BY id FOR UPDATE";
        int expectedRows = actorUserId == targetUserId ? 1 : 2;
        int lockedRows = 0;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, actorUserId);
            statement.setInt(2, targetUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next())
                    lockedRows++;
            }
        }
        return lockedRows == expectedRows;
    }

    private boolean canEditProfile(Connection connection, int actorUserId, int targetUserId,
            ProfileEditor editor) throws SQLException {
        String sql = switch (editor) {
            case MEMBER_SELF -> "SELECT EXISTS (SELECT 1 FROM users target "
                    + "JOIN members member_profile ON member_profile.user_id = target.id "
                    + "WHERE target.id = ? AND target.role = 'MEMBER' AND target.is_active = TRUE)";
            case STAFF_MEMBER -> "SELECT EXISTS (SELECT 1 FROM users actor "
                    + "JOIN staff actor_profile ON actor_profile.user_id = actor.id "
                    + "JOIN users target ON target.id = ? "
                    + "JOIN members member_profile ON member_profile.user_id = target.id "
                    + "WHERE actor.id = ? AND actor.role IN ('STAFF', 'ADMIN') AND actor.is_active = TRUE "
                    + "AND target.role = 'MEMBER')";
            case ADMIN -> "SELECT EXISTS (SELECT 1 FROM users actor "
                    + "JOIN staff actor_profile ON actor_profile.user_id = actor.id "
                    + "JOIN users target ON target.id = ? "
                    + "WHERE actor.id = ? AND actor.role = 'ADMIN' AND actor.is_active = TRUE)";
        };
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, targetUserId);
            if (editor != ProfileEditor.MEMBER_SELF)
                statement.setInt(2, actorUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        }
    }

    private void requireProfile(User profile) {
        if (profile == null)
            throw new IllegalArgumentException("Profile details must not be null.");
        requireId(profile.getId());
        requireText(profile.getFirstName(), "First name");
        requireText(profile.getLastName(), "Last name");
        requireText(profile.getEmail(), "Email");
    }

    /**
     * Switches another account's active status for an active admin with a staff
     * profile. Active accounts are deactivated and inactive accounts are reactivated.
     */
    public boolean setActiveStatusByAdmin(int adminUserId, int targetUserId) {
        requireId(adminUserId);
        requireId(targetUserId);
        if (adminUserId == targetUserId) {
            return false;
        }

        String sql = "UPDATE users SET is_active = NOT is_active WHERE id = ?";
        return DatabaseHelper.inTransaction(connection -> {
            if (!lockActiveAdminAndTarget(connection, adminUserId, targetUserId)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, targetUserId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private boolean lockActiveAdminAndTarget(Connection connection, int adminUserId, int targetUserId)
            throws SQLException {
        String lockSql = "SELECT id FROM users WHERE id IN (?, ?) ORDER BY id FOR UPDATE";
        int lockedRows = 0;
        try (PreparedStatement statement = connection.prepareStatement(lockSql)) {
            statement.setInt(1, adminUserId);
            statement.setInt(2, targetUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    lockedRows++;
                }
            }
        }
        if (lockedRows != 2) {
            return false;
        }

        String authorizationSql = "SELECT EXISTS (SELECT 1 FROM users admin_user "
                + "JOIN staff admin_staff ON admin_staff.user_id = admin_user.id "
                + "WHERE admin_user.id = ? AND admin_user.role = 'ADMIN' AND admin_user.is_active = TRUE)";
        try (PreparedStatement statement = connection.prepareStatement(authorizationSql)) {
            statement.setInt(1, adminUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        }
    }

    private boolean roleMatchesExistingProfiles(Connection connection, int userId, Role targetRole)
            throws SQLException {
        try (PreparedStatement lock = connection.prepareStatement("SELECT id FROM users WHERE id = ? FOR UPDATE")) {
            lock.setInt(1, userId);
            try (ResultSet resultSet = lock.executeQuery()) {
                if (!resultSet.next()) {
                    return false;
                }
            }
        }

        String sql = "SELECT EXISTS (SELECT 1 FROM members WHERE user_id = ?) AS has_member, "
                + "EXISTS (SELECT 1 FROM staff WHERE user_id = ?) AS has_staff";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return false;
                }
                boolean hasMember = resultSet.getBoolean("has_member");
                boolean hasStaff = resultSet.getBoolean("has_staff");
                return switch (targetRole) {
                    case MEMBER -> !hasStaff;
                    case STAFF -> !hasMember;
                    case ADMIN -> hasStaff && !hasMember;
                };
            }
        }
    }

    /**
     * Changes the caller's own password if the stored hash is still the one
     * that the service verified against the current password. This compare-and-
     * update prevents a concurrent password reset from being silently overwritten.
     * Raw passwords must never be passed to this DAO method.
     */
    public boolean changeOwnPassword(
            int userId, String verifiedCurrentPasswordHash, String newPasswordHash) {
        requireId(userId);
        requirePasswordHash(verifiedCurrentPasswordHash, "Verified current password hash");
        requirePasswordHash(newPasswordHash, "New password hash");
        String sql = "UPDATE users SET password_hash = ? WHERE id = ? AND password_hash = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, newPasswordHash);
                statement.setInt(2, userId);
                statement.setString(3, verifiedCurrentPasswordHash);
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Resets any user's password only when the acting account is an active
     * administrator with a staff profile. Password hashing belongs in the
     * service layer; both values must be encoded password hashes, not passwords.
     */
    public boolean resetUserPassword(int adminUserId, int targetUserId, String newPasswordHash) {
        requireId(adminUserId);
        requireId(targetUserId);
        requirePasswordHash(newPasswordHash, "New password hash");
        String sql = "UPDATE users AS target SET password_hash = ? "
                + "WHERE target.id = ? "
                + "AND EXISTS (SELECT 1 FROM users admin_user "
                + "JOIN staff admin_staff ON admin_staff.user_id = admin_user.id "
                + "WHERE admin_user.id = ? AND admin_user.role = 'ADMIN' AND admin_user.is_active = TRUE)";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, newPasswordHash);
                statement.setInt(2, targetUserId);
                statement.setInt(3, adminUserId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private void requirePasswordHash(String value, String fieldName) {
        requireText(value, fieldName);
        if (value.length() > 255) {
            throw new IllegalArgumentException(fieldName + " must not exceed 255 characters.");
        }
    }

    private User mapUser(ResultSet resultSet, boolean includePasswordHash) throws SQLException {
        User user = new User();
        user.setId(resultSet.getInt("id"));
        user.setFirstName(resultSet.getString("first_name"));
        user.setLastName(resultSet.getString("last_name"));
        user.setRole(Role.valueOf(resultSet.getString("role")));
        user.setEmail(resultSet.getString("email"));

        String gender = resultSet.getString("gender");
        user.setGender(gender == null ? null : Gender.valueOf(gender));
        user.setPhone(resultSet.getString("phone"));
        user.setActive(resultSet.getBoolean("is_active"));
        if (includePasswordHash) {
            user.setPasswordHash(resultSet.getString("password_hash"));
        }
        return user;
    }

    private void bindUser(PreparedStatement statement, User user) throws SQLException {
        statement.setString(1, user.getFirstName());
        statement.setString(2, user.getLastName());
        statement.setString(3, user.getRole().name());
        statement.setString(4, user.getEmail());
        if (user.getGender() == null) {
            statement.setNull(5, java.sql.Types.VARCHAR);
        } else {
            statement.setString(5, user.getGender().name());
        }
        statement.setString(6, user.getPhone());
    }

    private void requireUser(User user, boolean requirePasswordHash) {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null.");
        }
        requireText(user.getFirstName(), "First name");
        requireText(user.getLastName(), "Last name");
        requireText(user.getEmail(), "Email");
        if (user.getRole() == null) {
            throw new IllegalArgumentException("User role must not be null.");
        }
        if (requirePasswordHash) {
            requireText(user.getPasswordHash(), "Password hash");
        }
    }

    private void requireId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("A positive user id is required.");
        }
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
    }
}
