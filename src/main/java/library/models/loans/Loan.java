package main.java.library.models.loans;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Loan {
    private int id;
    private int bookCopyId;
    private String bookCopyDisplayName;
    private String bookTitle;
    private String barcode;
    private String bookAuthor;
    private int borrowerId;
    private String borrowerName;

    private int loanedByStaffId;
    private String loanedByStaffName;

    private Integer receivedByStaffId;
    private String receivedByStaffName;

    private LocalDateTime loanedAt;
    private LocalDateTime dueAt;
    private LocalDateTime returnedAt;
    private BigDecimal fineRatePerDay;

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

    public String getBookCopyDisplayName() {
        return bookCopyDisplayName;
    }

    public void setBookCopyDisplayName(String bookCopyDisplayName) {
        this.bookCopyDisplayName = bookCopyDisplayName;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    public String getBarcode() {
        return barcode;
    }

    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }

    public String getBookAuthor() {
        return bookAuthor;
    }

    public void setBookAuthor(String bookAuthor) {
        this.bookAuthor = bookAuthor;
    }

    public int getBorrowerId() {
        return borrowerId;
    }

    public void setBorrowerId(int borrowerId) {
        this.borrowerId = borrowerId;
    }

    public String getBorrowerName() {
        return borrowerName;
    }

    public void setBorrowerName(String borrowerName) {
        this.borrowerName = borrowerName;
    }

    public int getLoanedByStaffId() {
        return loanedByStaffId;
    }

    public void setLoanedByStaffId(int loanedByStaffId) {
        this.loanedByStaffId = loanedByStaffId;
    }

    public String getLoanedByStaffName() {
        return loanedByStaffName;
    }

    public void setLoanedByStaffName(String loanedByStaffName) {
        this.loanedByStaffName = loanedByStaffName;
    }

    public Integer getReceivedByStaffId() {
        return receivedByStaffId;
    }

    public void setReceivedByStaffId(Integer receivedByStaffId) {
        this.receivedByStaffId = receivedByStaffId;
    }

    public String getReceivedByStaffName() {
        return receivedByStaffName;
    }

    public void setReceivedByStaffName(String receivedByStaffName) {
        this.receivedByStaffName = receivedByStaffName;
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
