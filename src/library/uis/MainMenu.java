package library.uis;

import java.io.Console;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

import library.exceptions.LibraryException;
import library.models.catalogs.Book;
import library.models.catalogs.BookCopy;
import library.models.catalogs.Category;
import library.models.loans.Fine;
import library.models.loans.Loan;
import library.models.loans.PaymentMethod;
import library.models.users.Gender;
import library.models.users.Member;
import library.models.users.Role;
import library.models.users.Staff;
import library.models.users.User;
import library.services.BookCopyService;
import library.services.BookService;
import library.services.CategoryService;
import library.services.FineService;
import library.services.LoanService;
import library.services.MemberService;
import library.services.StaffService;
import library.services.UserService;

/** CLI for the current PostgreSQL-backed service layer. */
public final class MainMenu {

    private final Scanner input;
    private final UserService userService;
    private final BookService bookService;
    private final CategoryService categoryService;
    private final BookCopyService bookCopyService;
    private final MemberService memberService;
    private final StaffService staffService;
    private final LoanService loanService;
    private final FineService fineService;
    private User currentUser;

    public MainMenu() {
        this(new Scanner(System.in), new UserService(), new BookService(), new CategoryService(),
                new BookCopyService(), new MemberService(), new StaffService(),
                new LoanService(), new FineService());
    }

    MainMenu(Scanner input, UserService userService, BookService bookService,
            CategoryService categoryService, BookCopyService bookCopyService,
            MemberService memberService, StaffService staffService,
            LoanService loanService, FineService fineService) {
        this.input = input;
        this.userService = userService;
        this.bookService = bookService;
        this.categoryService = categoryService;
        this.bookCopyService = bookCopyService;
        this.memberService = memberService;
        this.staffService = staffService;
        this.loanService = loanService;
        this.fineService = fineService;
    }

    public void run() {
        System.out.println("Library Management System");
        try {
            while (true) {
                printMenu();
                int choice = readInt("Choose an option");
                if (choice == 0) {
                    if (currentUser == null)
                        break;
                    currentUser = null;
                    System.out.println("Signed out.");
                    continue;
                }
                try {
                    dispatch(choice);
                } catch (LibraryException | IllegalArgumentException exception) {
                    System.out.println("! " + exception.getMessage());
                }
            }
        } catch (NoSuchElementException exception) {
            System.out.println("\nInput closed.");
        }
        System.out.println("Goodbye.");
    }

    /**
     * Prompts for the first administrator; persistence refuses if any account
     * already exists.
     */
    public void bootstrapFirstAdmin() throws LibraryException {
        System.out
                .println("One-time setup: create the first administrator (only works when the users table is empty).");
        User account = readAccount();
        char[] password = readPassword("Administrator password (at least 12 characters)");
        Staff profile = readStaffProfile();
        Staff admin = staffService.bootstrapFirstAdmin(account, password, profile);
        System.out.println("First administrator provisioned as user " + admin.getUserId() + ".");
    }

    private void printMenu() {
        System.out.println();
        if (currentUser == null) {
            System.out.println("[Guest] 1 Browse books | 2 Browse categories | 3 Sign in | 0 Exit");
            return;
        }
        System.out.println("Signed in: " + currentUser.getFirstName() + " " + currentUser.getLastName()
                + " (" + currentUser.getRole() + ")");
        System.out.println("1 Browse books | 2 Browse categories | 3 Change password | 0 Sign out");
        if (isStaff()) {
            System.out.println("4 Members | 5 Staff | 6 Register member | 7 Add category | 8 Add book");
            System.out.println("9 Add copy | 10 Checkout | 11 Return | 12 Loans");
            System.out.println("13 Scan all overdue fines | 14 Calculate fine by loan | 15 Fines");
            System.out.println("16 Adjust unpaid fine | 17 Mark fine paid");
        }
        if (isAdmin()) {
            System.out.println("18 Register staff | 19 Provision administrator | 20 Deactivate account");
        }
    }

