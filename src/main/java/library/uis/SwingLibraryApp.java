package main.java.library.uis;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import main.java.library.exceptions.LibraryException;
import main.java.library.models.catalogs.Book;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.Category;
import main.java.library.models.loans.Fine;
import main.java.library.models.loans.Loan;
import main.java.library.models.loans.PaymentMethod;
import main.java.library.models.users.Member;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;
import main.java.library.services.BookCopyService;
import main.java.library.services.BookService;
import main.java.library.services.CategoryService;
import main.java.library.services.FineService;
import main.java.library.services.LoanService;
import main.java.library.services.MemberService;
import main.java.library.services.UserService;

/**
 * Modern desktop interface for the existing PostgreSQL-backed library services.
 */
public final class SwingLibraryApp {
    private static final Color NAVY = new Color(22, 34, 57);
    private static final Color BLUE = new Color(67, 105, 232);
    private static final Color BG = new Color(244, 247, 252);
    private static final Color TEXT = new Color(39, 50, 69);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UserService users = new UserService();
    private final BookService books = new BookService();
    private final CategoryService categories = new CategoryService();
    private final BookCopyService copies = new BookCopyService();
    private final MemberService members = new MemberService();
    private final LoanService loans = new LoanService();
    private final FineService fines = new FineService();
    private User user;
    private JFrame frame;
    private JPanel content;
    private JLabel pageTitle;

    private SwingLibraryApp() {
    }

    public static void launch() {
        SwingUtilities.invokeLater(() -> {
            setLookAndFeel();
            new SwingLibraryApp().signIn();
        });
    }

