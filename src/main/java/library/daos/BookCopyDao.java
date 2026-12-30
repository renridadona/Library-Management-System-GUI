package main.java.library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import main.java.library.interfaces.CrudService;
import main.java.library.models.catalogs.BookCopy;
import main.java.library.models.catalogs.CopyStatus;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/** JDBC persistence for physical book copies. */
public class BookCopyDao implements CrudService<BookCopy> {

    private static final String SELECT_COLUMNS = "c.id, c.book_id, c.barcode, c.status, b.title, "
            + "EXISTS (SELECT 1 FROM loans l WHERE l.book_copy_id = c.id AND l.returned_at IS NULL) "
            + "AS has_active_loan";

    private static final String FROM_JOINED = " FROM book_copies c JOIN books b ON b.id = c.book_id";

    @Override
    public BookCopy findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE c.id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapBookCopy(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find book copy with id " + id + ".", exception);
        }
    }

    @Override
    public List<BookCopy> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " ORDER BY c.id";
        List<BookCopy> copies = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                copies.add(mapBookCopy(resultSet));
            }
            return copies;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list book copies.", exception);
        }
    }

    /** Lists all copies belonging to a book, ordered by copy id. */
    public List<BookCopy> listByBookId(int bookId) {
        if (bookId <= 0) {
            throw new IllegalArgumentException("A valid book id is required.");
        }
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE c.book_id = ? ORDER BY c.id";
        List<BookCopy> copies = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, bookId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    copies.add(mapBookCopy(resultSet));
                }
            }
            return copies;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list copies for book " + bookId + ".", exception);
        }
    }

    @Override
    public boolean create(BookCopy entity) {
        requireBookCopy(entity);
        String sql = "INSERT INTO book_copies (book_id, barcode, status) VALUES (?, ?, ?)";
        int[] generatedId = { -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, entity.getBookId());
                statement.setString(2, entity.getBarcode());
                statement.setString(3, entity.getStatus().name());

                if (statement.executeUpdate() != 1) {
                    return false;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated book copy id.");
                    }
                    generatedId[0] = keys.getInt(1);
                }
                return true;
            }
        });

        if (created) {
            entity.setId(generatedId[0]);
        }
        return created;
    }

    @Override
    public boolean update(BookCopy entity) {
        requireBookCopy(entity);
        if (entity.getId() <= 0) {
            throw new IllegalArgumentException("A valid book copy id is required to update a book copy.");
        }

        String sql = "UPDATE book_copies SET book_id = ?, barcode = ?, status = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, entity.getBookId());
                statement.setString(2, entity.getBarcode());
                statement.setString(3, entity.getStatus().name());
                statement.setInt(4, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    /**
     * Updates barcode/status only when status is unchanged since read and no loan
     * is active.
     */
    public boolean updateIfNotOnLoan(BookCopy entity, CopyStatus expectedStatus) {
        requireBookCopy(entity);
        if (entity.getId() <= 0) {
            throw new IllegalArgumentException("A valid book copy id is required to update a book copy.");
        }
        if (expectedStatus == null) {
            throw new IllegalArgumentException("Expected book copy status must not be null.");
        }

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement lock = connection.prepareStatement(
                    "SELECT status FROM book_copies WHERE id = ? FOR UPDATE")) {
                lock.setInt(1, entity.getId());
                try (ResultSet resultSet = lock.executeQuery()) {
                    if (!resultSet.next()
                            || !expectedStatus.name().equals(resultSet.getString("status")))
                        return false;
                }
            }

            try (PreparedStatement activeLoan = connection.prepareStatement(
                    "SELECT 1 FROM loans WHERE book_copy_id = ? AND returned_at IS NULL")) {
                activeLoan.setInt(1, entity.getId());
                try (ResultSet resultSet = activeLoan.executeQuery()) {
                    if (resultSet.next())
                        return false;
                }
            }

            String sql = "UPDATE book_copies SET barcode = ?, status = ? WHERE id = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, entity.getBarcode());
                statement.setString(2, entity.getStatus().name());
                statement.setInt(3, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }

    @Override
    public boolean delete(int id) {
        String sql = "DELETE FROM book_copies WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private BookCopy mapBookCopy(ResultSet resultSet) throws SQLException {
        BookCopy bookCopy = new BookCopy();
        bookCopy.setId(resultSet.getInt("id"));
        bookCopy.setBookId(resultSet.getInt("book_id"));
        bookCopy.setBarcode(resultSet.getString("barcode"));
        bookCopy.setStatus(CopyStatus.valueOf(resultSet.getString("status")));
        bookCopy.setTitle(resultSet.getString("title"));
        bookCopy.setHasActiveLoan(resultSet.getBoolean("has_active_loan"));
        return bookCopy;
    }

    private void requireBookCopy(BookCopy bookCopy) {
        if (bookCopy == null) {
            throw new IllegalArgumentException("Book copy must not be null.");
        }
        if (bookCopy.getBookId() <= 0) {
            throw new IllegalArgumentException("A valid book id is required for a book copy.");
        }
        if (bookCopy.getStatus() == null) {
            throw new IllegalArgumentException("Book copy status must not be null.");
        }
    }
}
