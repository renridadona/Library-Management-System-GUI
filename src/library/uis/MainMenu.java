package library.uis;

import java.io.Console;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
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

    private enum MenuSection {
        HOME, CATALOG, PEOPLE, CIRCULATION, FINES, ADMINISTRATION
    }

    @FunctionalInterface
    private interface Parser<T> {
        T parse(String value) throws LibraryException;
    }

    private static final class CancelledException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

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
    private MenuSection menuSection = MenuSection.HOME;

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
                try {
                    printMenu();
                    int choice = readMenuChoice();
                    if (choice == 0) {
                        if (menuSection != MenuSection.HOME) {
                            menuSection = MenuSection.HOME;
                            continue;
                        }
                        if (currentUser == null)
                            break;
                        currentUser = null;
                        System.out.println("Signed out.");
                        continue;
                    }
                    dispatch(choice);
                } catch (CancelledException exception) {
                    menuSection = MenuSection.HOME;
                    System.out.println("Cancelled. Back to the main menu.");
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
        System.out.println("\nOne-time setup: create the first administrator.");
        System.out.println("Type 'cancel' at any prompt to stop setup.");
        try {
            User account = readAccount();
            Staff profile = readStaffProfile();
            char[] password = readPassword("Administrator password (at least 12 characters)", 12);
            Staff admin = staffService.bootstrapFirstAdmin(account, password, profile);
            System.out.println("First administrator provisioned as user " + admin.getUserId() + ".");
        } catch (CancelledException exception) {
            System.out.println("Administrator setup cancelled.");
        }
    }

    private void printMenu() {
        System.out.println("\n============================================================");
        System.out.println("                 LIBRARY MANAGEMENT SYSTEM");
        System.out.println("============================================================");
        if (menuSection == MenuSection.HOME) {
            printHomeMenu();
        } else {
            if (currentUser != null) {
                System.out.printf("Signed in: %s %s (%s)%n", currentUser.getFirstName(),
                        currentUser.getLastName(), currentUser.getRole());
            }
            switch (menuSection) {
                case CATALOG -> {
                    List<String[]> options = new ArrayList<>(List.of(
                            new String[] { "1", "Browse books" },
                            new String[] { "2", "Browse categories" }));
                    if (isStaff()) {
                        options.addAll(List.of(new String[] { "3", "Add category" },
                                new String[] { "4", "Add book" }, new String[] { "5", "Add copy" }));
                    }
                    printMenuSection("CATALOG", options.toArray(String[][]::new));
                }
                case PEOPLE -> printMenuSection("PEOPLE", new String[][] {
                        { "1", "List members" }, { "2", "List staff" }, { "3", "Register member" }
                });
                case CIRCULATION -> printMenuSection("CIRCULATION", new String[][] {
                        { "1", "Checkout book" }, { "2", "Return loan" }, { "3", "List loans" }
                });
                case FINES -> printMenuSection("FINES", new String[][] {
                        { "1", "Scan overdue fines" }, { "2", "Calculate fine by loan" },
                        { "3", "List fines" }, { "4", "Adjust unpaid fine" }, { "5", "Mark fine paid" }
                });
                case ADMINISTRATION -> printMenuSection("ADMINISTRATION", new String[][] {
                        { "1", "Register staff" }, { "2", "Provision administrator" },
                        { "3", "Deactivate account" }
                });
                case HOME -> throw new IllegalStateException("Home menu should be handled separately.");
            }
        }
        System.out.println("Choose 0 to return to the home menu. Type 'cancel' during an action to return home.");
    }

    private void printHomeMenu() {
        if (currentUser == null) {
            printMenuSection("HOME", new String[][] {
                    { "1", "Catalog" }, { "2", "Sign in" }, { "0", "Exit" }
            });
            return;
        }

        System.out.printf("Signed in: %s %s (%s)%n", currentUser.getFirstName(),
                currentUser.getLastName(), currentUser.getRole());
        List<String[]> options = new ArrayList<>(List.of(
                new String[] { "1", "Catalog" }, new String[] { "2", "Change password" }));
        if (isStaff()) {
            options.addAll(List.of(new String[] { "3", "People" },
                    new String[] { "4", "Circulation" }, new String[] { "5", "Fines" }));
        }
        if (isAdmin())
            options.add(new String[] { "6", "Administration" });
        options.add(new String[] { "0", "Sign out" });
        printMenuSection("HOME", options.toArray(String[][]::new));
    }

    private void printMenuSection(String title, String[][] options) {
        System.out.println("\n-- " + title + " --");
        List<String[]> rows = new ArrayList<>();
        rows.addAll(Arrays.asList(options));
        TablePrinter.print(new String[] { "Option", "Action" }, rows);
    }

    private void dispatch(int choice) throws LibraryException {
        if (menuSection == MenuSection.HOME) {
            dispatchHome(choice);
            return;
        }

        switch (menuSection) {
            case CATALOG -> dispatchCatalog(choice);
            case PEOPLE -> dispatchPeople(choice);
            case CIRCULATION -> dispatchCirculation(choice);
            case FINES -> dispatchFines(choice);
            case ADMINISTRATION -> dispatchAdministration(choice);
            case HOME -> throw new IllegalStateException("Home menu should be handled separately.");
        }
    }

    private void dispatchHome(int choice) throws LibraryException {
        if (currentUser == null) {
            if (choice == 1)
                menuSection = MenuSection.CATALOG;
            else if (choice == 2)
                signIn();
            return;
        }
        switch (choice) {
            case 1 -> menuSection = MenuSection.CATALOG;
            case 2 -> changePassword();
            case 3 -> menuSection = MenuSection.PEOPLE;
            case 4 -> menuSection = MenuSection.CIRCULATION;
            case 5 -> menuSection = MenuSection.FINES;
            case 6 -> {
                requireAdmin();
                menuSection = MenuSection.ADMINISTRATION;
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCatalog(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> listBooks();
            case 2 -> listCategories();
            case 3 -> {
                requireStaff();
                addCategory();
            }
            case 4 -> {
                requireStaff();
                addBook();
            }
            case 5 -> {
                requireStaff();
                addCopy();
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchPeople(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> listMembers();
            case 2 -> listStaff();
            case 3 -> registerMember();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCirculation(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> checkout();
            case 2 -> returnLoan();
            case 3 -> listLoans();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchFines(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> scanAllFines();
            case 2 -> calculateFine();
            case 3 -> listFines();
            case 4 -> adjustFine();
            case 5 -> payFine();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchAdministration(int choice) throws LibraryException {
        requireAdmin();
        switch (choice) {
            case 1 -> registerStaff();
            case 2 -> provisionAdmin();
            case 3 -> deactivateAccount();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void signIn() throws LibraryException {
        String email = readEmail("Email");
        char[] password = readPassword("Password", 1);
        currentUser = userService.authenticate(email, password);
        System.out.println("Welcome, " + currentUser.getFirstName() + ".");
    }

    private void changePassword() throws LibraryException {
        char[] current = readPassword("Current password", 1);
        try {
            char[] replacement = readPassword("New password (at least 12 characters)", 12);
            try {
                userService.changeOwnPassword(currentUser.getId(), current, replacement);
                System.out.println("Password changed.");
            } finally {
                Arrays.fill(replacement, '\0');
            }
        } finally {
            Arrays.fill(current, '\0');
        }
    }

    private void listBooks() throws LibraryException {
        List<Book> books = bookService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (Book book : books) {
            rows.add(new String[] { Integer.toString(book.getId()), display(book.getTitle(), 48),
                    display(book.getAuthor(), 36), Integer.toString(book.getPublicationYear()),
                    Integer.toString(book.getCategoryId()), valueOrDash(book.getIsbn()) });
        }
        printTable("BOOKS", new String[] { "ID", "Title", "Author", "Year", "Category", "ISBN" },
                rows, "No books found.");
    }

    private void listCategories() throws LibraryException {
        List<Category> categories = categoryService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (Category category : categories) {
            rows.add(new String[] { Integer.toString(category.getId()), display(category.getName(), 32),
                    display(valueOrDash(category.getDescription()), 48) });
        }
        printTable("CATEGORIES", new String[] { "ID", "Name", "Description" }, rows, "No categories found.");
    }

    private void listMembers() throws LibraryException {
        List<Member> members = memberService.listAll();
        List<String[]> accountRows = new ArrayList<>();
        List<String[]> memberRows = new ArrayList<>();
        for (Member member : members) {
            User user = member.getUser();
            accountRows.add(new String[] { Integer.toString(member.getUserId()), fullName(user),
                    display(user == null ? null : user.getEmail(), 34),
                    display(user == null ? null : user.getPhone(), 18),
                    user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                    user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                    user == null ? "-" : user.isActive() ? "Active" : "Inactive" });
            memberRows.add(new String[] { Integer.toString(member.getId()), Integer.toString(member.getUserId()),
                    display(member.getMembershipNumber(), 20),
                    member.getJoinedAt() == null ? "-" : member.getJoinedAt().toString(),
                    member.getStatus() == null ? "-" : member.getStatus().toString(),
                    Integer.toString(member.getMaxActiveLoans()) });
        }
        printTable("MEMBER USER ACCOUNTS",
                new String[] { "User ID", "Name", "Email", "Phone", "Gender", "Role", "Account" },
                accountRows, "No member accounts found.");
        printTable("MEMBERSHIP DETAILS",
                new String[] { "Member ID", "User ID", "Membership #", "Joined", "Status", "Loan limit" },
                memberRows, "No membership profiles found.");
    }

    private void listStaff() throws LibraryException {
        List<Staff> staffMembers = staffService.listAll();
        List<String[]> accountRows = new ArrayList<>();
        List<String[]> staffRows = new ArrayList<>();
        for (Staff staff : staffMembers) {
            User user = staff.getUser();
            accountRows.add(new String[] { Integer.toString(staff.getUserId()), fullName(user),
                    display(user == null ? null : user.getEmail(), 34),
                    display(user == null ? null : user.getPhone(), 18),
                    user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                    user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                    user == null ? "-" : user.isActive() ? "Active" : "Inactive" });
            staffRows.add(new String[] { Integer.toString(staff.getId()), Integer.toString(staff.getUserId()),
                    staff.getHiredAt() == null ? "-" : staff.getHiredAt().toString(),
                    display(valueOrDash(staff.getPosition()), 24),
                    staff.getSalary() == null ? "-" : staff.getSalary().toPlainString(),
                    Integer.toString(staff.getMaxActiveLoans()) });
        }
        printTable("STAFF USER ACCOUNTS",
                new String[] { "User ID", "Name", "Email", "Phone", "Gender", "Role", "Account" },
                accountRows, "No staff accounts found.");
        printTable("STAFF PROFILE DETAILS",
                new String[] { "Staff ID", "User ID", "Hired at", "Position", "Salary", "Loan limit" },
                staffRows, "No staff profiles found.");
    }

    private String fullName(User user) {
        return user == null ? "-" : display(user.getFirstName() + " " + user.getLastName(), 30);
    }

    private void registerMember() throws LibraryException {
        User account = readAccount();
        char[] password = readPassword("Temporary password (at least 12 characters)", 12);
        Member member = memberService.registerMember(currentUser.getId(), account, password);
        System.out.println("Registered member profile " + member.getId() + " for user " + member.getUserId() + ".");
    }

    private void registerStaff() throws LibraryException {
        User account = readAccount();
        Staff profile = readStaffProfile();
        char[] password = readPassword("Temporary password (at least 12 characters)", 12);
        Staff created = staffService.registerStaff(currentUser.getId(), account, password, profile);
        System.out.println("Registered staff profile " + created.getId() + " for user " + created.getUserId() + ".");
    }

    private void provisionAdmin() throws LibraryException {
        User account = readAccount();
        Staff profile = readStaffProfile();
        char[] password = readPassword("Temporary password (at least 12 characters)", 12);
        Staff created = staffService.provisionAdmin(currentUser.getId(), account, password, profile);
        System.out.println("Provisioned administrator user " + created.getUserId() + ".");
    }

    private User readAccount() {
        User account = new User();
        account.setFirstName(readName("First name"));
        account.setLastName(readName("Last name"));
        account.setEmail(readEmail("Email"));
        account.setPhone(readOptionalPhone("Phone (optional)"));
        account.setGender(readOptionalGender());
        return account;
    }

    private Staff readStaffProfile() {
        Staff profile = new Staff();
        profile.setPosition(readOptionalText("Position (optional)", 150));
        String salary = ask("Salary (optional)", value -> {
            if (value.isEmpty())
                return "";
            BigDecimal amount = parseMoney("Salary", value);
            if (amount.signum() < 0)
                throw new LibraryException("Salary cannot be negative.");
            return amount.toPlainString();
        });
        if (!salary.isEmpty())
            profile.setSalary(new BigDecimal(salary));
        return profile;
    }

    private Gender readOptionalGender() {
        return ask("Gender (MALE/FEMALE/OTHER, optional)", value -> {
            if (value.isEmpty())
                return null;
            try {
                return Gender.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose MALE, FEMALE, OTHER, or leave blank.");
            }
        });
    }

    private void addCategory() throws LibraryException {
        Category category = new Category();
        category.setName(readRequiredText("Category name", 150));
        category.setDescription(readOptionalText("Description (optional)", 10_000));
        Category created = categoryService.createCategory(currentUser.getId(), category);
        System.out.println("Created category " + created.getId() + ".");
    }

    private void addBook() throws LibraryException {
        Book book = new Book();
        book.setTitle(readRequiredText("Title", 300));
        book.setAuthor(readRequiredText("Author", 300));
        book.setIsbn(readOptionalText("ISBN (optional)", 20));
        book.setDescription(readOptionalText("Description (optional)", 50_000));
        book.setCategoryId(readInt("Category ID", 1, Integer.MAX_VALUE));
        book.setPublicationYear(readInt("Publication year (1-9999)", 1, 9999));
        Book created = bookService.createBook(currentUser.getId(), book);
        System.out.println("Created book " + created.getId() + ".");
    }

    private void addCopy() throws LibraryException {
        BookCopy copy = new BookCopy();
        copy.setBookId(readInt("Book ID", 1, Integer.MAX_VALUE));
        copy.setBarcode(readRequiredText("Barcode", 100));
        BookCopy created = bookCopyService.createCopy(currentUser.getId(), copy);
        System.out.println("Created copy " + created.getId() + ".");
    }

    private void checkout() throws LibraryException {
        int borrowerId = readInt("Borrower user ID", 1, Integer.MAX_VALUE);
        int copyId = readInt("Book copy ID", 1, Integer.MAX_VALUE);
        String rateInput = ask("Fine rate per day in USD (blank uses configured default)", value -> {
            if (value.isEmpty())
                return "";
            BigDecimal rate = parseMoney("Fine rate", value);
            if (rate.signum() < 0)
                throw new LibraryException("Fine rate cannot be negative.");
            return rate.toPlainString();
        });
        Loan loan = rateInput.isEmpty()
                ? loanService.checkOutBook(currentUser.getId(), borrowerId, copyId)
                : loanService.checkOutBook(currentUser.getId(), borrowerId, copyId, new BigDecimal(rateInput));
        System.out.println("Checkout recorded as loan " + loan.getId() + "; due " + loan.getDueAt() + ".");
    }

    private void returnLoan() throws LibraryException {
        Loan loan = loanService.returnBook(currentUser.getId(), readInt("Loan ID", 1, Integer.MAX_VALUE));
        System.out.println("Loan " + loan.getId() + " returned at " + loan.getReturnedAt() + ".");
        if (loan.getReturnedAt().toLocalDate().isAfter(loan.getDueAt().toLocalDate())) {
            System.out.println("An overdue fine was calculated in the return transaction.");
        }
    }

    private void listLoans() throws LibraryException {
        List<Loan> loans = loanService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (Loan loan : loans) {
            rows.add(new String[] { Integer.toString(loan.getId()), Integer.toString(loan.getBookCopyId()),
                    Integer.toString(loan.getBorrowerId()), loan.getDueAt().toString(),
                    loan.getReturnedAt() == null ? "Active" : loan.getReturnedAt().toString() });
        }
        printTable("LOANS", new String[] { "ID", "Copy", "Borrower", "Due", "Returned" }, rows, "No loans found.");
    }

    private void scanAllFines() throws LibraryException {
        List<Fine> fines = fineService.calculateAllOverdue(currentUser.getId());
        System.out.println("Processed " + fines.size() + " overdue loan fine(s).");
        printFines(fines);
    }

    private void calculateFine() throws LibraryException {
        int loanId = readInt("Loan ID", 1, Integer.MAX_VALUE);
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
        int fineId = readInt("Fine ID", 1, Integer.MAX_VALUE);
        BigDecimal amount = readMoney("New amount in USD", false);
        String reason = readRequiredText("Adjustment reason", 2000);
        Fine fine = fineService.adjustAmount(currentUser.getId(), fineId, amount, reason);
        System.out.println("Fine " + fine.getId() + " adjusted to $" + fine.getAmount() + ".");
    }

    private void payFine() throws LibraryException {
        int fineId = readInt("Fine ID", 1, Integer.MAX_VALUE);
        PaymentMethod method = ask("Payment method (CASH/KHQR_ABA)", value -> {
            try {
                return PaymentMethod.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose CASH or KHQR_ABA.");
            }
        });
        Fine fine = fineService.markPaid(currentUser.getId(), fineId, method);
        System.out.println("Fine " + fine.getId() + " marked paid by " + method + ".");
    }

    private void deactivateAccount() throws LibraryException {
        int userId = readInt("User ID to deactivate", 1, Integer.MAX_VALUE);
        userService.deactivateAccountByAdmin(currentUser.getId(), userId);
        System.out.println("Account deactivated.");
    }

    private void printFines(List<Fine> fines) {
        List<String[]> rows = new ArrayList<>();
        for (Fine fine : fines) {
            rows.add(new String[] { Integer.toString(fine.getId()), Integer.toString(fine.getLoanId()),
                    Long.toString(fine.getDaysOverdue()), "$" + fine.getAmount().toPlainString(),
                    fine.getStatus().toString(), fine.getPaymentMethod() == null
                            ? "Unpaid"
                            : fine.getPaymentMethod().toString() });
        }
        printTable("FINES", new String[] { "ID", "Loan", "Overdue days", "Amount", "Status", "Payment" },
                rows, "No fines found.");
    }

    private void printFine(Fine fine) {
        printFines(List.of(fine));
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
        String value = input.nextLine().trim();
        if (value.equalsIgnoreCase("cancel"))
            throw new CancelledException();
        return value;
    }

    private <T> T ask(String label, Parser<T> parser) {
        while (true) {
            String value = prompt(label);
            try {
                return parser.parse(value);
            } catch (LibraryException | IllegalArgumentException exception) {
                System.out.println("  ! " + exception.getMessage());
            }
        }
    }

    private String readName(String label) {
        return ask(label, value -> {
            String name = requiredText(label, value, 100);
            if (!name.matches("[\\p{L} .'-]+")) {
                throw new LibraryException(
                        "Use letters, spaces, dots, hyphens, or apostrophes for " + label.toLowerCase() + ".");
            }
            return name;
        });
    }

    private String readEmail(String label) {
        return ask(label, value -> {
            String email = requiredText(label, value, 254).toLowerCase(Locale.ROOT);
            int at = email.indexOf('@');
            if (at <= 0 || at != email.lastIndexOf('@') || at == email.length() - 1
                    || email.chars().anyMatch(Character::isWhitespace)) {
                throw new LibraryException("Enter a valid email address (maximum 254 characters).");
            }
            return email;
        });
    }

    private String readOptionalPhone(String label) {
        return ask(label, value -> {
            String phone = optionalText(label, value, 30);
            if (phone == null)
                return null;
            if (!phone.matches("[+0-9() .-]+")) {
                throw new LibraryException("Phone may contain digits, spaces, +, parentheses, dots, and hyphens only.");
            }
            long digits = phone.chars().filter(Character::isDigit).count();
            if (digits < 8 || digits > 15) {
                throw new LibraryException("Phone must contain 8-15 digits.");
            }
            return phone;
        });
    }

    private String readRequiredText(String label, int maxLength) {
        return ask(label, value -> requiredText(label, value, maxLength));
    }

    private String readOptionalText(String label, int maxLength) {
        return ask(label, value -> optionalText(label, value, maxLength));
    }

    private String requiredText(String label, String value, int maxLength) throws LibraryException {
        String cleaned = value == null ? "" : value.trim();
        if (cleaned.isEmpty())
            throw new LibraryException(label + " is required.");
        if (cleaned.length() > maxLength) {
            throw new LibraryException(label + " must be at most " + maxLength + " characters.");
        }
        if (containsUnsafeText(cleaned)) {
            throw new LibraryException(label + " cannot contain line breaks or NUL characters.");
        }
        return cleaned;
    }

    private String optionalText(String label, String value, int maxLength) throws LibraryException {
        if (value == null || value.isBlank())
            return null;
        return requiredText(label, value, maxLength);
    }

    private boolean containsUnsafeText(String value) {
        return value.indexOf('\0') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
    }

    private int readInt(String label, int minimum, int maximum) {
        return ask(label, value -> {
            try {
                int number = Integer.parseInt(value);
                if (number < minimum || number > maximum) {
                    throw new LibraryException(label + " must be between " + minimum + " and " + maximum + ".");
                }
                return number;
            } catch (NumberFormatException exception) {
                throw new LibraryException(label + " must be a whole number.");
            }
        });
    }

    private int readMenuChoice() {
        return ask("Choose an option", value -> {
            int choice;
            try {
                choice = Integer.parseInt(value);
            } catch (NumberFormatException exception) {
                throw new LibraryException("Enter a whole-number option shown in the menu.");
            }
            boolean available;
            if (choice == 0)
                return 0;
            available = switch (menuSection) {
                case HOME -> currentUser == null
                        ? choice == 1 || choice == 2
                        : choice == 1 || choice == 2
                                || (isStaff() && choice >= 3 && choice <= 5)
                                || (isAdmin() && choice == 6);
                case CATALOG -> choice >= 1 && choice <= (isStaff() ? 5 : 2);
                case PEOPLE -> isStaff() && choice >= 1 && choice <= 3;
                case CIRCULATION -> isStaff() && choice >= 1 && choice <= 3;
                case FINES -> isStaff() && choice >= 1 && choice <= 5;
                case ADMINISTRATION -> isAdmin() && choice >= 1 && choice <= 3;
            };
            if (!available)
                throw new LibraryException("Choose an option shown in the menu.");
            return choice;
        });
    }

    private BigDecimal readMoney(String label, boolean allowNegative) {
        return ask(label, value -> {
            BigDecimal amount = parseMoney(label, value);
            if (!allowNegative && amount.signum() < 0) {
                throw new LibraryException(label + " cannot be negative.");
            }
            return amount;
        });
    }

    private BigDecimal parseMoney(String label, String value) throws LibraryException {
        try {
            BigDecimal amount = new BigDecimal(value);
            int integerDigits = Math.max(0, amount.precision() - amount.scale());
            if (integerDigits > 10 || Math.max(0, amount.scale()) > 2) {
                throw new LibraryException(label + " must fit a 10-digit amount with at most 2 decimal places.");
            }
            return amount;
        } catch (NumberFormatException exception) {
            throw new LibraryException(label + " must be a valid amount, for example 12.50.");
        }
    }

    private char[] readPassword(String label, int minimumLength) {
        while (true) {
            Console console = System.console();
            char[] password = console == null
                    ? prompt(label).toCharArray()
                    : console.readPassword("%s (or type cancel): ", label);
            if (password == null)
                throw new NoSuchElementException("Input closed.");
            if (isCancel(password)) {
                Arrays.fill(password, '\0');
                throw new CancelledException();
            }
            if (password.length >= minimumLength && password.length <= 1_024)
                return password;
            Arrays.fill(password, '\0');
            if (minimumLength > 1) {
                System.out.println("  ! Password must be between " + minimumLength + " and 1024 characters.");
            } else {
                System.out.println("  ! Password cannot be empty and must not exceed 1024 characters.");
            }
        }
    }

    private boolean isCancel(char[] value) {
        String cancel = "cancel";
        if (value.length != cancel.length())
            return false;
        for (int i = 0; i < value.length; i++) {
            if (Character.toLowerCase(value[i]) != cancel.charAt(i))
                return false;
        }
        return true;
    }

    private void printTable(String title, String[] headers, List<String[]> rows, String emptyMessage) {
        System.out.println("\n-- " + title + " --");
        if (rows.isEmpty()) {
            System.out.println(emptyMessage);
            return;
        }
        TablePrinter.print(headers, rows);
    }

    private String display(String value, int maxLength) {
        if (value == null || value.isBlank())
            return "-";
        String cleaned = value.replace('\n', ' ').replace('\r', ' ').replace('\0', ' ');
        return cleaned.length() <= maxLength ? cleaned : cleaned.substring(0, maxLength - 1) + "…";
    }

    private String valueOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }
}