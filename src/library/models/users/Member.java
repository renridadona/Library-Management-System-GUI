package library.models.users;

import java.time.LocalDateTime;
import java.util.List;

import library.models.loans.Loan;

public class Member {
    private int id;
    private int userId;
    private User user = null;
    private String MembershipNumber;
    private LocalDateTime joinedAt;
    private Role role = Role.MEMBER;
    private MemberStatus status = MemberStatus.ACTIVE;
    private int maxActiveLoans = 3;
    private List<Loan> loans;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }
    public User getUser() {
        return user;
    }
    public void setUser(User user) {
        this.user = user;
    }
    public String getMembershipNumber() {
        return MembershipNumber;
    }
    public void setMembershipNumber(String membershipNumber) {
        MembershipNumber = membershipNumber;
    }
    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }
    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }
    public MemberStatus getStatus() {
        return status;
    }
    public void setStatus(MemberStatus status) {
        this.status = status;
    }
    public int getMaxActiveLoans() {
        return maxActiveLoans;
    }
    public void setMaxActiveLoans(int maxActiveLoans) {
        this.maxActiveLoans = maxActiveLoans;
    }
    public List<Loan> getLoans() {
        return loans;
    }
    public void setLoans(List<Loan> loans) {
        this.loans = loans;
    }
    public int getUserId() {
        return userId;
    }
    public void setUserId(int userId) {
        this.userId = userId;
    }
    public Role getRole() {
        return role;
    }
    public void setRole(Role role) {
        this.role = role;
    }
}
