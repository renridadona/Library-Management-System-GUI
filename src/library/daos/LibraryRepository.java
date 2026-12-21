package library.daos;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import library.exceptions.LibraryException;
import library.models.Library;
import library.models.Student;
import library.models.catalogs.Book;
import library.models.loans.Loan;
import library.models.users.Staff;
import library.models.users.User;
import library.services.LibraryService;
import library.services.StudentRegistryService;
import library.uis.TablePrinter;
import library.utils.FileManager;

public class LibraryRepository {
   
    private final Library library;

    private String[] bookHeaders = {"ID", "Title", "Author", "Year", "Status"};

    private List<String[]> rows = new ArrayList<>();
    
    public LibraryRepository() {
        library = null;
    }

    public LibraryRepository(String name, String location, String contactNumber, int yearEst) {
        library = new Library(name, location, contactNumber, yearEst);
    }

    // ----- getter/setter methods -----
    
    public String getName() {
        return library.getName();
    }

    public int getNextBookId() {
        return library.getNextBookId();
    }

    public int getNextLoanTransactionId() {
        return library.getNextLoanTransactionId();
    }

    public int getNextUserId() {
        return library.getNextUserId();
    }

    public void setNextBookId(int nextBookId) {
        library.setNextBookId(nextBookId);
    }

    public void setNextLoanTransactionId(int nextLoanTransactionId) {
        library.setNextLoanTransactionId(nextLoanTransactionId);
    }

    public void setNextUserId(int nextUserId) {
        library.setNextUserId(nextUserId);
    }

    // ---- Lookups -----

    // find an object and return it from the id
    public Book findBook(int id) {
        for (Book b : library.getBooks()) if (b.getId() == id) return b;
        return null;
    }

    public User findUser(int id) {
        for (User u : library.getUsers()) if (u.getId() == id) return u;
        return null; 
    }

    public Staff findStaff(int id) {
        User u = findUser(id);
        return (u instanceof Staff s) ? s : null;
    }

    // ----- Listings -----

    // search book by author or title
    public boolean searchBooks(String title) {
        String[] headers = {"ID", "Title", "Author", "Year", "Status", "Borrower"};
        int count = 0;

        for (Book b : library.getBooks()) {
            if (b.getTitle().toLowerCase().contains(title) || b.getAuthor().toLowerCase().contains(title)) {
                String borrower = findActiveLoan(b.getId()) == null ? "N/A" : findActiveLoan(b.getId()).getBorrower().getName();
                rows.add(new String[] {
                    String.valueOf(b.getId()),
                    b.getTitle(),
                    b.getAuthor(),
                    String.valueOf(b.getYear()),
                    b.getStatus(),
                    borrower
                });
                count++;
            }
        }
        if (rows.isEmpty()) {
            return false;
        }
        System.out.println("\n====== Search result (" + count + " found)======");

        TablePrinter.print(headers, rows);
        rows.clear();
        return true;
    }

    // shows every book in the list
    public void listBooks() {
        int count = 0;
        
        for (Book b : library.getBooks()) {
            rows.add(new String[] {
                String.valueOf(b.getId()),
                b.getTitle(),
                b.getAuthor(),
                String.valueOf(b.getYear()),
                b.getStatus()
            });
            count++;
        }
        if (rows.isEmpty()) {
            return;
        }
        System.out.println("\n====== " + count + " Listed Books ======");

        TablePrinter.print(bookHeaders, rows);
        rows.clear();
    }

    public void listStaff() {
        String[] headers = {"ID", "Name", "Gender", "Age", "Phone Number", "Hired Date", "Position", "Salary"};
        int count = 0;
        
        for (User u : library.getUsers().stream().filter(u -> u.isActive()).toList()) {
            if (u instanceof Staff s) {
                rows.add(new String[] {
                    String.valueOf(s.getId()),
                    s.getName(),
                    s.getGender(),
                    String.valueOf(s.getAge()),
                    s.getPhone(),
                    String.valueOf(s.getHiredDate()),
                    s.getPosition(),
                    String.format("$%,.2f", s.getSalary()),
                });
                count++;
            }
        }
        if (rows.isEmpty()){
            return;
        }
        System.out.println("\n====== " + count + " Hired Staff ======");

        TablePrinter.print(headers, rows);
        rows.clear();
    }

