package main.java.library.uis;

import java.io.Console;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.Category;
import main.java.library.models.catalogs.CopyStatus;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.FineAdjustment;
import main.java.library.models.loans.Loan;
import main.java.library.models.loans.LoanStatus;
import main.java.library.models.loans.PaymentMethod;
import main.java.library.models.users.Gender;
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.services.BookCopyService;
import main.java.library.services.BookService;
import main.java.library.services.CategoryService;
import main.java.library.services.FineService;
import main.java.library.services.LoanService;
import main.java.library.services.MemberService;
import main.java.library.services.StaffService;
import main.java.library.services.UserService;

/** CLI for the current PostgreSQL-backed service layer. */
public final class MainMenu {

    private enum MenuSection {
        HOME, CATALOG, BOOKS, CATEGORIES, COPIES, PEOPLE, MEMBERS, STAFF,
        CIRCULATION, FINES, ADMINISTRATION, ACCOUNTS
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
                case CATALOG -> printMenuSection("CATALOG", isStaff() ? new String[][] {
                        { "1", "Books" }, { "2", "Categories" }, { "3", "Copies" }
                }
                        : new String[][] {
                                { "1", "Books" }, { "2", "Categories" }
                        });
                case BOOKS -> printMenuSection("BOOKS", isStaff() ? new String[][] {
                        { "1", "List books" }, { "2", "Find book by ID" },
                        { "3", "Search by title / author" }, { "4", "Add book" },
                        { "5", "Update book" }, { "6", "Delete book" }
                }
                        : new String[][] {
                                { "1", "List books" }, { "2", "Find book by ID" },
                                { "3", "Search by title / author" }
                        });
                case CATEGORIES -> printMenuSection("CATEGORIES", isStaff() ? new String[][] {
                        { "1", "List categories" }, { "2", "Find category by ID" },
                        { "3", "Find category by name" }, { "4", "Add category" },
                        { "5", "Update category" }, { "6", "Delete category" }
                }
                        : new String[][] {
                                { "1", "List categories" }, { "2", "Find category by ID" },
                                { "3", "Find category by name" }
                        });
                case COPIES -> printMenuSection("COPIES", new String[][] {
                        { "1", "List copies" }, { "2", "Find copy by ID" }, { "3", "Add copy" },
                        { "4", "Update copy" }
                });
                case PEOPLE -> printMenuSection("PEOPLE", new String[][] {
                        { "1", "Members" }, { "2", "Staff" }, { "3", "Find user by ID" }
                });
                case MEMBERS -> printMenuSection("MEMBERS", new String[][] {
                        { "1", "List members" }, { "2", "Find member by profile ID" },
                        { "3", "Find member by user ID" }, { "4", "Register member" },
                        { "5", "Update membership status / loan limit" },
                        { "6", "Edit member account details" }
                });
                case STAFF -> printMenuSection("STAFF", isAdmin() ? new String[][] {
                        { "1", "List staff" }, { "2", "Find staff by profile ID" },
                        { "3", "Find staff by user ID" }, { "4", "Register staff" },
                        { "5", "Update staff profile" }, { "6", "Provision administrator" },
                        { "7", "Promote staff to admin" }, { "8", "Demote admin to staff" }
                }
                        : new String[][] {
                                { "1", "List staff" }, { "2", "Find staff by profile ID" },
                                { "3", "Find staff by user ID" }
                        });
                case CIRCULATION -> printMenuSection("CIRCULATION", new String[][] {
                        { "1", "Checkout book (default fine rate)" },
                        { "2", "Checkout book (custom fine rate)" }, { "3", "Return loan" },
                        { "4", "List loans" }, { "5", "Find loan by ID" }
                });
                case FINES -> printMenuSection("FINES", new String[][] {
                        { "1", "Scan overdue fines" }, { "2", "Calculate fine by loan" },
                        { "3", "List fines" }, { "4", "Find fine by ID" },
                        { "5", "View adjustment history" }, { "6", "Adjust unpaid fine" },
                        { "7", "Mark fine paid" }
                });
                case ADMINISTRATION -> printMenuSection("ADMINISTRATION", new String[][] {
                        { "1", "User accounts" }, { "2", "Staff administration" }
                });
                case ACCOUNTS -> printMenuSection("USER ACCOUNTS", new String[][] {
                        { "1", "Find account by user ID" }, { "2", "Edit any account profile" },
                        { "3", "Update account role / active state" }, { "4", "Reset user password" },
                        { "5", "Switch account active status" }
                });
                case HOME -> throw new IllegalStateException("Home menu should be handled separately.");
            }
        }
        System.out.println("Choose 0 to return to the home menu. Type 'cancel' during an action to return home.");
    }

    private void printHomeMenu() {
        if (currentUser == null) {
            printMenuSection("HOME", new String[][] {
                    { "1", "Catalog" }, { "2", "Sign in" },
                    { "3", "Bootstrap first administrator (initial setup only)" }, { "0", "Exit" }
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
        if (currentUser.getRole() == Role.MEMBER) {
            options.add(new String[] { "3", "Edit my profile" });
            options.add(new String[] { "4", "My borrowing history" });
        }
        if (isAdmin())
            options.add(new String[] { "6", "Administration" });
        if (isStaff())
            options.add(new String[] { "7", "My borrowing history" });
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
            case BOOKS -> dispatchBooks(choice);
            case CATEGORIES -> dispatchCategories(choice);
            case COPIES -> dispatchCopies(choice);
            case PEOPLE -> dispatchPeople(choice);
            case MEMBERS -> dispatchMembers(choice);
            case STAFF -> dispatchStaff(choice);
            case CIRCULATION -> dispatchCirculation(choice);
            case FINES -> dispatchFines(choice);
            case ADMINISTRATION -> dispatchAdministration(choice);
            case ACCOUNTS -> dispatchAccounts(choice);
            case HOME -> throw new IllegalStateException("Home menu should be handled separately.");
        }
    }

    private void dispatchHome(int choice) throws LibraryException {
        if (currentUser == null) {
            switch (choice) {
                case 1 -> menuSection = MenuSection.CATALOG;
                case 2 -> signIn();
                case 3 -> bootstrapFirstAdmin();
                default -> System.out.println("Choose an option shown in the menu.");
            }
            return;
        }
        switch (choice) {
            case 1 -> menuSection = MenuSection.CATALOG;
            case 2 -> changePassword();
            case 3 -> {
                if (currentUser.getRole() == Role.MEMBER)
                    updateOwnMemberProfile();
                else
                    menuSection = MenuSection.PEOPLE;
            }
            case 4 -> {
                if (currentUser.getRole() == Role.MEMBER)
                    printBorrowingHistory(currentUser.getId());
                else
                    menuSection = MenuSection.CIRCULATION;
            }
            case 5 -> menuSection = MenuSection.FINES;
            case 6 -> {
                requireAdmin();
                menuSection = MenuSection.ADMINISTRATION;
            }
            case 7 -> {
                requireStaff();
                printBorrowingHistory(currentUser.getId());
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCatalog(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> menuSection = MenuSection.BOOKS;
            case 2 -> menuSection = MenuSection.CATEGORIES;
            case 3 -> {
                requireStaff();
                menuSection = MenuSection.COPIES;
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchBooks(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> listBooks();
            case 2 -> printBook(bookService.findById(readInt("Book ID", 1, Integer.MAX_VALUE)));
            case 3 -> searchBooksByNameOrAuthor();
            case 4 -> {
                requireStaff();
                addBook();
            }
            case 5 -> {
                requireStaff();
                updateBook();
            }
            case 6 -> {
                requireStaff();
                deleteBook();
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCategories(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> listCategories();
            case 2 -> printCategory(categoryService.findById(readInt("Category ID", 1, Integer.MAX_VALUE)));
            case 3 -> searchCategoriesByName();
            case 4 -> {
                requireStaff();
                addCategory();
            }
            case 5 -> {
                requireStaff();
                updateCategory();
            }
            case 6 -> {
                requireStaff();
                deleteCategory();
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCopies(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> listCopies();
            case 2 -> printCopy(bookCopyService.findById(readInt("Copy ID", 1, Integer.MAX_VALUE)));
            case 3 -> addCopy();
            case 4 -> updateCopy();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchPeople(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> menuSection = MenuSection.MEMBERS;
            case 2 -> menuSection = MenuSection.STAFF;
            case 3 -> printUser(userService.findAccountById(readInt("User ID", 1, Integer.MAX_VALUE)));
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchMembers(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> listMembers();
            case 2 -> printMember(memberService.findById(readInt("Member profile ID", 1, Integer.MAX_VALUE)));
            case 3 -> printMember(memberService.findByUserId(readInt("User ID", 1, Integer.MAX_VALUE)));
            case 4 -> registerMember();
            case 5 -> updateMemberStatus();
            case 6 -> editMemberProfile();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchStaff(int choice) throws LibraryException {
        switch (choice) {
            case 1 -> listStaff();
            case 2 -> printStaff(staffService.findById(readInt("Staff profile ID", 1, Integer.MAX_VALUE)));
            case 3 -> printStaff(staffService.findByUserId(readInt("User ID", 1, Integer.MAX_VALUE)));
            case 4 -> {
                requireAdmin();
                registerStaff();
            }
            case 5 -> {
                requireAdmin();
                updateStaffProfile();
            }
            case 6 -> {
                requireAdmin();
                provisionAdmin();
            }
            case 7 -> {
                requireAdmin();
                promoteStaff();
            }
            case 8 -> {
                requireAdmin();
                demoteAdmin();
            }
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchCirculation(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> checkout(false);
            case 2 -> checkout(true);
            case 3 -> returnLoan();
            case 4 -> listLoans();
            case 5 -> printLoan(loanService.findById(readInt("Loan ID", 1, Integer.MAX_VALUE)));
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchFines(int choice) throws LibraryException {
        requireStaff();
        switch (choice) {
            case 1 -> scanAllFines();
            case 2 -> calculateFine();
            case 3 -> listFines();
            case 4 -> printFine(fineService.findById(readInt("Fine ID", 1, Integer.MAX_VALUE)));
            case 5 -> printFineAdjustments();
            case 6 -> adjustFine();
            case 7 -> payFine();
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchAdministration(int choice) throws LibraryException {
        requireAdmin();
        switch (choice) {
            case 1 -> menuSection = MenuSection.ACCOUNTS;
            case 2 -> menuSection = MenuSection.STAFF;
            default -> System.out.println("Choose an option shown in the menu.");
        }
    }

    private void dispatchAccounts(int choice) throws LibraryException {
        requireAdmin();
        switch (choice) {
            case 1 -> printUser(userService.findAccountById(readInt("User ID", 1, Integer.MAX_VALUE)));
            case 2 -> editAnyUserProfile();
            case 3 -> updateAccountRoleAndState();
            case 4 -> resetUserPassword();
            case 5 -> setActiveStatus();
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
                    display(book.getCategoryName(), 32), valueOrDash(book.getIsbn()) });
        }
        printTable("BOOKS", new String[] { "ID", "Title", "Author", "Year", "Category", "ISBN" },
                rows, "No books found.");
    }

    private void searchBooksByNameOrAuthor() throws LibraryException {
        String query = readRequiredText("Book title or author", 300);
        List<Book> books = bookService.findByNameOrAuthor(query);
        List<String[]> rows = new ArrayList<>();
        for (Book book : books) {
            rows.add(new String[] { Integer.toString(book.getId()), display(book.getTitle(), 48),
                    display(book.getAuthor(), 36), Integer.toString(book.getPublicationYear()),
                    display(book.getCategoryName(), 32), valueOrDash(book.getIsbn()) });
        }
        printTable("BOOK SEARCH RESULTS", new String[] { "ID", "Title", "Author", "Year", "Category", "ISBN" },
                rows, "No books matched that title or author.");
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

    private void searchCategoriesByName() throws LibraryException {
        String query = readRequiredText("Category name", 150);
        List<Category> categories = categoryService.findByName(query);
        List<String[]> rows = new ArrayList<>();
        for (Category category : categories) {
            rows.add(new String[] { Integer.toString(category.getId()), display(category.getName(), 32),
                    display(valueOrDash(category.getDescription()), 48) });
        }
        printTable("CATEGORY SEARCH RESULTS", new String[] { "ID", "Name", "Description" }, rows,
                "No categories matched that name.");
    }

    private void updateBook() throws LibraryException {
        int id = readInt("Book ID", 1, Integer.MAX_VALUE);
        Book existing = bookService.findById(id);
        if (existing == null)
            throw new LibraryException("Book does not exist.");
        Book updated = new Book();
        updated.setId(id);
        updated.setTitle(readEditedRequiredText("Title", existing.getTitle(), 300));
        updated.setAuthor(readEditedRequiredText("Author", existing.getAuthor(), 300));
        updated.setIsbn(readEditedOptionalText("ISBN", existing.getIsbn(), 20));
        updated.setDescription(readEditedOptionalText("Description", existing.getDescription(), 50_000));
        updated.setCategoryId(readEditedInt("Category ID", existing.getCategoryId(), 1, Integer.MAX_VALUE));
        updated.setPublicationYear(readEditedInt("Publication year", existing.getPublicationYear(), 1, 9999));
        bookService.updateBook(currentUser.getId(), updated);
        System.out.println("Updated book " + id + ".");
    }

    private void deleteBook() throws LibraryException {
        int id = readInt("Book ID", 1, Integer.MAX_VALUE);
        if (confirm("Delete book " + id + "?")) {
            bookService.deleteBook(currentUser.getId(), id);
            System.out.println("Book deleted.");
        } else {
            System.out.println("Delete cancelled.");
        }
    }

    private void updateCategory() throws LibraryException {
        int id = readInt("Category ID", 1, Integer.MAX_VALUE);
        Category existing = categoryService.findById(id);
        if (existing == null)
            throw new LibraryException("Category does not exist.");
        Category updated = new Category();
        updated.setId(id);
        updated.setName(readEditedRequiredText("Category name", existing.getName(), 150));
        updated.setDescription(readEditedOptionalText("Description", existing.getDescription(), 10_000));
        categoryService.updateCategory(currentUser.getId(), updated);
        System.out.println("Updated category " + id + ".");
    }

    private void deleteCategory() throws LibraryException {
        int id = readInt("Category ID", 1, Integer.MAX_VALUE);
        if (confirm("Delete category " + id + "?")) {
            categoryService.deleteCategory(currentUser.getId(), id);
            System.out.println("Category deleted.");
        } else {
            System.out.println("Delete cancelled.");
        }
    }

    private void listCopies() throws LibraryException {
        List<BookCopy> copies = bookCopyService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (BookCopy copy : copies)
            rows.add(copyRow(copy));
        printTable("BOOK COPIES", new String[] { "Copy ID", "Book", "Barcode", "Status" },
                rows, "No book copies found.");
    }

    private void updateCopy() throws LibraryException {
        int copyId = readInt("Copy ID", 1, Integer.MAX_VALUE);
        String barcode = readRequiredText("New barcode", 100);
        CopyStatus status = ask("Status (INCIRCULATION/LOST/DAMAGED/WITHDRAWN)", value -> {
            try {
                return CopyStatus.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose INCIRCULATION, LOST, DAMAGED, or WITHDRAWN.");
            }
        });
        BookCopy updates = new BookCopy();
        updates.setId(copyId);
        updates.setBarcode(barcode);
        updates.setStatus(status);
        bookCopyService.updateCopy(currentUser.getId(), updates);
        System.out.println("Book copy updated.");
    }

    private String[] copyRow(BookCopy copy) {
        return new String[] {
                Integer.toString(copy.getId()),
                display(copy.getTitle(), 42),
                display(copy.getBarcode(), 28),
                copy.getDisplayStatus()
        };
    }

    private void printBook(Book book) {
        if (book == null) {
            System.out.println("Book not found.");
            return;
        }
        printTable("BOOK", new String[] { "ID", "Title", "Author", "Year", "Category", "ISBN", "Description" },
                singleRow(new String[] { Integer.toString(book.getId()), display(book.getTitle(), 36),
                        display(book.getAuthor(), 28), Integer.toString(book.getPublicationYear()),
                        display(book.getCategoryName(), 32), valueOrDash(book.getIsbn()),
                        display(valueOrDash(book.getDescription()), 36) }),
                "Book not found.");
        List<BookCopy> copies = book.getCopies() == null ? List.of() : book.getCopies();
        System.out.println("Copies: " + book.getCopyCount());
        List<String[]> copyRows = new ArrayList<>();
        for (BookCopy copy : copies) {
            copyRows.add(new String[] { Integer.toString(copy.getId()), display(copy.getBarcode(), 28),
                    copy.getDisplayStatus() });
        }
        printTable("BOOK COPY BARCODES", new String[] { "Copy ID", "Barcode", "Status" }, copyRows,
                "No copies found for this book.");
    }

    private void printCategory(Category category) {
        if (category == null) {
            System.out.println("Category not found.");
            return;
        }
        printTable("CATEGORY", new String[] { "ID", "Name", "Description" },
                singleRow(new String[] { Integer.toString(category.getId()), display(category.getName(), 32),
                        display(valueOrDash(category.getDescription()), 48) }),
                "Category not found.");
        List<String[]> bookRows = new ArrayList<>();
        if (category.getBooks() != null) {
            for (Book book : category.getBooks()) {
                bookRows.add(new String[] { Integer.toString(book.getId()), display(book.getTitle(), 48),
                        display(book.getAuthor(), 36), Integer.toString(book.getPublicationYear()),
                        valueOrDash(book.getIsbn()) });
            }
        }
        printTable("BOOKS IN CATEGORY", new String[] { "Book ID", "Title", "Author", "Year", "ISBN" },
                bookRows, "No books found in this category.");
    }

    private void printCopy(BookCopy copy) {
        if (copy == null) {
            System.out.println("Book copy not found.");
            return;
        }
        printTable("BOOK COPY", new String[] { "Copy ID", "Book", "Barcode", "Status" },
                singleRow(copyRow(copy)), "Book copy not found.");
    }

    private void listMembers() throws LibraryException {
        List<Member> members = memberService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (Member member : members) {
            User user = member.getUser();
            rows.add(new String[] { Integer.toString(member.getId()), display(member.getMembershipNumber(), 20),
                    member.getJoinedAt() == null ? "-" : member.getJoinedAt().toString(),
                    member.getStatus() == null ? "-" : member.getStatus().toString(),
                    Integer.toString(member.getMaxActiveLoans()), fullName(user),
                    display(user == null ? null : user.getEmail(), 34),
                    display(user == null ? null : user.getPhone(), 18),
                    user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                    user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                    user == null ? "-" : user.isActive() ? "Active" : "Inactive" });
        }
        printTable("MEMBERS", new String[] { "Member ID", "Membership #", "Joined", "Status", "Loan limit",
                "Name", "Email", "Phone", "Gender", "Role", "Account" }, rows, "No members found.");
    }

    private void listStaff() throws LibraryException {
        List<Staff> staffMembers = staffService.listAll();
        List<String[]> rows = new ArrayList<>();
        for (Staff staff : staffMembers) {
            User user = staff.getUser();
            rows.add(new String[] { Integer.toString(staff.getId()),
                    staff.getHiredAt() == null ? "-" : staff.getHiredAt().toString(),
                    display(valueOrDash(staff.getPosition()), 24),
                    staff.getSalary() == null ? "-" : staff.getSalary().toPlainString(),
                    Integer.toString(staff.getMaxActiveLoans()), fullName(user),
                    display(user == null ? null : user.getEmail(), 34),
                    display(user == null ? null : user.getPhone(), 18),
                    user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                    user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                    user == null ? "-" : user.isActive() ? "Active" : "Inactive" });
        }
        printTable("STAFF", new String[] { "Staff ID", "Hired at", "Position", "Salary", "Loan limit",
                "Name", "Email", "Phone", "Gender", "Role", "Account" }, rows,
                "No staff profiles found.");
    }

    private String fullName(User user) {
        return user == null ? "-" : display(user.getFirstName() + " " + user.getLastName(), 30);
    }

    private void printMember(Member member) throws LibraryException {
        if (member == null) {
            System.out.println("Member profile not found.");
            return;
        }
        User user = member.getUser();
        printTable("MEMBER", new String[] { "Member ID", "Membership #", "Joined", "Status", "Loan limit",
                "Name", "Email", "Phone", "Gender", "Role", "Account" },
                singleRow(new String[] { Integer.toString(member.getId()), display(member.getMembershipNumber(), 20),
                        member.getJoinedAt() == null ? "-" : member.getJoinedAt().toString(),
                        member.getStatus() == null ? "-" : member.getStatus().toString(),
                        Integer.toString(member.getMaxActiveLoans()),
                        fullName(user), display(user == null ? null : user.getEmail(), 34),
                        display(user == null ? null : user.getPhone(), 18),
                        user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                        user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                        user == null ? "-" : user.isActive() ? "Active" : "Inactive" }),
                "Member profile not found.");
        if (user != null)
            printBorrowingHistory(user.getId());
    }

    private void printStaff(Staff staff) throws LibraryException {
        if (staff == null) {
            System.out.println("Staff profile not found.");
            return;
        }
        User user = staff.getUser();
        printTable("STAFF", new String[] { "Staff ID", "Hired at", "Position", "Salary", "Loan limit",
                "Name", "Email", "Phone", "Gender", "Role", "Account" },
                singleRow(new String[] { Integer.toString(staff.getId()),
                        staff.getHiredAt() == null ? "-" : staff.getHiredAt().toString(),
                        display(valueOrDash(staff.getPosition()), 24),
                        staff.getSalary() == null ? "-" : staff.getSalary().toPlainString(),
                        Integer.toString(staff.getMaxActiveLoans()),
                        fullName(user), display(user == null ? null : user.getEmail(), 34),
                        display(user == null ? null : user.getPhone(), 18),
                        user == null || user.getGender() == null ? "-" : user.getGender().toString(),
                        user == null || user.getRole() == null ? "-" : user.getRole().toString(),
                        user == null ? "-" : user.isActive() ? "Active" : "Inactive" }),
                "Staff profile not found.");
        if (user != null)
            printBorrowingHistory(user.getId());
    }

    private void printBorrowingHistory(int borrowerUserId) throws LibraryException {
        List<Loan> loans = loanService.listByBorrowerId(currentUser.getId(), borrowerUserId);
        Map<Integer, Fine> finesByLoanId = new HashMap<>();
        for (Fine fine : fineService.listByBorrowerId(currentUser.getId(), borrowerUserId)) {
            finesByLoanId.put(fine.getLoanId(), fine);
        }
        List<String[]> rows = new ArrayList<>();
        for (Loan loan : loans) {
            LoanStatus status = loanService.getStatus(loan);
            Fine fine = finesByLoanId.get(loan.getId());
            rows.add(new String[] { Integer.toString(loan.getId()), display(loan.getBookCopyDisplayName(), 38),
                    loan.getLoanedAt() == null ? "-" : loan.getLoanedAt().toString(),
                    loan.getDueAt() == null ? "-" : loan.getDueAt().toString(), status.toString(),
                    loan.getReturnedAt() == null ? "-" : loan.getReturnedAt().toString(),
                    fine == null ? "-" : "$" + fine.getAmount().toPlainString(),
                    fine == null ? "-" : fine.getStatus().toString(),
                    fine == null || fine.getPaymentMethod() == null ? "-" : fine.getPaymentMethod().toString(),
                    display(loan.getLoanedByStaffName(), 24), display(loan.getReceivedByStaffName(), 24) });
        }
        printTable("BORROWING HISTORY", new String[] { "Loan ID", "Book / barcode", "Loaned", "Due", "Status",
                "Returned", "Fine amount", "Fine status", "Payment method", "Loaned by", "Received by" },
                rows, "No borrowing history found.");
    }

    private void printUser(User user) throws LibraryException {
        if (user == null) {
            System.out.println("User account not found.");
            return;
        }
        printTable("USER ACCOUNT", new String[] { "User ID", "Name", "Email", "Phone", "Gender", "Role", "Account" },
                singleRow(new String[] { Integer.toString(user.getId()), fullName(user),
                        display(user.getEmail(), 34), display(user.getPhone(), 18),
                        user.getGender() == null ? "-" : user.getGender().toString(),
                        user.getRole() == null ? "-" : user.getRole().toString(),
                        user.isActive() ? "Active" : "Inactive" }),
                "User account not found.");
        printBorrowingHistory(user.getId());
    }

    private void printLoan(Loan loan) {
        if (loan == null) {
            System.out.println("Loan not found.");
            return;
        }
        printTable("LOAN", new String[] { "ID", "Book / barcode", "Borrower", "Loaned by", "Received by",
                "Loaned", "Due", "Returned", "Fine/day" },
                singleRow(new String[] { Integer.toString(loan.getId()), display(loan.getBookCopyDisplayName(), 42),
                        display(loan.getBorrowerName(), 30), display(loan.getLoanedByStaffName(), 30),
                        display(loan.getReceivedByStaffName(), 30),
                        loan.getLoanedAt() == null ? "-" : loan.getLoanedAt().toString(),
                        loan.getDueAt() == null ? "-" : loan.getDueAt().toString(),
                        loan.getReturnedAt() == null ? "Active" : loan.getReturnedAt().toString(),
                        loan.getFineRatePerDay() == null ? "-" : "$" + loan.getFineRatePerDay().toPlainString() }),
                "Loan not found.");
    }

    private void printFineAdjustments() throws LibraryException {
        int fineId = readInt("Fine ID", 1, Integer.MAX_VALUE);
        List<FineAdjustment> adjustments = fineService.getAdjustmentHistory(currentUser.getId(), fineId);
        List<String[]> rows = new ArrayList<>();
        for (FineAdjustment adjustment : adjustments) {
            rows.add(new String[] { Integer.toString(adjustment.getId()), display(adjustment.getFineDisplayName(), 42),
                    "$" + adjustment.getPreviousAmount().toPlainString(),
                    "$" + adjustment.getNewAmount().toPlainString(),
                    display(adjustment.getAdjustedByStaffName(), 30),
                    adjustment.getAdjustedAt() == null ? "-" : adjustment.getAdjustedAt().toString(),
                    display(adjustment.getReason(), 48) });
        }
        printTable("FINE ADJUSTMENT HISTORY",
                new String[] { "ID", "Fine / loan", "Previous", "New amount", "Staff", "Adjusted at", "Reason" },
                rows, "No adjustments found for this fine.");
    }

    private void updateOwnMemberProfile() throws LibraryException {
        User updates = readEditedProfile(currentUser);
        userService.updateOwnMemberProfile(currentUser.getId(), updates);
        currentUser.setFirstName(updates.getFirstName());
        currentUser.setLastName(updates.getLastName());
        currentUser.setEmail(updates.getEmail());
        currentUser.setPhone(updates.getPhone());
        currentUser.setGender(updates.getGender());
        System.out.println("Your profile was updated.");
    }

    private void editMemberProfile() throws LibraryException {
        int memberId = readInt("Member profile ID", 1, Integer.MAX_VALUE);
        Member member = memberService.findById(memberId);
        if (member == null || member.getUser() == null)
            throw new LibraryException("Member profile not found.");
        User updates = readEditedProfile(member.getUser());
        userService.updateMemberProfileByStaff(currentUser.getId(), member.getUserId(), updates);
        System.out.println("Member account details updated.");
    }

    private void editAnyUserProfile() throws LibraryException {
        int userId = readInt("User ID", 1, Integer.MAX_VALUE);
        User existing = userService.findAccountById(userId);
        if (existing == null)
            throw new LibraryException("User account not found.");
        User updates = readEditedProfile(existing);
        userService.updateProfileByAdmin(currentUser.getId(), userId, updates);
        if (currentUser.getId() == userId) {
            currentUser.setFirstName(updates.getFirstName());
            currentUser.setLastName(updates.getLastName());
            currentUser.setEmail(updates.getEmail());
            currentUser.setPhone(updates.getPhone());
            currentUser.setGender(updates.getGender());
        }
        System.out.println("User profile updated.");
    }

    private User readEditedProfile(User existing) {
        User updated = new User();
        updated.setId(existing.getId());
        updated.setFirstName(readEditedRequiredText("First name", existing.getFirstName(), 100));
        updated.setLastName(readEditedRequiredText("Last name", existing.getLastName(), 100));
        updated.setEmail(ask("Email [" + existing.getEmail() + "] (blank keeps current)", value -> {
            if (value.isBlank())
                return existing.getEmail();
            return validateEmail(value);
        }));
        updated.setPhone(ask("Phone [" + valueOrDash(existing.getPhone()) + "] (blank keeps, '-' clears)", value -> {
            if (value.isBlank())
                return existing.getPhone();
            if (value.equals("-"))
                return null;
            return validatePhone(value);
        }));
        updated.setGender(ask("Gender [" + (existing.getGender() == null ? "NONE" : existing.getGender())
                + "] (blank keeps, NONE clears)", value -> {
                    if (value.isBlank())
                        return existing.getGender();
                    if (value.equalsIgnoreCase("NONE"))
                        return null;
                    try {
                        return Gender.valueOf(value.toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException exception) {
                        throw new LibraryException("Choose MALE, FEMALE, OTHER, or NONE.");
                    }
                }));
        return updated;
    }

    private String readEditedRequiredText(String label, String existing, int maxLength) {
        return ask(label + " [" + existing + "] (blank keeps current)",
                value -> value.isBlank() ? existing : requiredText(label, value, maxLength));
    }

    private String validateEmail(String value) throws LibraryException {
        String email = requiredText("Email", value, 254).toLowerCase(Locale.ROOT);
        int at = email.indexOf('@');
        if (at <= 0 || at != email.lastIndexOf('@') || at == email.length() - 1
                || email.chars().anyMatch(Character::isWhitespace)) {
            throw new LibraryException("Enter a valid email address (maximum 254 characters).");
        }
        return email;
    }

    private String validatePhone(String value) throws LibraryException {
        String phone = requiredText("Phone", value, 30);
        if (!phone.matches("[+0-9() .-]+")) {
            throw new LibraryException("Phone may contain digits, spaces, +, parentheses, dots, and hyphens only.");
        }
        long digits = phone.chars().filter(Character::isDigit).count();
        if (digits < 8 || digits > 15)
            throw new LibraryException("Phone must contain 8-15 digits.");
        return phone;
    }

    private void updateMemberStatus() throws LibraryException {
        int memberId = readInt("Member profile ID", 1, Integer.MAX_VALUE);
        Member member = memberService.findById(memberId);
        if (member == null)
            throw new LibraryException("Member profile not found.");
        MemberStatus status = ask("Status (ACTIVE/SUSPENDED) [" + member.getStatus() + "]", value -> {
            if (value.isBlank())
                return member.getStatus();
            try {
                return MemberStatus.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose ACTIVE or SUSPENDED.");
            }
        });
        int limit = readEditedInt("Maximum active loans", member.getMaxActiveLoans(), 0, Integer.MAX_VALUE);
        memberService.updateMemberByStaff(currentUser.getId(), memberId, status, limit);
        System.out.println("Membership settings updated.");
    }

    private void updateStaffProfile() throws LibraryException {
        int staffId = readInt("Staff profile ID", 1, Integer.MAX_VALUE);
        Staff existing = staffService.findById(staffId);
        if (existing == null)
            throw new LibraryException("Staff profile not found.");
        Staff updated = new Staff();
        updated.setId(existing.getId());
        updated.setUserId(existing.getUserId());
        updated.setPosition(readEditedOptionalText("Position", existing.getPosition(), 150));
        updated.setSalary(readEditedMoney("Salary", existing.getSalary(), true));
        updated.setMaxActiveLoans(
                readEditedInt("Maximum active loans", existing.getMaxActiveLoans(), 0, Integer.MAX_VALUE));
        staffService.updateStaffByAdmin(currentUser.getId(), updated);
        System.out.println("Staff profile updated.");
    }

    private void promoteStaff() throws LibraryException {
        int userId = readInt("Staff user ID", 1, Integer.MAX_VALUE);
        if (confirm("Promote staff user " + userId + " to administrator?")) {
            staffService.promoteToAdmin(currentUser.getId(), userId);
            System.out.println("Staff account promoted.");
        }
    }

    private void demoteAdmin() throws LibraryException {
        int userId = readInt("Administrator user ID", 1, Integer.MAX_VALUE);
        if (confirm("Demote administrator " + userId + " to staff?")) {
            staffService.demoteAdmin(currentUser.getId(), userId);
            System.out.println("Administrator demoted.");
        }
    }

    private void updateAccountRoleAndState() throws LibraryException {
        int userId = readInt("User ID to update", 1, Integer.MAX_VALUE);
        if (userId == currentUser.getId()) {
            throw new LibraryException(
                    "Use 'Edit any account profile' for your own details; role and state cannot be changed here.");
        }
        User existing = userService.findAccountById(userId);
        if (existing == null)
            throw new LibraryException("User account not found.");
        User updated = new User();
        updated.setId(existing.getId());
        updated.setFirstName(existing.getFirstName());
        updated.setLastName(existing.getLastName());
        updated.setEmail(existing.getEmail());
        updated.setPhone(existing.getPhone());
        updated.setGender(existing.getGender());
        updated.setRole(ask("Role (MEMBER/STAFF/ADMIN) [" + existing.getRole() + "]", value -> {
            if (value.isBlank())
                return existing.getRole();
            try {
                return Role.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose MEMBER, STAFF, or ADMIN.");
            }
        }));
        updated.setActive(ask("Active (yes/no) [" + (existing.isActive() ? "yes" : "no") + "]", value -> {
            if (value.isBlank())
                return existing.isActive();
            if (value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("y"))
                return true;
            if (value.equalsIgnoreCase("no") || value.equalsIgnoreCase("n"))
                return false;
            throw new LibraryException("Enter yes or no.");
        }));
        userService.updateAccountByAdmin(currentUser.getId(), updated);
        System.out.println("Account role and state updated.");
    }

    private void resetUserPassword() throws LibraryException {
        int userId = readInt("User ID", 1, Integer.MAX_VALUE);
        char[] password = readPassword("New temporary password (at least 12 characters)", 12);
        userService.resetUserPasswordByAdmin(currentUser.getId(), userId, password);
        System.out.println("User password reset.");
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

    private void checkout(boolean customRate) throws LibraryException {
        int borrowerId = readInt("Borrower user ID", 1, Integer.MAX_VALUE);
        int copyId = readInt("Book copy ID", 1, Integer.MAX_VALUE);
        Loan loan;
        if (customRate) {
            BigDecimal rate = readMoney("Fine rate per day in USD", false);
            loan = loanService.checkOutBook(currentUser.getId(), borrowerId, copyId, rate);
        } else {
            loan = loanService.checkOutBook(currentUser.getId(), borrowerId, copyId);
        }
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
            rows.add(new String[] { Integer.toString(loan.getId()), display(loan.getBookCopyDisplayName(), 42),
                    display(loan.getBorrowerName(), 30), display(loan.getLoanedByStaffName(), 30),
                    display(loan.getReceivedByStaffName(), 30),
                    loan.getLoanedAt() == null ? "-" : loan.getLoanedAt().toString(),
                    loan.getDueAt() == null ? "-" : loan.getDueAt().toString(),
                    loan.getReturnedAt() == null ? "Active" : loan.getReturnedAt().toString(),
                    loan.getFineRatePerDay() == null ? "-" : "$" + loan.getFineRatePerDay().toPlainString() });
        }
        printTable("LOAN", new String[] { "ID", "Book / barcode", "Borrower", "Loaned by", "Received by",
                "Loaned", "Due", "Returned", "Fine/day" }, rows,
                "No loans found.");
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
        String availableMethods = String.join("/", Arrays.stream(PaymentMethod.values())
                .map(PaymentMethod::name).toList());
        PaymentMethod method = ask("Payment method (" + availableMethods + ")", value -> {
            try {
                return PaymentMethod.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new LibraryException("Choose one of: " + availableMethods + ".");
            }
        });
        Fine fine = fineService.markPaid(currentUser.getId(), fineId, method);
        System.out.println("Fine " + fine.getId() + " marked paid using " + fine.getPaymentMethod() + ".");
    }

    private void setActiveStatus() throws LibraryException {
        int userId = readInt("User ID", 1, Integer.MAX_VALUE);
        User existing = userService.findAccountById(userId);
        if (existing == null) {
            throw new LibraryException("User account was not found.");
        }

        boolean deactivate = existing.isActive();
        if (confirm((deactivate ? "Deactivate" : "Reactivate") + " user account " + userId + "?")) {
            userService.setActiveStatusByAdmin(currentUser.getId(), userId);
            System.out.println(deactivate ? "Account deactivated." : "Account reactivated.");
        }
    }

    private void printFines(List<Fine> fines) {
        List<String[]> rows = new ArrayList<>();
        for (Fine fine : fines) {
            rows.add(new String[] { Integer.toString(fine.getId()), display(fine.getLoanDisplayName(), 58),
                    Long.toString(fine.getDaysOverdue()), "$" + fine.getAmount().toPlainString(),
                    fine.getStatus().toString(), fine.getPaymentMethod() == null
                            ? "Unpaid"
                            : fine.getPaymentMethod().toString(),
                    display(fine.getPaidByStaffName(), 30) });
        }
        printTable("FINES", new String[] { "ID", "Loan / book / borrower", "Overdue days", "Amount", "Status",
                "Payment", "Paid by" }, rows, "No fines found.");
    }

    private void printFine(Fine fine) {
        if (fine == null) {
            System.out.println("Fine not found.");
            return;
        }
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

    private String readEditedOptionalText(String label, String existing, int maxLength) {
        return ask(label + " [" + valueOrDash(existing) + "] (blank keeps, '-' clears)", value -> {
            if (value.isBlank())
                return existing;
            if (value.equals("-"))
                return null;
            return requiredText(label, value, maxLength);
        });
    }

    private int readEditedInt(String label, int existing, int minimum, int maximum) {
        return ask(label + " [" + existing + "] (blank keeps current)", value -> {
            if (value.isBlank())
                return existing;
            try {
                int parsed = Integer.parseInt(value);
                if (parsed < minimum || parsed > maximum) {
                    throw new LibraryException(label + " must be between " + minimum + " and " + maximum + ".");
                }
                return parsed;
            } catch (NumberFormatException exception) {
                throw new LibraryException(label + " must be a whole number.");
            }
        });
    }

    private BigDecimal readEditedMoney(String label, BigDecimal existing, boolean allowClear) {
        String oldValue = existing == null ? "-" : existing.toPlainString();
        return ask(label + " [" + oldValue + "] (blank keeps current"
                + (allowClear ? ", '-' clears" : "") + ")", value -> {
                    if (value.isBlank())
                        return existing;
                    if (allowClear && value.equals("-"))
                        return null;
                    BigDecimal amount = parseMoney(label, value);
                    if (amount.signum() < 0)
                        throw new LibraryException(label + " cannot be negative.");
                    return amount;
                });
    }

    private boolean confirm(String question) {
        return ask(question + " (yes/no)", value -> {
            if (value.equalsIgnoreCase("yes") || value.equalsIgnoreCase("y"))
                return true;
            if (value.equalsIgnoreCase("no") || value.equalsIgnoreCase("n"))
                return false;
            throw new LibraryException("Enter yes or no.");
        });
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
                        ? choice >= 1 && choice <= 3
                        : choice == 1 || choice == 2
                                || (currentUser.getRole() == Role.MEMBER && choice >= 3 && choice <= 4)
                                || (isStaff() && choice >= 3 && choice <= 5)
                                || (isStaff() && choice == 7)
                                || (isAdmin() && choice == 6);
                case CATALOG -> choice >= 1 && choice <= (isStaff() ? 3 : 2);
                case BOOKS, CATEGORIES -> choice >= 1 && choice <= (isStaff() ? 6 : 3);
                case COPIES -> isStaff() && choice >= 1 && choice <= 6;
                case PEOPLE -> isStaff() && choice >= 1 && choice <= 3;
                case MEMBERS -> isStaff() && choice >= 1 && choice <= 6;
                case STAFF -> isStaff() && choice >= 1 && choice <= (isAdmin() ? 8 : 3);
                case CIRCULATION -> isStaff() && choice >= 1 && choice <= 5;
                case FINES -> isStaff() && choice >= 1 && choice <= 7;
                case ADMINISTRATION -> isAdmin() && choice >= 1 && choice <= 2;
                case ACCOUNTS -> isAdmin() && choice >= 1 && choice <= 5;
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

    private List<String[]> singleRow(String[] row) {
        List<String[]> rows = new ArrayList<>();
        rows.add(row);
        return rows;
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