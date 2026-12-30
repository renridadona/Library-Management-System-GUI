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
import main.java.library.models.catalogs.Category;
import main.java.library.utils.DatabaseConnection;
import main.java.library.utils.DatabaseHelper;

/**
 * JDBC persistence for categories.
 *
 * <p>
 * Expects a {@code categories} table with {@code id}, {@code name}, and
 * {@code description} columns. The database is expected to generate {@code id}.
 * </p>
 */
public class CategoryDao implements CrudService<Category> {

    private static final String SELECT_COLUMNS = "id, name, description";

    @Override
    public Category findById(int id) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM categories WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);

            Category category;
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                category = mapCategory(resultSet);
            }
            category.setBooks(findBooksByCategoryId(connection, id));
            return category;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to find category with id " + id + ".", exception);
        }
    }

    /** Finds categories whose names contain the query, ignoring letter case. */
    public List<Category> findByName(String name) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM categories WHERE LOWER(name) LIKE LOWER(?) ORDER BY id";
        List<Category> categories = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "%" + name.trim() + "%");
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    categories.add(mapCategory(resultSet));
                }
            }
            return categories;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to search categories by name.", exception);
        }
    }

    @Override
    public List<Category> listAll() {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM categories ORDER BY id";
        List<Category> categories = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql);
                ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                categories.add(mapCategory(resultSet));
            }
            return categories;
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to list categories.", exception);
        }
    }

    @Override
    public boolean create(Category entity) {
        String sql = "INSERT INTO categories (name, description) VALUES (?, ?)";
        int[] generatedId = { -1 };

        boolean created = DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setString(1, entity.getName());
                statement.setString(2, entity.getDescription());

                if (statement.executeUpdate() != 1) {
                    return false;
                }

                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        generatedId[0] = keys.getInt(1);
                    }
                }
                return true;
            }
        });

        if (created && generatedId[0] >= 0) {
            entity.setId(generatedId[0]);
        }
        return created;
    }

    @Override
    public boolean update(Category entity) {
        String sql = "UPDATE categories SET name = ?, description = ? WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, entity.getName());
                statement.setString(2, entity.getDescription());
                statement.setInt(3, entity.getId());
                return statement.executeUpdate() > 0;
            }
        });
    }

    @Override
    public boolean delete(int id) {
        String sql = "DELETE FROM categories WHERE id = ?";

        return DatabaseHelper.inTransaction(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, id);
                return statement.executeUpdate() > 0;
            }
        });
    }

    private Category mapCategory(ResultSet resultSet) throws SQLException {
        Category category = new Category();
        category.setId(resultSet.getInt("id"));
        category.setName(resultSet.getString("name"));
        category.setDescription(resultSet.getString("description"));
        return category;
    }

    private List<Book> findBooksByCategoryId(Connection connection, int categoryId) throws SQLException {
        String sql = "SELECT id, title, isbn, description, category_id, publication_year, author "
                + "FROM books WHERE category_id = ? ORDER BY id";
        List<Book> books = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, categoryId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Book book = new Book();
                    book.setId(resultSet.getInt("id"));
                    book.setTitle(resultSet.getString("title"));
                    book.setIsbn(resultSet.getString("isbn"));
                    book.setDescription(resultSet.getString("description"));
                    book.setCategoryId(resultSet.getInt("category_id"));
                    book.setPublicationYear(resultSet.getInt("publication_year"));
                    book.setAuthor(resultSet.getString("author"));
                    books.add(book);
                }
            }
        }
        return books;
    }
}
