package main.java.library.interfaces;

import java.util.List;
import java.time.LocalDateTime;

import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.User;

public interface MemberDao extends CrudService<Member> {
    Member findByUserId(int userId);

    Member findByMembershipNumber(String membershipNumber);

    boolean createByStaff(int actorUserId, User user, String membershipNumber,
            MemberStatus status, int maxActiveLoans);

    boolean updateByStaff(int actorUserId, int memberId, MemberStatus status, int maxActiveLoans);

    default boolean updateByStaff(int actorUserId, int memberId, MemberStatus status,
            int maxActiveLoans, LocalDateTime joinedAt) {
        return updateByStaff(actorUserId, memberId, status, maxActiveLoans);
    }
}
