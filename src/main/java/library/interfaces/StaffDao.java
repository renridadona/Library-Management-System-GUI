package main.java.library.interfaces;

import main.java.library.models.users.Staff;
import main.java.library.models.users.User;

public interface StaffDao extends CrudService<Staff> {
    Staff findByUserId(int userId);

    boolean createStaffByAdmin(int actorUserId, User user, Staff staff);

    boolean createAdminByAdmin(int actorUserId, User user, Staff staff);

    boolean bootstrapFirstAdmin(User user, Staff staff);

    boolean updateByAdmin(int actorUserId, Staff staff);

    boolean promoteToAdminByAdmin(int actorUserId, int staffUserId);

    boolean demoteAdminByAdmin(int actorUserId, int adminUserId);
}