    private static void setLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        UIManager.put("Button.arc", 12);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Table.selectionBackground", new Color(226, 235, 255));
        UIManager.put("Table.selectionForeground", TEXT);
    }

    private void signIn() {
        JTextField email = new JTextField(23);
        JPasswordField password = new JPasswordField(23);
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(18, 24, 10, 24));
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(8, 6, 8, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.gridx = 0;
        g.gridy = 0;
        form.add(label("Email address"), g);
        g.gridx = 1;
        form.add(email, g);
        g.gridx = 0;
        g.gridy = 1;
        form.add(label("Password"), g);
        g.gridx = 1;
        form.add(password, g);
        while (true) {
            int result = JOptionPane.showConfirmDialog(null, form, "Library Management System · Sign in",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (result != JOptionPane.OK_OPTION)
                return;
            try {
                user = users.authenticate(email.getText().trim(), password.getPassword());
                openDashboard();
                return;
            } catch (LibraryException ex) {
                JOptionPane.showMessageDialog(null, ex.getMessage(), "Sign-in failed", JOptionPane.WARNING_MESSAGE);
                password.setText("");
            }
        }
    }

    private void openDashboard() {
        frame = new JFrame("Library Management System");
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1120, 720));
        frame.setSize(1440, 900);
        frame.setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG);
        root.add(sidebar(), BorderLayout.WEST);
        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(BG);
        right.add(topbar(), BorderLayout.NORTH);
        content = new JPanel(new BorderLayout(0, 18));
        content.setBackground(BG);
        content.setBorder(new EmptyBorder(24, 28, 28, 28));
        right.add(content, BorderLayout.CENTER);
        root.add(right, BorderLayout.CENTER);
        frame.setContentPane(root);
        frame.setVisible(true);
        showDashboard();
    }

    private JPanel sidebar() {
        JPanel side = new JPanel();
        side.setBackground(NAVY);
        side.setPreferredSize(new Dimension(245, 0));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        JLabel brand = new JLabel("  ✦  LIBRARY HUB");
        brand.setForeground(Color.WHITE);
        brand.setFont(new Font("Segoe UI", Font.BOLD, 20));
        brand.setBorder(new EmptyBorder(28, 18, 30, 10));
        side.add(brand);
        nav(side, "▦", "Dashboard", this::showDashboard);
        nav(side, "▤", "Books", this::showBooks);
        nav(side, "▧", "Categories", this::showCategories);
        nav(side, "▣", "Book Copies", this::showCopies);
        if (isStaff()) {
            nav(side, "♙", "Members", this::showMembers);
            nav(side, "⇄", "Circulation", this::showLoans);
            nav(side, "＄", "Fines & Payments", this::showFines);
        } else
            nav(side, "⇄", "My Borrowing", this::showLoans);
        side.add(Box.createVerticalGlue());
        JLabel version = new JLabel("  LIBRARY MANAGEMENT  •  v1.0");
        version.setForeground(new Color(154, 166, 190));
        version.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        version.setBorder(new EmptyBorder(15, 15, 22, 5));
        side.add(version);
        return side;
    }

    private void nav(JPanel side, String icon, String title, Runnable action) {
        JButton b = new JButton(icon + "    " + title);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setForeground(new Color(222, 229, 242));
        b.setBackground(NAVY);
        b.setBorder(new EmptyBorder(13, 22, 13, 10));
        b.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        b.setFocusPainted(false);
        b.setMaximumSize(new Dimension(245, 48));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> action.run());
        side.add(b);
    }

    private JPanel topbar() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(15, 28, 15, 28));
        pageTitle = new JLabel("Dashboard");
        pageTitle.setFont(new Font("Segoe UI", Font.BOLD, 21));
        pageTitle.setForeground(TEXT);
        p.add(pageTitle, BorderLayout.WEST);
        JPanel profile = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        profile.setOpaque(false);
        JLabel name = new JLabel(user.getFirstName() + " " + user.getLastName() + "  ·  " + user.getRole());
        name.setForeground(TEXT);
        name.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        JButton out = new JButton("Sign out");
        styleButton(out, false);
        out.addActionListener(e -> {
            frame.dispose();
            user = null;
            signIn();
        });
        profile.add(name);
        profile.add(out);
        p.add(profile, BorderLayout.EAST);
        return p;
    }

    private void showDashboard() {
        page("Dashboard", "Welcome back, " + user.getFirstName() + "", "Here is an overview of your library.");
        try {
            List<Book> b = books.listAll();
            List<Category> c = categories.listAll();
            JPanel cards = new JPanel(new GridLayout(1, 3, 16, 0));
            cards.setOpaque(false);
            cards.add(statCard("TOTAL BOOK TITLES", String.valueOf(b.size()), "▤", new Color(232, 239, 255)));
            cards.add(statCard("CATEGORIES", String.valueOf(c.size()), "▧", new Color(232, 248, 241)));
            if (isStaff())
                cards.add(statCard("ACTIVE LOANS",
                        String.valueOf(loans.listAll().stream().filter(x -> x.getReturnedAt() == null).count()), "⇄",
                        new Color(255, 244, 228)));
            else
                cards.add(statCard("MY LOANS", String.valueOf(
                        loans.listByBorrowerId(user.getId(), user.getId()).size()), "⇄",
                        new Color(255, 244, 228)));
            content.add(cards, BorderLayout.CENTER);
            JPanel lower = panelCard();
            lower.setLayout(new BorderLayout(0, 10));
            lower.add(
                    sectionHeading("Quick access",
                            "Choose a section from the navigation menu to manage library records."),
                    BorderLayout.NORTH);
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 15));
            actions.setOpaque(false);
            JButton booksBtn = actionButton("Browse books");
            booksBtn.addActionListener(e -> showBooks());
            JButton catBtn = actionButton("View categories");
            catBtn.addActionListener(e -> showCategories());
            actions.add(booksBtn);
            actions.add(catBtn);
            lower.add(actions, BorderLayout.CENTER);
            content.add(lower, BorderLayout.SOUTH);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private JPanel statCard(String title, String value, String icon, Color tint) {
        JPanel p = panelCard();
        p.setLayout(new BorderLayout(8, 10));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel t = new JLabel(title);
        t.setFont(new Font("Segoe UI", Font.BOLD, 11));
        t.setForeground(new Color(119, 130, 151));
        top.add(t, BorderLayout.WEST);
        JLabel i = new JLabel(icon);
        i.setOpaque(true);
        i.setBackground(tint);
        i.setForeground(BLUE);
        i.setHorizontalAlignment(SwingConstants.CENTER);
        i.setPreferredSize(new Dimension(42, 42));
        i.setFont(new Font("Segoe UI", Font.BOLD, 20));
        top.add(i, BorderLayout.EAST);
        JLabel v = new JLabel(value);
        v.setFont(new Font("Segoe UI", Font.BOLD, 31));
        v.setForeground(TEXT);
        p.add(top, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    private void showBooks() {
        page("Books", "Book catalog", "Search, review and maintain the library collection.");
        try {
            List<Book> data = books.listAll();
            String[] cols = { "ID", "Title", "Author", "Year", "Category", "ISBN", "Copies" };
            DefaultTableModel m = model(cols);
            for (Book b : data)
                m.addRow(new Object[] { b.getId(), b.getTitle(), b.getAuthor(), b.getPublicationYear(),
                        b.getCategoryName(), b.getIsbn(), b.getCopyCount() });
            JTable table = table(m);
            JPanel card = tableCard(table, "Search by title, author or ISBN");
            JPanel actions = toolbar(card, "Books");
            if (isStaff()) {
                JButton add = actionButton("＋  Add book");
                add.addActionListener(e -> bookDialog(null));
                actions.add(add);
                JButton edit = plainButton("Edit selected");
                edit.addActionListener(e -> {
                    Book b = selectedBook(table, data);
                    if (b != null)
                        bookDialog(b);
                });
                actions.add(edit);
                JButton del = dangerButton("Delete selected");
                del.addActionListener(e -> {
                    Book b = selectedBook(table, data);
                    if (b != null && confirm("Delete '" + b.getTitle() + "'?"))
                        run(() -> books.deleteBook(user.getId(), b.getId()), this::showBooks);
                });
                actions.add(del);
            }
            content.add(card, BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private Book selectedBook(JTable t, List<Book> data) {
        int r = t.getSelectedRow();
        return r < 0 ? noSelection() : data.get(t.convertRowIndexToModel(r));
    }

    private Book noSelection() {
        JOptionPane.showMessageDialog(frame, "Please select a row first.");
        return null;
    }

    private void bookDialog(Book existing) {
        try {
            List<Category> cats = categories.listAll();
            if (cats.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Create a category first.");
                return;
            }
            JTextField title = new JTextField(existing == null ? "" : existing.getTitle(), 24),
                    author = new JTextField(existing == null ? "" : existing.getAuthor(), 24),
                    year = new JTextField(existing == null ? "" : String.valueOf(existing.getPublicationYear()), 24),
                    isbn = new JTextField(existing == null ? "" : existing.getIsbn(), 24);
            JComboBox<Category> category = new JComboBox<>(cats.toArray(new Category[0]));
            category.setRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected,
                        boolean focus) {
                    super.getListCellRendererComponent(list, value, index, selected, focus);
                    if (value instanceof Category c)
                        setText(c.getName());
                    return this;
                }
            });
            if (existing != null)
                for (Category c : cats)
                    if (c.getId() == existing.getCategoryId())
                        category.setSelectedItem(c);
            JPanel f = formPanel();
            addField(f, "Book title", title);
            addField(f, "Author", author);
            addField(f, "Publication year", year);
            addField(f, "ISBN", isbn);
            addField(f, "Category", category);
            if (JOptionPane.showConfirmDialog(frame, f, existing == null ? "Add book" : "Edit book",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
                return;
            Book b = existing == null ? new Book() : existing;
            b.setTitle(title.getText().trim());
            b.setAuthor(author.getText().trim());
            b.setPublicationYear(Integer.parseInt(year.getText().trim()));
            b.setIsbn(isbn.getText().trim());
            b.setCategoryId(((Category) category.getSelectedItem()).getId());
            run(() -> {
                if (existing == null)
                    books.createBook(user.getId(), b);
                else
                    books.updateBook(user.getId(), b);
            }, this::showBooks);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showCategories() {
        page("Categories", "Book categories", "Organize books into clear and searchable categories.");
        try {
            List<Category> d = categories.listAll();
            DefaultTableModel m = model("ID", "Category name", "Description");
            for (Category c : d)
                m.addRow(new Object[] { c.getId(), c.getName(), c.getDescription() });
            JTable t = table(m);
            JPanel card = tableCard(t, "Search categories");
            JPanel a = toolbar(card, "Categories");
            if (isStaff()) {
                JButton add = actionButton("＋  Add category");
                add.addActionListener(e -> categoryDialog(null));
                a.add(add);
                JButton edit = plainButton("Edit selected");
                edit.addActionListener(e -> {
                    int r = t.getSelectedRow();
                    if (r >= 0)
                        categoryDialog(d.get(t.convertRowIndexToModel(r)));
                    else
                        noSelection();
                });
                a.add(edit);
                JButton del = dangerButton("Delete selected");
                del.addActionListener(e -> {
                    int r = t.getSelectedRow();
                    if (r < 0) {
                        noSelection();
                        return;
                    }
                    Category c = d.get(t.convertRowIndexToModel(r));
                    if (confirm("Delete category '" + c.getName() + "'?"))
                        run(() -> categories.deleteCategory(user.getId(), c.getId()), this::showCategories);
                });
                a.add(del);
            }
            content.add(card, BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void categoryDialog(Category old) {
        JTextField name = new JTextField(old == null ? "" : old.getName(), 24);
        JTextArea desc = new JTextArea(old == null ? "" : old.getDescription(), 4, 24);
        JPanel f = formPanel();
        addField(f, "Category name", name);
        addField(f, "Description", new JScrollPane(desc));
        if (JOptionPane.showConfirmDialog(frame, f, old == null ? "Add category" : "Edit category",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
            return;
        Category c = old == null ? new Category() : old;
        c.setName(name.getText().trim());
        c.setDescription(desc.getText().trim());
        run(() -> {
            if (old == null)
                categories.createCategory(user.getId(), c);
            else
                categories.updateCategory(user.getId(), c);
        }, this::showCategories);
    }

    private void showCopies() {
        page("Book Copies", "Physical inventory", "Track individual barcodes and copy availability.");
        try {
            List<BookCopy> d = copies.listAll();
            DefaultTableModel m = model("ID", "Book", "Barcode", "Status", "Active loan");
            for (BookCopy c : d)
                m.addRow(new Object[] { c.getId(), c.getTitle(), c.getBarcode(), c.getDisplayStatus(),
                        c.hasActiveLoan() ? "Yes" : "No" });
            content.add(tableCard(table(m), "Search by title or barcode"), BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showMembers() {
        page("Members", "Member directory", "View registered members and their membership status.");
        try {
            List<Member> d = members.listAll();
            DefaultTableModel m = model("ID", "Membership #", "Full name", "Email", "Phone", "Joined", "Status",
                    "Loan limit");
            for (Member x : d) {
                User u = x.getUser();
                m.addRow(new Object[] { x.getId(), x.getMembershipNumber(), u.getFirstName() + " " + u.getLastName(),
                        u.getEmail(), u.getPhone(), x.getJoinedAt(), x.getStatus(), x.getMaxActiveLoans() });
            }
            content.add(tableCard(table(m), "Search members by name, email or membership number"), BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showLoans() {
        page("Circulation", "Borrowing records", "Review loans and process book returns.");
        try {
            List<Loan> d = isStaff() ? loans.listAll()
                    : loans.listByBorrowerId(user.getId(), user.getId());
            DefaultTableModel m = model("ID", "Book / Barcode", "Borrower", "Loaned at", "Due date", "Returned at",
                    "Status", "Fine / day");
            for (Loan l : d)
                m.addRow(
                        new Object[] { l.getId(), l.getBookCopyDisplayName(), l.getBorrowerName(), fmt(l.getLoanedAt()),
                                fmt(l.getDueAt()), fmt(l.getReturnedAt()), loans.getStatus(l), l.getFineRatePerDay() });
            JTable t = table(m);
            JPanel card = tableCard(t, "Search borrowing records");
            JPanel a = toolbar(card, "Loans");
            if (isStaff()) {
                JButton ret = actionButton("Return selected loan");
                ret.addActionListener(e -> {
                    int r = t.getSelectedRow();
                    if (r < 0) {
                        noSelection();
                        return;
                    }
                    Loan l = d.get(t.convertRowIndexToModel(r));
                    if (confirm("Confirm return for loan #" + l.getId() + "?"))
                        run(() -> loans.returnBook(user.getId(), l.getId()), this::showLoans);
                });
                a.add(ret);
            }
            content.add(card, BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void showFines() {
        page("Fines & Payments", "Fine management", "Review overdue charges and record payments.");
        try {
            List<Fine> d = fines.listAll();
            DefaultTableModel m = model("ID", "Loan / Book", "Overdue days", "Amount", "Status", "Payment method",
                    "Paid by");
            for (Fine f : d)
                m.addRow(new Object[] { f.getId(), f.getLoanDisplayName(), f.getDaysOverdue(), f.getAmount(),
                        f.getStatus(), f.getPaymentMethod(), f.getPaidByStaffName() });
            JTable t = table(m);
            JPanel card = tableCard(t, "Search fines by ID or book");
            JPanel a = toolbar(card, "Fines");
            JButton scan = actionButton("↻  Update overdue fines");
            scan.addActionListener(e -> run(() -> fines.calculateAllOverdue(user.getId()), this::showFines));
            a.add(scan);
            JButton paid = plainButton("Mark selected as paid");
            paid.addActionListener(e -> {
                int r = t.getSelectedRow();
                if (r < 0) {
                    noSelection();
                    return;
                }
                Fine f = d.get(t.convertRowIndexToModel(r));
                Object choice = JOptionPane.showInputDialog(frame, "Select payment method", "Record payment",
                        JOptionPane.PLAIN_MESSAGE, null, PaymentMethod.values(), PaymentMethod.CASH);
                if (choice != null)
                    run(() -> fines.markPaid(user.getId(), f.getId(), (PaymentMethod) choice), this::showFines);
            });
            a.add(paid);
            content.add(card, BorderLayout.CENTER);
        } catch (Exception ex) {
            showError(ex);
        }
    }

    private void page(String title, String heading, String subtitle) {
        pageTitle.setText(title);
        content.removeAll();
        JPanel intro = new JPanel();
        intro.setOpaque(false);
        intro.setLayout(new BoxLayout(intro, BoxLayout.Y_AXIS));
        JLabel h = new JLabel(heading);
        h.setFont(new Font("Segoe UI", Font.BOLD, 25));
        h.setForeground(TEXT);
        JLabel s = new JLabel(subtitle);
        s.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        s.setForeground(new Color(125, 136, 154));
        intro.add(h);
        intro.add(Box.createVerticalStrut(5));
        intro.add(s);
        content.add(intro, BorderLayout.NORTH);
        content.revalidate();
        content.repaint();
    }

    private JPanel tableCard(JTable table, String placeholder) {
        JPanel p = panelCard();
        p.setLayout(new BorderLayout(0, 14));
        JTextField search = new JTextField();
        search.putClientProperty("JTextField.placeholderText", placeholder);
        search.setPreferredSize(new Dimension(320, 38));
        search.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.add(search, BorderLayout.WEST);
        p.add(head, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(new Color(231, 235, 242)));
        p.add(scroll, BorderLayout.CENTER);
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>((DefaultTableModel) table.getModel());
        table.setRowSorter(sorter);
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void filter() {
                sorter.setRowFilter(search.getText().trim().isEmpty() ? null
                        : RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(search.getText().trim())));
            }

            public void insertUpdate(DocumentEvent e) {
                filter();
            }

            public void removeUpdate(DocumentEvent e) {
                filter();
            }

            public void changedUpdate(DocumentEvent e) {
                filter();
            }
        });
        return p;
    }

    private JPanel toolbar(JPanel card, String ignored) {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        card.add(actions, BorderLayout.SOUTH);
        return actions;
    }

    private JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setRowHeight(38);
        t.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        t.setForeground(TEXT);
        t.setGridColor(new Color(237, 240, 245));
        t.setShowVerticalLines(false);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));
        t.getTableHeader().setForeground(new Color(100, 112, 132));
        t.getTableHeader().setBackground(new Color(248, 250, 253));
        t.getTableHeader().setPreferredSize(new Dimension(0, 40));
        return t;
    }

    private DefaultTableModel model(String... cols) {
        return new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
    }

    private JPanel panelCard() {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(231, 235, 242)),
                new EmptyBorder(20, 20, 20, 20)));
        return p;
    }

    private JPanel sectionHeading(String title, String desc) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        JLabel a = new JLabel(title);
        a.setFont(new Font("Segoe UI", Font.BOLD, 16));
        a.setForeground(TEXT);
        JLabel b = new JLabel(desc);
        b.setForeground(new Color(125, 136, 154));
        p.add(a);
        p.add(Box.createVerticalStrut(5));
        p.add(b);
        return p;
    }

    private JPanel formPanel() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(new EmptyBorder(8, 8, 8, 8));
        return p;
    }

    private void addField(JPanel p, String title, Component field) {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(7, 7, 7, 7);
        g.anchor = GridBagConstraints.WEST;
        g.gridx = 0;
        g.gridy = p.getComponentCount() / 2;
        p.add(label(title), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        p.add(field, g);
    }

    private JLabel label(String s) {
        JLabel l = new JLabel(s);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        l.setForeground(TEXT);
        return l;
    }

    private JButton actionButton(String s) {
        JButton b = new JButton(s);
        styleButton(b, true);
        return b;
    }

    private JButton plainButton(String s) {
        JButton b = new JButton(s);
        styleButton(b, false);
        return b;
    }

    private JButton dangerButton(String s) {
        JButton b = new JButton(s);
        b.setForeground(new Color(190, 61, 70));
        b.setBackground(new Color(255, 242, 242));
        b.setBorder(new EmptyBorder(9, 14, 9, 14));
        return b;
    }

    private void styleButton(JButton b, boolean primary) {
        b.setFont(new Font("Segoe UI", Font.BOLD, 12));
        b.setFocusPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(10, 15, 10, 15));
        b.setBackground(primary ? BLUE : new Color(245, 247, 251));
        b.setForeground(primary ? Color.WHITE : TEXT);
    }

    private boolean isStaff() {
        return user.getRole() == Role.STAFF || user.getRole() == Role.ADMIN;
    }

    private boolean confirm(String s) {
        return JOptionPane.showConfirmDialog(frame, s, "Please confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private String fmt(java.time.LocalDateTime d) {
        return d == null ? "—" : DATE.format(d);
    }

    private void showError(Exception e) {
        JOptionPane.showMessageDialog(frame, e.getMessage() == null ? e.toString() : e.getMessage(), "Library error",
                JOptionPane.ERROR_MESSAGE);
    }

    private void run(CheckedAction action, Runnable refresh) {
        try {
            action.run();
            JOptionPane.showMessageDialog(frame, "Operation completed successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            refresh.run();
        } catch (Exception ex) {
            showError(ex);
        }
    }

    @FunctionalInterface
    private interface CheckedAction {
        void run() throws Exception;
    }
}
