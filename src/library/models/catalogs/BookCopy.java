package library.models.catalogs;

import java.util.List;

import library.models.loans.Loan;

public class BookCopy {
    private int id;
    private int bookId;
    private Book book;
    private String barcode;
    private CopyStatus status = CopyStatus.INCIRCULATION;
    private List<Loan> loans;

    public int getId() {
        return id;
    }
    public void setId(int id) {
        this.id = id;
    }
    public int getBookId() {
        return bookId;
    }
    public void setBookId(int bookId) {
        this.bookId = bookId;
    }
    public Book getBook() {
        return book;
    }
    public void setBook(Book book) {
        this.book = book;
    }
    public String getBarcode() {
        return barcode;
    }
    public void setBarcode(String barcode) {
        this.barcode = barcode;
    }
    public CopyStatus getStatus() {
        return status;
    }
    public void setStatus(CopyStatus status) {
        this.status = status;
    }
    public List<Loan> getLoans() {
        return loans;
    }
    public void setLoans(List<Loan> loans) {
        this.loans = loans;
    }
}

