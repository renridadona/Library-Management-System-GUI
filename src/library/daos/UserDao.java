package library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import library.interfaces.CrudService;
import library.models.users.Gender;
import library.models.users.Role;
import library.models.users.User;
import library.utils.DatabaseConnection;
import library.utils.DatabaseHelper;

/** JDBC persistence for user accounts. */
public class UserDao implements CrudService<User> {

    private static final String SELECT_COLUMNS =
            "id, first_name, last_name, role, email, gender, phone, is_active";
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
        String sql = "SELECT " + SELECT_AUTH_COLUMNS + " FROM users WHERE email = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapUser(resultSet, true) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find user by email.", exception);
        }
    }

    @Override
    public List<User> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM users ORDER BY id";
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
        String sql = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        int[] generatedId = {-1};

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
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bindUser(statement, entity);
                statement.setBoolean(7, entity.isActive());
                statement.setInt(8, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Replaces the stored password hash. Hashing and password-policy checks
     * belong in the service layer; this method must not receive a raw password.
     */
    public boolean changePassword(int userId, String newPasswordHash) {
        requireId(userId);
        requireText(newPasswordHash, "Password hash");
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, newPasswordHash);
                statement.setInt(2, userId);
                return statement.executeUpdate() == 1;
            }
        });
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
