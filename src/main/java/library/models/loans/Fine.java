package main.java.library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Fine {
    private int id;
    private int loanId;
    private String loanDisplayName;
    private int daysOverdue;
    private BigDecimal amount;
    private LocalDateTime issuedAt;
    private LocalDateTime paidAt;
    private FineStatus status = FineStatus.UNPAID;
    private Integer paidByStaffId;
    private String paidByStaffName;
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

    public String getLoanDisplayName() {
        return loanDisplayName;
    }

    public void setLoanDisplayName(String loanDisplayName) {
        this.loanDisplayName = loanDisplayName;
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

    public String getPaidByStaffName() {
        return paidByStaffName;
    }

    public void setPaidByStaffName(String paidByStaffName) {
        this.paidByStaffName = paidByStaffName;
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
