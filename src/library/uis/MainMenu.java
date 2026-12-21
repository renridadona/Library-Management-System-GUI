package library.uis;

import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Scanner;

import library.exceptions.LibraryException;
import library.models.Student;
import library.models.catalogs.Book;
import library.models.loans.Loan;
import library.services.LibraryService;
import library.services.StudentRegistryService;
import library.utils.Validator;

// ===== Console menu (started by Library.run()) =====

/**
 * Console menu. Only handles input/output; all rules live in Library.
 * Type "cancel" at any prompt to go back to the main menu.
 */
public class MainMenu {

    private final LibraryService libService;
    private final StudentRegistryService regService;
    private final Scanner in = new Scanner(System.in);

    // Determines if it should be in the library or registry menu
    private boolean libraryMode = true;

    /** Thrown when the user types "cancel" at a prompt. */
    private static class CancelledException extends RuntimeException {}

    /** Turns raw text into a validated value, or throws LibraryException. */
    private interface Parser<T> {
        T parse(String raw) throws LibraryException;
    }

    public MainMenu(LibraryService lib, StudentRegistryService reg) {
        this.libService = lib;
        this.regService = reg;
    }

    // =====================================================
    //  Main loop
    // =====================================================

    public void run() {
        try {
            libService.load();
        } catch (LibraryException e) {
            System.out.println("Warning: " + e.getMessage());
            System.out.println("Starting with empty data.");
        }

        try {
            while (true) {
                // Checks if it should show the menu or registry menu
                if (libraryMode) printMenu();
                else printRegistryMenu();
                
                int choice;
                try {
                    choice = Integer.parseInt(prompt("Choose an option"));
                } catch (NumberFormatException e) {
                    System.out.println("  ! Please enter a number from the menu.");
                    continue;
                }

                if (choice == 0) break; // Closes the application
                // Switch the menus
                if (choice == 99) {
                    libraryMode = !libraryMode;
                    continue;
                }

                // Check whether to dispach the library or registry functions
                try {
                    if (libraryMode) dispatch(choice);
                    else dispatchRegistry(choice);
                } catch (Exception e) {
                    System.out.println("Unable to switch modes - try again: \n" + e.getMessage());
                }
                
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed.");
        }

        try {
            libService.save();
            System.out.println("Data saved. Goodbye!");
        } catch (LibraryException e) {
            System.out.println("  ! " + e.getMessage());
        }
    }

    private void dispatch(int choice) {
        try {
            switch (choice) {
                case 1 -> listBooks();
                case 2 -> searchBooks();
                case 3 -> addBook();
                case 4 -> updateBook();
                case 5 -> listStudents();
                case 6 -> listStaff();
                case 7 -> registerStudent();
                case 8 -> registerStaff();
                case 9 -> removeLibraryUser();
                case 10 -> lendBook();
                case 11 -> returnBook();
                case 12 -> listLoans();
                case 13 -> listPendingLoans();
                case 14 -> listOverdue();
                default -> System.out.println("  ! Unknown option. Choose 0-12.");
            }
        } catch (CancelledException e) {
            System.out.println("  Cancelled.");
        } catch (LibraryException e) {
            System.out.println("  ! " + e.getMessage());
        } catch (NoSuchElementException e) {
            throw e; // input stream closed: let run() shut down cleanly
        } catch (RuntimeException e) {
            // last line of defence so one bug never crashes the whole program
            System.out.println("  ! Unexpected error: " + e);
        }
    }

    private void dispatchRegistry(int choice) {
        try {
            switch (choice) {
                case 1 -> listRegistryStudents();
                case 2 -> enrolStudent();
                case 3 -> removeRegistryStudent();
                default -> System.out.println("  ! Unknown option. Choose 0-3.");
            }
        } catch (CancelledException e) {
            System.out.println("  Cancelled.");
        } catch (LibraryException e) {
            System.out.println("  ! " + e.getMessage());
        } catch (NoSuchElementException e) {
            throw e; // input stream closed: let run() shut down cleanly
        } catch (RuntimeException e) {
            // last line of defence so one bug never crashes the whole program
            System.out.println("  ! Unexpected error: " + e);
        }
    }

    private void printMenu() {
        System.out.println();
        System.out.println("========== " + libService.getName() + " ==========");
        System.out.println(" BOOKS");
        System.out.println("   1. List all books");
        System.out.println("   2. Search books");
        System.out.println("   3. Add book");
        System.out.println("   4. Update book");
        System.out.println(" USERS");
        System.out.println("   5. List all Students");
        System.out.println("   6. List all Staff");
        System.out.println("   7. Register student");
        System.out.println("   8. Register staff");
        System.out.println("   9. Remove User");
        System.out.println(" LOANS");
        System.out.println("  10. Lend book");
        System.out.println("  11. Return book");
        System.out.println("  12. List all loans");
        System.out.println("  13. List pending loans");
        System.out.println("  14. List overdue loans");
        System.out.println("   0. Save & exit");
        System.out.println("  99. Switch to Student Registry Menu");
        System.out.println("(type 'cancel' at any prompt to return here)");
    }

    private void printRegistryMenu() {
        System.out.println();
        System.out.println("========== " + regService.getName() + " ==========");
        System.out.println("   1. List all Students");
        System.out.println("   2. Enrol Student");
        System.out.println("   3. Remove Student");
        System.out.println("   0. Save & exit");
        System.out.println("  99. Switch to Library Menu");
        System.out.println("(type 'cancel' at any prompt to return here)");
    }

    // =====================================================
    //  Registry
    // =====================================================
    
    private void listRegistryStudents() {
        regService.listStudents();
    }

    private void enrolStudent() throws LibraryException {
        String name = ask("Name", Validator::name);
        String gender = ask("Gender (Male/Female/Other)", Validator::gender);
        int age = ask("Age", raw -> Validator.studentAge(Validator.parseInt("Age", raw)));
        String phone = ask("Phone", Validator::phone);
        String course = ask("Course", raw -> Validator.text("Course", raw, 60));
        int year = ask("Year of study (1-6)", raw -> Validator.studentYear(Validator.parseInt("Year", raw)));

        regService.enrol(name, gender, age, phone, course, year);
        System.out.println("  Enrolled student with ID " + regService.getStudents().getLast().getId() + ".");
    }

    private void removeRegistryStudent() throws LibraryException {
        int id = askId("Student ID");

        if (regService.removeStudent(id)) {
            System.out.println("  Removed student with ID " + id + " from registry.");
        } else {
            System.out.println("  ! No student with ID " + id + " found in registry.");
        }
    }

    // =====================================================
    //  Books
    // =====================================================

    private void listBooks() {
        libService.listBooks();
    }

    private void searchBooks() throws LibraryException {
        String keyword = ask("Search (title or author)", raw -> Validator.required("Keyword", raw));
        if (!libService.searchBooks(keyword)) 
            System.out.println("  No books match \"" + keyword + "\".");
    }

    private void addBook() throws LibraryException {
        String title = ask("Title", raw -> Validator.text("Title", raw, 100));
    String author = ask("Author", raw -> Validator.text("Author", raw, 60));
    int year = ask("Year published", raw -> Validator.bookYear(Validator.parseInt("Year", raw)));

    Book b = libService.addBook(title, author, year);
    System.out.println("  Added: " + b);
    }

    private void updateBook() throws LibraryException {
        int id = askId("Book ID");
        Book current = libService.requireBook(id);
        System.out.println("  Editing: " + current);
        System.out.println("  (press Enter to keep the current value)");

        String title = askOptional("New title", raw -> Validator.text("Title", raw, 100));
        String author = askOptional("New author", raw -> Validator.text("Author", raw, 60));
        Integer year = askOptional("New year", raw -> Validator.bookYear(Validator.parseInt("Year", raw)));

        Book b = libService.updateBook(id, title, author, year);
        System.out.println("  Updated: " + b);
    }

    // =====================================================
    //  Users
    // =====================================================

    private void listStaff() {
        libService.listStaff();
    }

    private void  listStudents() {
        libService.listStudents();
    }

    private void registerStudent() throws LibraryException {
        int id = askId("Student ID");
        Student s = regService.findStudent(id);

        if (libService.registerStudent(s)) {
            System.out.println("  Registered student with ID " + s.getId() + ".");
        } else {
            System.out.println("  ! Student with ID " + s.getId() + " is already registered in the library.");
        }
    }

    private void registerStaff() throws LibraryException {
        String name = ask("Name", Validator::name);
        String gender = ask("Gender (Male/Female/Other)", Validator::gender);
        int age = ask("Age", raw -> Validator.staffAge(Validator.parseInt("Age", raw)));
        String phone = ask("Phone", Validator::phone);
        LocalDate hired = ask("Hired date (YYYY-MM-DD)",
                raw -> Validator.hiredDate(Validator.parseDate("Hired date", raw)));
        String position = ask("Position", raw -> Validator.text("Position", raw, 60));
        double salary = ask("Salary", raw -> Validator.salary(Validator.parseDouble("Salary", raw)));

        libService.hireStaff(name, gender, age, phone, hired, position, salary);
        System.out.println("  Registered staff with ID " + libService.getUsers().getLast().getId() + ".");
    }

    private void removeLibraryUser() throws LibraryException {
        int id = askId("User ID");
        
        libService.removeUser(id);
        System.out.println("  Removed user with ID " + id + " from the library.");
    }

    // =====================================================
    //  Loans
    // =====================================================

    private void lendBook() throws LibraryException {
        if (!libService.hasStaff()) {
            System.out.println("  ! No staff registered yet. Register a staff member first (option 7).");
            return;
        }
        int bookId = askId("Book ID");
        int borrowerId = askId("Borrower (user) ID");
        int staffId = askId("Lending staff ID");
        double rate = ask("Fee's Rate", raw -> Validator.parseDouble("Fee's Rate", raw));

        Loan t = libService.lendBook(bookId, borrowerId, staffId, rate);
        System.out.println("  Loan #" + t.getId() + " created: \"" + t.getBookLoan().getTitle()
                + "\" -> " + t.getBorrower().getName() + ", due " + t.getDateDue() + ".");
    }

    private void returnBook() throws LibraryException {
        int bookId = askId("Book ID to return");
        Loan t = libService.recieveBook(bookId);
        System.out.println("  Returned: \"" + t.getBookLoan().getTitle() + "\" from " + t.getBorrower().getName() + ".");
        long late = t.getDaysLate();
        double fee = t.getLateFee();
        if (late > 0) System.out.println("  Note: returned " + late + " day(s) late with fee: $%,.2f".formatted(fee));
    }

    private void listLoans() {
        libService.listLoans();
    }

    private void listPendingLoans() {
        libService.listPendingLoans();
    }

    private void listOverdue() {
        libService.listOverDueLoans();
    }
    
    // =====================================================
    //  Input helpers
    // =====================================================

    private String prompt(String label) {
        System.out.print(label + ": ");
        return in.nextLine().trim();
    }

    /** Keeps asking until the parser accepts the input. "cancel" aborts. */
    private <T> T ask(String label, Parser<T> parser) {
        while (true) {
            String raw = prompt(label);
            if (raw.equalsIgnoreCase("cancel")) throw new CancelledException();
            try {
                return parser.parse(raw);
            } catch (LibraryException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    /** Like ask(), but an empty answer returns null (meaning "keep current value"). */
    private <T> T askOptional(String label, Parser<T> parser) {
        while (true) {
            String raw = prompt(label);
            if (raw.equalsIgnoreCase("cancel")) throw new CancelledException();
            if (raw.isEmpty()) return null;
            try {
                return parser.parse(raw);
            } catch (LibraryException e) {
                System.out.println("  ! " + e.getMessage());
            }
        }
    }

    private int askId(String label) {
        return ask(label, raw -> Validator.id(label, raw));
    }
}

