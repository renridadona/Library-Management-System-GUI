package main.java.library.models.catalogs;

public class BookCopy {
    private int id;
    private int bookId;
    private String title; // Fetch title from book table in place of Book object, just saves resources
    private String barcode;
    private CopyStatus status = CopyStatus.INCIRCULATION;
    private boolean hasActiveLoan;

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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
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

    public boolean hasActiveLoan() {
        return hasActiveLoan;
    }

    public void setHasActiveLoan(boolean hasActiveLoan) {
        this.hasActiveLoan = hasActiveLoan;
    }

    /**
     * Returns an application-only availability label without changing persisted
     * copy status.
     */
    public String getDisplayStatus() {
        if (status == null) {
            return "-";
        }
        if (status == CopyStatus.INCIRCULATION) {
            return hasActiveLoan ? "BORROWED" : "AVAILABLE";
        }
        return status.name();
    }

}
