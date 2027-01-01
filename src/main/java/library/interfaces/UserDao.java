package main.java.library.interfaces;

import main.java.library.models.users.User;

public interface UserDao extends CrudService<User> {
    User findByEmailForAuthentication(String email);

    User findByIdForAuthentication(int id);

    boolean updateByAdmin(int adminUserId, User entity);

    boolean updateOwnMemberProfile(User profile);

    boolean updateMemberProfileByStaff(int staffUserId, int memberUserId, User profile);

    boolean updateProfileByAdmin(int adminUserId, int targetUserId, User profile);

    boolean setActiveStatusByAdmin(int adminUserId, int targetUserId);

    boolean changeOwnPassword(
            int userId, String verifiedCurrentPasswordHash, String newPasswordHash);

    boolean resetUserPassword(int adminUserId, int targetUserId, String newPasswordHash);
}