    public void listStudents() {
        String[] headers = {"ID", "Name", "Gender", "Age", "Phone Number", "Course", "Year"};
        int count = 0;
        
        for (User u : library.getUsers()) {
            if (u instanceof Student s) {
                rows.add(new String[] {
                    String.valueOf(s.getId()),
                    s.getName(),
                    s.getGender(),
                    String.valueOf(s.getAge()),
                    s.getPhone(),
                    s.getCourse(),
                    String.valueOf(s.getYear())
                });
                count++;
            }
        }
        if (rows.isEmpty()){
            return;
        }
        System.out.println("\n====== " + count + " Registered Students ======");

        TablePrinter.print(headers, rows);
        rows.clear();
    }

    public void listLoans() {
        String[] headers = {"ID", "Book", "Borrower", "Lender", "Date Loaned", "Date Due", "Date Returned", "Status", "Rate", "Late Fees"};
        int count = 0;
        
        for (Loan t : library.getLoans()) {
            rows.add(new String[] {
                String.valueOf(t.getId()),
                t.getBookLoan().getTitle(),
                t.getBorrower().getName(),
                t.getAssignedLender().getName(),
                String.valueOf(t.getDateLoaned()),
                String.valueOf(t.getDateDue()),
                t.getDateReturned() == null ? "N/A" : String.valueOf(t.getDateReturned()),
                t.getStatus(),
                String.format("$%,.2f", t.getRate()),
                String.format("$%,.2f", t.getLateFee()) 
            });
            count++;
        }
        if (rows.isEmpty()){
            return;
        }
        System.out.println("\n====== " + count + " Listed Loans ======");

        TablePrinter.print(headers, rows);
        rows.clear();
    }

    public void listPendingLoans() {
        String[] headers = {"ID", "Book", "Borrower", "Date Loaned", "Date Due", "Status", "Days Late", "Rate", "Late Fees"};
        int count = 0;
        
        for (Loan t : library.getLoans()) {
            if (t.getDateReturned() == null) {
                    rows.add(new String[] {
                    String.valueOf(t.getId()),
                    t.getBookLoan().getTitle(),
                    t.getBorrower().getName(),
                    String.valueOf(t.getDateLoaned()),
                    String.valueOf(t.getDateDue()),
                    t.getStatus(),
                    String.valueOf(t.getDaysLate()),
                    String.format("$%,.2f", t.getRate()),
                    String.format("$%,.2f", t.getLateFee()) 
                });
                count++;
            }
        } 
        if (rows.isEmpty()){
            return;
        }
        System.out.println("\n====== " + count + " Pending Loans ======");

        TablePrinter.print(headers, rows);
        rows.clear();
    }

    public void listOverDueLoans() {
        String[] headers = {"ID", "Book", "Borrower", "Date Loaned", "Date Due", "Days Late", "Rate", "Late Fees"};
        int count = 0;
        
        for (Loan t : library.getLoans()) {
            if (t.isOverdue()) {
                    rows.add(new String[] {
                    String.valueOf(t.getId()),
                    t.getBookLoan().getTitle(),
                    t.getBorrower().getName(),
                    String.valueOf(t.getDateLoaned()),
                    String.valueOf(t.getDateDue()),
                    String.valueOf(t.getDaysLate()),
                    String.format("$%,.2f", t.getRate()),
                    String.format("$%,.2f", t.getLateFee()) 
                });
                count++;
            }
        } 
        if (rows.isEmpty()){
            return;
        }
        System.out.println("\n====== " + count + " OverDue Loans ======");

        TablePrinter.print(headers, rows);
        rows.clear();
    }

    // ----- Books -----

    // method lend book
    public Loan lendBook(Book bookloan, User borrower, Staff assignedLender, double rate) {
        if (!addLoans(library.getNextLoanTransactionId(), bookloan, borrower, assignedLender, rate))
            return null;
        bookloan.setStatus(false);

        return library.getLoans().getLast();
    }

    // lend book (overrides the default users' due date)
    public Loan lendBook(Book bookloan, User borrower, Staff assignedLender, LocalDate DateDue, double rate) {
        if (bookloan.getStatusBool() == false){
            return null;
        }
        if (!addLoans(library.getNextLoanTransactionId(), bookloan, borrower, assignedLender, LocalDate.now(), DateDue, null, rate))
            return null;
        bookloan.setStatus(false);

        return library.getLoans().getLast();
    }