    private void dispatch(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> listBooks();
            case 2 -> listCategories();
            case 3 -> {
                if (currentUser == null)
                    signIn();
                else
                    changePassword();
            }
            case 4 -> {
                requireStaff();
                listMembers();
            }
            case 5 -> {
                requireStaff();
                listStaff();
            }
            case 6 -> {
                requireStaff();
                registerMember();
            }
            case 7 -> {
                requireStaff();
                addCategory();
            }
            case 8 -> {
                requireStaff();
                addBook();
            }
            case 9 -> {
                requireStaff();
                addCopy();
            }
            case 10 -> {
                requireStaff();
                checkout();
            }
            case 11 -> {
                requireStaff();
                returnLoan();
            }
            case 12 -> {
                requireStaff();
                listLoans();
            }
            case 13 -> {
                requireStaff();
                scanAllFines();
            }
            case 14 -> {
                requireStaff();
                calculateFine();
            }
            case 15 -> {
                requireStaff();
                listFines();
            }
            case 16 -> {
                requireStaff();
                adjustFine();
            }
            case 17 -> {
                requireStaff();
                payFine();
            }
            case 18 -> {
                requireAdmin();
                registerStaff();
            }
            case 19 -> {
                requireAdmin();
                provisionAdmin();
            }
            case 20 -> {
                requireAdmin();
                deactivateAccount();
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void signIn() throws LibraryException {
        String email = prompt("Email");
        char[] password = readPassword("Password");
        currentUser = userService.authenticate(email, password);
        System.out.println("Welcome, " + currentUser.getFirstName() + ".");
    }

    private void changePassword() throws LibraryException {
        char[] current = readPassword("Current password");
        char[] replacement = readPassword("New password (at least 12 characters)");
        userService.changeOwnPassword(currentUser.getId(), current, replacement);
        System.out.println("Password changed.");
    }

    private void listBooks() throws LibraryException {
        List<Book> books = bookService.listAll();
        if (books.isEmpty())
            System.out.println("No books found.");
        for (Book book : books) {
            System.out.printf("%d | %s | %s | %d | category %d%n", book.getId(), book.getTitle(),
                    book.getAuthor(), book.getPublicationYear(), book.getCategoryId());
        }
    }

    private void listCategories() throws LibraryException {
        List<Category> categories = categoryService.listAll();
        if (categories.isEmpty())
            System.out.println("No categories found.");
        for (Category category : categories) {
            System.out.printf("%d | %s | %s%n", category.getId(), category.getName(),
                    valueOrDash(category.getDescription()));
        }
    }

    private void listMembers() throws LibraryException {
        List<Member> members = memberService.listAll();
        if (members.isEmpty())
            System.out.println("No members found.");
        for (Member member : members) {
            User user = member.getUser();
            System.out.printf("%d | user %d | %s %s | %s | %s | limit %d%n", member.getId(),
                    member.getUserId(), user.getFirstName(), user.getLastName(),
                    member.getMembershipNumber(), member.getStatus(), member.getMaxActiveLoans());
        }
    }

    private void listStaff() throws LibraryException {
        List<Staff> staffMembers = staffService.listAll();
        if (staffMembers.isEmpty())
            System.out.println("No staff profiles found.");
        for (Staff staff : staffMembers) {
            User user = staff.getUser();
            System.out.printf("%d | user %d | %s %s | %s | limit %d%n", staff.getId(), staff.getUserId(),
                    user.getFirstName(), user.getLastName(), user.getRole(), staff.getMaxActiveLoans());
        }
    }

    private void registerMember() throws LibraryException {
        User account = readAccount();
        char[] password = readPassword("Temporary password (at least 12 characters)");
        Member member = memberService.registerMember(currentUser.getId(), account, password);
        System.out.println("Registered member profile " + member.getId() + " for user " + member.getUserId() + ".");
    }

    private void registerStaff() throws LibraryException {
        User account = readAccount();
        char[] password = readPassword("Temporary password (at least 12 characters)");
        Staff profile = readStaffProfile();
        Staff created = staffService.registerStaff(currentUser.getId(), account, password, profile);
        System.out.println("Registered staff profile " + created.getId() + " for user " + created.getUserId() + ".");
    }

    private void provisionAdmin() throws LibraryException {
        User account = readAccount();
        char[] password = readPassword("Temporary password (at least 12 characters)");
        Staff profile = readStaffProfile();
        Staff created = staffService.provisionAdmin(currentUser.getId(), account, password, profile);
        System.out.println("Provisioned administrator user " + created.getUserId() + ".");
    }

    private User readAccount() {
        User account = new User();
        account.setFirstName(prompt("First name"));
        account.setLastName(prompt("Last name"));
        account.setEmail(prompt("Email"));
        account.setPhone(optionalPrompt("Phone (optional)"));
        account.setGender(readOptionalGender());
        return account;
    }

    private Staff readStaffProfile() {
        Staff profile = new Staff();
        profile.setPosition(optionalPrompt("Position (optional)"));
        String salary = optionalPrompt("Salary (optional)");
        if (!salary.isEmpty())
            profile.setSalary(new BigDecimal(salary));
        return profile;
    }

    private Gender readOptionalGender() {
        String value = optionalPrompt("Gender (MALE/FEMALE/OTHER, optional)");
        return value.isEmpty() ? null : Gender.valueOf(value.toUpperCase(Locale.ROOT));
    }

    private void addCategory() throws LibraryException {
        Category category = new Category();
        category.setName(prompt("Category name"));
        category.setDescription(optionalPrompt("Description (optional)"));
        Category created = categoryService.createCategory(currentUser.getId(), category);
        System.out.println("Created category " + created.getId() + ".");
    }

    private void addBook() throws LibraryException {
        Book book = new Book();
        book.setTitle(prompt("Title"));
        book.setAuthor(prompt("Author"));
        book.setIsbn(optionalPrompt("ISBN (optional)"));
        book.setDescription(optionalPrompt("Description (optional)"));
        book.setCategoryId(readInt("Category ID"));
        book.setPublicationYear(readInt("Publication year (1-9999)"));
        Book created = bookService.createBook(currentUser.getId(), book);
        System.out.println("Created book " + created.getId() + ".");
    }

    private void addCopy() throws LibraryException {
        BookCopy copy = new BookCopy();
        copy.setBookId(readInt("Book ID"));
        copy.setBarcode(prompt("Barcode"));
        BookCopy created = bookCopyService.createCopy(currentUser.getId(), copy);
        System.out.println("Created copy " + created.getId() + ".");
    }

    private void checkout() throws LibraryException {
        int borrowerId = readInt("Borrower user ID");
        int copyId = readInt("Book copy ID");
        String rateInput = optionalPrompt("Fine rate per day in USD (blank uses configured default)");
        Loan loan = rateInput.isEmpty()
                ? loanService.checkOutBook(currentUser.getId(), borrowerId, copyId)
                : loanService.checkOutBook(currentUser.getId(), borrowerId, copyId, new BigDecimal(rateInput));
        System.out.println("Checkout recorded as loan " + loan.getId() + "; due " + loan.getDueAt() + ".");
    }

    private void returnLoan() throws LibraryException {
        Loan loan = loanService.returnBook(currentUser.getId(), readInt("Loan ID"));
        System.out.println("Loan " + loan.getId() + " returned at " + loan.getReturnedAt() + ".");
        if (loan.getReturnedAt().toLocalDate().isAfter(loan.getDueAt().toLocalDate())) {
            System.out.println("An overdue fine was calculated in the return transaction.");
        }
    }

    private void listLoans() throws LibraryException {
        List<Loan> loans = loanService.listAll();
        if (loans.isEmpty())
            System.out.println("No loans found.");
        for (Loan loan : loans) {
            System.out.printf("%d | copy %d | borrower %d | due %s | returned %s%n", loan.getId(),
                    loan.getBookCopyId(), loan.getBorrowerId(), loan.getDueAt(),
                    loan.getReturnedAt() == null ? "active" : loan.getReturnedAt());
        }
    }

    private void scanAllFines() throws LibraryException {
        List<Fine> fines = fineService.calculateAllOverdue(currentUser.getId());
        System.out.println("Processed " + fines.size() + " overdue loan fine(s).");
        printFines(fines);
    }

    private void calculateFine() throws LibraryException {
        int loanId = readInt("Loan ID");
        Fine fine = fineService.calculateForLoan(currentUser.getId(), loanId);
        if (fine == null)
            System.out.println("No overdue fine is due for that loan.");
        else
            printFine(fine);
    }

    private void listFines() throws LibraryException {
        printFines(fineService.listAll());
    }

    private void adjustFine() throws LibraryException {
        int fineId = readInt("Fine ID");
        BigDecimal amount = new BigDecimal(prompt("New amount in USD"));
        String reason = prompt("Adjustment reason");
        Fine fine = fineService.adjustAmount(currentUser.getId(), fineId, amount, reason);
        System.out.println("Fine " + fine.getId() + " adjusted to $" + fine.getAmount() + ".");
    }

    private void payFine() throws LibraryException {
        int fineId = readInt("Fine ID");
        PaymentMethod method = PaymentMethod.valueOf(
                prompt("Payment method (CASH/KHQR_ABA)").toUpperCase(Locale.ROOT));
        Fine fine = fineService.markPaid(currentUser.getId(), fineId, method);
        System.out.println("Fine " + fine.getId() + " marked paid by " + method + ".");
    }

    private void deactivateAccount() throws LibraryException {
        int userId = readInt("User ID to deactivate");
        userService.deactivateAccountByAdmin(currentUser.getId(), userId);
        System.out.println("Account deactivated.");
    }

    private void printFines(List<Fine> fines) {
        if (fines.isEmpty())
            System.out.println("No fines found.");
        for (Fine fine : fines)
            printFine(fine);
    }

    private void printFine(Fine fine) {
        System.out.printf("%d | loan %d | %d overdue day(s) | $%s | %s | %s%n", fine.getId(),
                fine.getLoanId(), fine.getDaysOverdue(), fine.getAmount(), fine.getStatus(),
                fine.getPaymentMethod() == null ? "not paid" : fine.getPaymentMethod());
    }

    private void requireStaff() throws LibraryException {
        if (currentUser == null || (currentUser.getRole() != Role.STAFF && currentUser.getRole() != Role.ADMIN)) {
            throw new LibraryException("Sign in with an active staff or administrator account first.");
        }
    }

    private void requireAdmin() throws LibraryException {
        if (currentUser == null || currentUser.getRole() != Role.ADMIN) {
            throw new LibraryException("Sign in with an active administrator account first.");
        }
    }

    private boolean isStaff() {
        return currentUser != null && (currentUser.getRole() == Role.STAFF || currentUser.getRole() == Role.ADMIN);
    }

    private boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == Role.ADMIN;
    }

    private String prompt(String label) {
        System.out.print(label + ": ");
        return input.nextLine().trim();
    }

    private String optionalPrompt(String label) {
        return prompt(label);
    }

    private int readInt(String label) {
        while (true) {
            String value = prompt(label);
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                System.out.println("Enter a whole number.");
            }
        }
    }

    private char[] readPassword(String label) {
        Console console = System.console();
        if (console != null) {
            char[] password = console.readPassword("%s: ", label);
            if (password == null)
                throw new NoSuchElementException("Input closed.");
            return password;
        }
        return prompt(label).toCharArray();
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}