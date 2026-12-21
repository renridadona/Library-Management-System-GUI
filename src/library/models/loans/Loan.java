package library.models.loans;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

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
    private Staff loanedBySaff;

    private int recievedByStaffId;
    private Staff recievedByStaff;

    private LocalDateTime loanedAt;
    private LocalDateTime dueAt;
    private LocalDateTime returnedAt;

    private double rate = 0.5;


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

    public Staff getLoanedBySaff() {
        return loanedBySaff;
    }

    public void setLoanedBySaff(Staff loanedBySaff) {
        this.loanedBySaff = loanedBySaff;
    }

    public int getRecievedByStaffId() {
        return recievedByStaffId;
    }

    public void setRecievedByStaffId(int recievedByStaffId) {
        this.recievedByStaffId = recievedByStaffId;
    }

    public Staff getRecievedByStaff() {
        return recievedByStaff;
    }

    public void setRecievedByStaff(Staff recievedByStaff) {
        this.recievedByStaff = recievedByStaff;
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

    public double getRate() {
        return rate;
    }

    public void setRate(double rate) {
        this.rate = rate;
    }

    public boolean isReturned() {
        return returnedAt != null;
    }

    public boolean isOverdue() {
        return !isReturned() && LocalDateTime.now().isAfter(dueAt);
    }

    public LoanStatus getStatus() {
        if (isReturned()) return LoanStatus.RETURNED;
        if (isOverdue()) return LoanStatus.OVERDUE;
        return LoanStatus.BORROWED;
    }

    /** Days past the due date (0 if on time). Uses today's date if not yet returned. */
    public long getDaysLate() {
        LocalDateTime end = isReturned() ? returnedAt : LocalDateTime.now();
        return Math.max(0, ChronoUnit.DAYS.between((dueAt), end));
    }

    //** Gets the late return fee based on the rate of the loan */
    public double getLateFee() {
        return (double)getDaysLate() * rate;
    }

}