    // return the book
    public boolean returnBook(int id) throws LibraryException {
        for (Loan t : library.getLoans()) 
            if (t.getBookLoan().getId() == id && t.getDateReturned() == null) {
                t.setDateReturned(LocalDate.now());
                t.getBookLoan().setStatus(true);
                return true;
            }
        return false;
    }

    // add new library.getBooks() into the library
    public Book addBook(int id, String title, String author, int year, boolean status) {
        Book b = new Book(id, title, author, year, status);

        if (findBook(b.getId()) != null) return null;
        library.getBooks().add(b);

        library.setCapacity(library.getCapacity() + 1);
        if (b.getId() >= library.getNextBookId()) 
            library.setNextBookId(b.getId() + 1);
        return b;
    }

    // ----- Users -----

    public void addUser(User s) {
        library.getUsers().add(s);
        if (s.getId() >= library.getNextUserId())
            library.setNextUserId(s.getId() + 1);
    }

    // add staff into the list (composition)
    public boolean hireStaff(StudentRegistryService reg, int id, String name, String gender, int age, String phone, LocalDate hiredDate, String position, double salary, boolean active) throws LibraryException
    {
        User s = new Staff(id, name, gender, age, phone, hiredDate, position, salary, active);
        if (findUser(s.getId()) != null | reg.findStudent(id) != null) return false; // Because they will be in the same list, this just makes it easier to manage
        addUser(s);
        return true;
    }

    // add users into the list (aggregation)
    public boolean registerStudent(Student s) {
        if (findUser(s.getId()) != null || !s.isActive()) return false;
        addUser(s);
        return true;
    }

    public boolean removeUser(int id) throws LibraryException{      
        User u = findUser(id);
        
        // if null or not active
        if (u == null || !u.isActive()) return false;

        if (u instanceof Staff s) {
            // just soft delete if staff
            s.deactivate();
        } else {
            // remove reference from list if it's a student
            return library.getUsers().removeIf(s -> s.getId() == id);
        }
        return true;
    }

    // ----- Loans -----

    // create the transaction
    public boolean addLoans(int id, Book bookLoan, User borrower, Staff assignedLender, double rate) {
        Loan t = new Loan(id, bookLoan, borrower, assignedLender, rate);
        if (!library.getLoans().add(t)) return false;
        if (t.getId() >= library.getNextLoanTransactionId()) 
            library.setNextLoanTransactionId(t.getId() + 1);
        return true;
    }

    public boolean addLoans(int id, Book bookLoan, User borrower, Staff assignedLender, LocalDate dateLoaned, LocalDate dateDue, LocalDate dateReturned, double rate) {
        Loan t = new Loan(id, bookLoan, borrower, assignedLender, dateLoaned, dateDue, dateReturned, rate);
        if (!library.getLoans().add(t)) return false;
        if (t.getId() >= library.getNextLoanTransactionId()) 
            library.setNextLoanTransactionId(t.getId() + 1);
        return true;
    }

    public Loan findActiveLoan(int bookId) {
        for (Loan t : getLoans())
            if (!t.isReturned() && t.getBookLoan().getId() == bookId) return t;
        return null;
    }

    public int countActiveLoans(User u) {
        int count = 0;
        for (Loan t : getLoans())
            if (!t.isReturned() && t.getBorrower().getId() == u.getId()) count++;
        return count;
    }

    public boolean hasOverdueLoan(User u) {
        for (Loan t : getLoans())
            if (t.getBorrower().getId() == u.getId() && t.isOverdue()) return true;
        return false;
    }

    // Get ArrayList
    public List<Book> getBooks() { return (library.getBooks()); }
    public List<User> getUsers() { return library.getUsers(); }
    public List<Loan> getLoans() { return library.getLoans(); }

    public void load(LibraryService lib, StudentRegistryService reg) throws IOException, LibraryException { FileManager.load(lib, reg); }
    public void save(LibraryService lib, StudentRegistryService reg) throws IOException { FileManager.save(lib, reg); }

    public void saveBooks(LibraryService lib) throws IOException { FileManager.saveBooks(lib); }
    public void saveUsers(LibraryService lib) throws IOException { FileManager.saveUsers(lib); }
    public void saveLoans(LibraryService lib) throws IOException { FileManager.saveLoans(lib); }
}

