package library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import library.models.users.Staff;

public class Fine {
    private int id;
    private int loanId;
    private Loan loan;
    private int daysOverdue;
    private BigDecimal amount;
    private LocalDateTime issuedAt;
    private LocalDateTime paidAt;
    private FineStatus status = FineStatus.UNPAID;
    private Integer paidByStaffId;
    private Staff paidByStaff;
    private BigDecimal fineRate;
    private PaymentMethod paymentMethod;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }
    public int getLoanId() {
        return loanId;
    }
    public void setLoanId(int loanId) {
        this.loanId = loanId;
    }
    public Loan getLoan() {
        return loan;
    }
    public void setLoan(Loan loan) {
        this.loan = loan;
    }
    public int getDaysOverdue() {
        return daysOverdue;
    }
    public void setDaysOverdue(int daysOverdue) {
        this.daysOverdue = daysOverdue;
    }
    public BigDecimal getAmount() {
        return amount;
    }
    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }
    public void setIssuedAt(LocalDateTime issuedAt) {
        this.issuedAt = issuedAt;
    }
    public LocalDateTime getPaidAt() {
        return paidAt;
    }
    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }
    public FineStatus getStatus() {
        return status;
    }
    public void setStatus(FineStatus status) {
        this.status = status;
    }
    public Integer getPaidByStaffId() {
        return paidByStaffId;
    }
    public void setPaidByStaffId(Integer paidByStaffId) {
        this.paidByStaffId = paidByStaffId;
    }
    public Staff getPaidByStaff() {
        return paidByStaff;
    }
    public void setPaidByStaff(Staff paidByStaff) {
        this.paidByStaff = paidByStaff;
    }
    public BigDecimal getFineRate() {
        return fineRate;
    }
    public void setFineRate(BigDecimal fineRate) {
        this.fineRate = fineRate;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }
}
