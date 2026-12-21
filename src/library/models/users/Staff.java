package library.models.users;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Staff {
    private int id;
    private int userId;
    private User user;
    private LocalDateTime hiredAt;
    private String position;
    private Role role = Role.STAFF;
    private int maxActiveLoans = 5;
    private BigDecimal salary;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }
    public int getUserId() {
        return userId;
    }
    public void setUserId(int userId) {
        this.userId = userId;
    }
    public User getUser() {
        return user;
    }
    public void setUser(User user) {
        this.user = user;
    }
    public LocalDateTime getHiredAt() {
        return hiredAt;
    }
    public void setHiredAt(LocalDateTime hiredAt) {
        this.hiredAt = hiredAt;
    }
    public String getPosition() {
        return position;
    }
    public void setPosition(String position) {
        this.position = position;
    }
    public Role getRole() {
        return role;
    }
    public void setRole(Role role) {
        this.role = role;
    }
    public BigDecimal getSalary() {
        return salary;
    }
    public void setSalary(BigDecimal salary) {
        this.salary = salary;
    }
    public int getMaxActiveLoans() {
        return maxActiveLoans;
    }
    public void setMaxActiveLoans(int maxActiveLoans) {
        this.maxActiveLoans = maxActiveLoans;
    }
    
}