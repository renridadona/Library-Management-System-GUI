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
import main.java.library.interfaces.MemberDao;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/** JDBC persistence for member profiles. A member profile belongs to a MEMBER user. */
public class JdbcMemberDao implements MemberDao {

    private static final String SELECT_COLUMNS = "m.id, m.user_id, m.membership_number, "
            + "m.joined_at, m.status, m.max_active_loans, u.first_name, u.last_name, "
            + "u.role, u.email, u.gender, u.phone, u.is_active";

    private static final String FROM_JOINED = " FROM members m JOIN users u ON u.id = m.user_id";

    @Override
    public Member findById(int id) {
        requireId(id, "member");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE m.id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapMember(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find member with id " + id + ".", exception);
        }
    }

    /** Finds the member profile associated with a user account. */
    public Member findByUserId(int userId) {
        requireId(userId, "user");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE m.user_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapMember(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find member profile for user " + userId + ".", exception);
        }
    }

    @Override
    public List<Member> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " ORDER BY m.id";
        List<Member> members = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                members.add(mapMember(resultSet));
            }
            return members;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list members.", exception);
        }
    }

    @Override
    public boolean create(Member entity) {
        int userId = requireMember(entity, false);
        String sql = "INSERT INTO members (user_id, membership_number, joined_at, status, max_active_loans) "
                + "VALUES (?, ?, COALESCE(?, CURRENT_TIMESTAMP), ?, ?)";
        int[] generatedId = {-1};
        LocalDateTime joinedAt = entity.getJoinedAt();

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!hasRequiredUserRole(connection, userId)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, userId);
                statement.setString(2, entity.getMembershipNumber().trim());
                setTimestamp(statement, 3, joinedAt);
                statement.setString(4, entity.getStatus().name());
                statement.setInt(5, entity.getMaxActiveLoans());

                if (statement.executeUpdate() != 1) {
                    return false;
                }
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated member id.");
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
            if (joinedAt == null) {
                entity.setJoinedAt(LocalDateTime.now());
            }
        }
        return created;
    }

    @Override
    public boolean delete(int id) {
        requireId(id, "member");
        String sql = "DELETE FROM members WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    /** Finds a profile by its unique membership number. */
    public Member findByMembershipNumber(String membershipNumber) {
        requireText(membershipNumber, "Membership number");
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE m.membership_number = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, membershipNumber.trim());
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapMember(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find member by membership number.", exception);
        }
    }

    @Override
    public boolean update(Member entity) {
        int userId = requireMember(entity, true);
        String sql = "UPDATE members SET user_id = ?, membership_number = ?, status = ?, "
                + "max_active_loans = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            if (!hasRequiredUserRole(connection, userId)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, userId);
                statement.setString(2, entity.getMembershipNumber().trim());
                statement.setString(3, entity.getStatus().name());
                statement.setInt(4, entity.getMaxActiveLoans());
                statement.setInt(5, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /** Creates a MEMBER user and profile atomically; the actor must be active staff or admin. */
    public boolean createByStaff(int actorUserId, User user, String membershipNumber,
                                 MemberStatus status, int maxActiveLoans) {
        requireId(actorUserId, "acting user");
        if (user == null) {
            throw new IllegalArgumentException("User must not be null.");
        }
        requireText(user.getFirstName(), "First name");
        requireText(user.getLastName(), "Last name");
        requireText(user.getEmail(), "Email");
        requireText(user.getPasswordHash(), "Password hash");
        requireText(membershipNumber, "Membership number");
        if (status == null) {
            throw new IllegalArgumentException("Member status must not be null.");
        }
        if (maxActiveLoans < 0) {
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        }

        String insertUser = "INSERT INTO users (first_name, last_name, role, email, gender, phone, password_hash, is_active) "
                + "VALUES (?, ?, 'MEMBER', ?, ?, ?, ?, TRUE)";
        String insertMember = "INSERT INTO members (user_id, membership_number, status, max_active_loans) "
                + "VALUES (?, ?, ?, ?)";
        int[] ids = {-1, -1};

        boolean created = DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveStaffOrAdminActor(connection, actorUserId)) {
                return false;
            }

            try (PreparedStatement statement = connection.prepareStatement(insertUser, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, user.getFirstName().trim());
                statement.setString(2, user.getLastName().trim());
                statement.setString(3, user.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
                if (user.getGender() == null) statement.setNull(4, Types.VARCHAR);
                else statement.setString(4, user.getGender().name());
                if (user.getPhone() == null || user.getPhone().isBlank()) statement.setNull(5, Types.VARCHAR);
                else statement.setString(5, user.getPhone().trim());
                statement.setString(6, user.getPasswordHash());

                if (statement.executeUpdate() != 1) return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("The database did not return the generated user id.");
                    ids[0] = keys.getInt(1);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(insertMember, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, ids[0]);
                statement.setString(2, membershipNumber.trim());
                statement.setString(3, status.name());
                statement.setInt(4, maxActiveLoans);
                if (statement.executeUpdate() != 1) return false;
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("The database did not return the generated member id.");
                    ids[1] = keys.getInt(1);
                }
            }
            return true;
        });

        if (created) {
            user.setId(ids[0]);
            user.setRole(Role.MEMBER);
            user.setActive(true);
        }
        return created;
    }

    /** Updates membership status and loan limit; the actor must be active staff or admin. */
    public boolean updateByStaff(int actorUserId, int memberId, MemberStatus status, int maxActiveLoans) {
        return updateByStaff(actorUserId, memberId, status, maxActiveLoans, null);
    }

    @Override
    public boolean updateByStaff(int actorUserId, int memberId, MemberStatus status, int maxActiveLoans,
            LocalDateTime joinedAt) {
        requireId(actorUserId, "acting user");
        requireId(memberId, "member");
        if (status == null) throw new IllegalArgumentException("Member status must not be null.");
        if (maxActiveLoans < 0) throw new IllegalArgumentException("Maximum active loans must not be negative.");

        String sql = "UPDATE members SET status = ?, max_active_loans = ?, "
                + "joined_at = COALESCE(?, joined_at) WHERE id = ?";
        return DatabaseHelper.inTransaction(connection -> {
            if (!hasActiveStaffOrAdminActor(connection, actorUserId)) return false;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, status.name());
                statement.setInt(2, maxActiveLoans);
                setTimestamp(statement, 3, joinedAt);
                statement.setInt(4, memberId);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private Member mapMember(ResultSet resultSet) throws SQLException {
        Member member = new Member();
        member.setId(resultSet.getInt("id"));
        member.setUserId(resultSet.getInt("user_id"));
        member.setMembershipNumber(resultSet.getString("membership_number"));
        Timestamp joinedAt = resultSet.getTimestamp("joined_at");
        member.setJoinedAt(joinedAt == null ? null : joinedAt.toLocalDateTime());
        member.setStatus(MemberStatus.valueOf(resultSet.getString("status")));
        member.setMaxActiveLoans(resultSet.getInt("max_active_loans"));

        User user = new User();
        user.setId(member.getUserId());
        user.setFirstName(resultSet.getString("first_name"));
        user.setLastName(resultSet.getString("last_name"));
        user.setRole(Role.valueOf(resultSet.getString("role")));
        user.setEmail(resultSet.getString("email"));
        String gender = resultSet.getString("gender");
        user.setGender(gender == null ? null : Gender.valueOf(gender));
        user.setPhone(resultSet.getString("phone"));
        user.setActive(resultSet.getBoolean("is_active"));
        member.setUser(user);
        return member;
    }

    private boolean hasRequiredUserRole(Connection connection, int userId) throws SQLException {
        String sql = "SELECT role FROM users WHERE id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && Role.MEMBER.name().equals(resultSet.getString("role"));
            }
        }
    }

    private boolean hasActiveStaffOrAdminActor(Connection connection, int actorUserId) throws SQLException {
        String sql = "SELECT EXISTS (SELECT 1 FROM users u JOIN staff s ON s.user_id = u.id "
                + "WHERE u.id = ? AND u.is_active = TRUE AND u.role IN ('STAFF', 'ADMIN'))";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, actorUserId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() && resultSet.getBoolean(1);
            }
        }
    }

    private int requireMember(Member member, boolean requireId) {
        if (member == null) {
            throw new IllegalArgumentException("Member must not be null.");
        }
        if (requireId) {
            requireId(member.getId(), "member");
        }
        requireText(member.getMembershipNumber(), "Membership number");
        if (member.getStatus() == null) {
            throw new IllegalArgumentException("Member status must not be null.");
        }
        if (member.getMaxActiveLoans() < 0) {
            throw new IllegalArgumentException("Maximum active loans must not be negative.");
        }
        int userId = member.getUserId();
        if (member.getUser() != null) {
            int nestedUserId = member.getUser().getId();
            if (userId > 0 && nestedUserId > 0 && userId != nestedUserId) {
                throw new IllegalArgumentException("Member user id does not match the associated user.");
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

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
    }
}
