package library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import library.models.catalogs.BookCopy;
import library.models.users.Staff;
import library.models.users.User;

public class Loan {
    private int id;
    private int bookCopyId;
    private BookCopy bookCopy;
    
    private int borrowerId;
    private User borrower;

    private int loanedByStaffId;
    private Staff loanedByStaff;

    private Integer receivedByStaffId;
    private Staff receivedByStaff;

    private LocalDateTime loanedAt;
    private LocalDateTime dueAt;
    private LocalDateTime returnedAt;
    private BigDecimal fineRatePerDay;

    private List<Fine> fines;

    public List<Fine> getFines() {
        return fines;
    }

    public void setFines(List<Fine> fines) {
        this.fines = fines;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getBookCopyId() {
        return bookCopyId;
    }

    public void setBookCopyId(int bookCopyId) {
        this.bookCopyId = bookCopyId;
    }

    public BookCopy getBookCopy() {
        return bookCopy;
    }

    public void setBookCopy(BookCopy bookCopy) {
        this.bookCopy = bookCopy;
    }

    public int getBorrowerId() {
        return borrowerId;
    }

    public void setBorrowerId(int borrowerId) {
        this.borrowerId = borrowerId;
    }

    public User getBorrower() {
        return borrower;
    }

    public void setBorrower(User borrower) {
        this.borrower = borrower;
    }

    public int getLoanedByStaffId() {
        return loanedByStaffId;
    }

    public void setLoanedByStaffId(int loanedByStaffId) {
        this.loanedByStaffId = loanedByStaffId;
    }

    public Staff getLoanedByStaff() {
        return loanedByStaff;
    }

    public void setLoanedByStaff(Staff loanedByStaff) {
        this.loanedByStaff = loanedByStaff;
    }

    public Integer getReceivedByStaffId() {
        return receivedByStaffId;
    }

    public void setReceivedByStaffId(Integer receivedByStaffId) {
        this.receivedByStaffId = receivedByStaffId;
    }

    public Staff getReceivedByStaff() {
        return receivedByStaff;
    }

    public void setReceivedByStaff(Staff receivedByStaff) {
        this.receivedByStaff = receivedByStaff;
    }

    public LocalDateTime getLoanedAt() {
        return loanedAt;
    }

    public void setLoanedAt(LocalDateTime loanedAt) {
        this.loanedAt = loanedAt;
    }

    public LocalDateTime getDueAt() {
        return dueAt;
    }

    public void setDueAt(LocalDateTime dueAt) {
        this.dueAt = dueAt;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public void setReturnedAt(LocalDateTime returnedAt) {
        this.returnedAt = returnedAt;
    }

    public BigDecimal getFineRatePerDay() {
        return fineRatePerDay;
    }

    public void setFineRatePerDay(BigDecimal fineRatePerDay) {
        this.fineRatePerDay = fineRatePerDay;
    }
}
