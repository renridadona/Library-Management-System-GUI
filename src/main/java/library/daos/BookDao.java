package main.java.library.daos;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import main.java.library.interfaces.CrudService;
import main.java.library.models.catalogs.Book;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/** JDBC persistence for books. */
public class BookDao implements CrudService<Book> {

        private static final String SELECT_COLUMNS =
            "b.id, b.title, b.isbn, b.description, b.category_id, b.publication_year, b.author, "
                + "c.name AS category_name";
        private static final String FROM_JOINED = " FROM books b JOIN categories c ON c.id = b.category_id";

    @Override
    public Book findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " WHERE b.id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapBook(resultSet) : null;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find book with id " + id + ".", exception);
        }
    }

    @Override
    public List<Book> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED + " ORDER BY b.id";
        List<Book> books = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                books.add(mapBook(resultSet));
            }
            return books;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list books.", exception);
        }
    }

    /** Searches book titles and authors using a case-insensitive partial match. */
    public List<Book> findByNameOrAuthor(String query) {
        String sql = "SELECT " + SELECT_COLUMNS + FROM_JOINED
                + " WHERE b.title ILIKE ? OR b.author ILIKE ? ORDER BY b.title, b.id";
        List<Book> books = new ArrayList<>();
        String pattern = "%" + query.trim() + "%";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, pattern);
            statement.setString(2, pattern);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    books.add(mapBook(resultSet));
                }
            }
            return books;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to search books by title or author.", exception);
        }
    }

    @Override
    public boolean create(Book entity) {
        requireBook(entity);
        String sql = "INSERT INTO books (title, isbn, description, category_id, publication_year, author) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        int[] generatedId = {-1};

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, entity.getTitle());
                statement.setString(2, entity.getIsbn());
                statement.setString(3, entity.getDescription());
                statement.setInt(4, entity.getCategoryId());
                statement.setInt(5, entity.getPublicationYear());
                statement.setString(6, entity.getAuthor());

                if (statement.executeUpdate() != 1) {
                    return false;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("The database did not return the generated book id.");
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
    public boolean update(Book entity) {
        requireBook(entity);
        if (entity.getId() <= 0) {
            throw new IllegalArgumentException("A valid book id is required to update a book.");
        }

        String sql = "UPDATE books SET title = ?, isbn = ?, description = ?, category_id = ?, "
                + "publication_year = ?, author = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, entity.getTitle());
                statement.setString(2, entity.getIsbn());
                statement.setString(3, entity.getDescription());
                statement.setInt(4, entity.getCategoryId());
                statement.setInt(5, entity.getPublicationYear());
                statement.setString(6, entity.getAuthor());
                statement.setInt(7, entity.getId());
                return statement.executeUpdate() == 1;
            }
        });
    }
    
    @Override
    public boolean delete(int id) {
        String sql = "DELETE FROM books WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() == 1;
            }
        });
    }

    private Book mapBook(ResultSet resultSet) throws SQLException {
        Book book = new Book();
        book.setId(resultSet.getInt("id"));
        book.setTitle(resultSet.getString("title"));
        book.setIsbn(resultSet.getString("isbn"));
        book.setDescription(resultSet.getString("description"));
        book.setCategoryId(resultSet.getInt("category_id"));
        book.setCategoryName(resultSet.getString("category_name"));
        book.setPublicationYear(resultSet.getInt("publication_year"));
        book.setAuthor(resultSet.getString("author"));
        return book;
    }

    private void requireBook(Book book) {
        if (book == null) {
            throw new IllegalArgumentException("Book must not be null.");
        }
    }
}
