package main.java.library.services;

import java.util.List;

import main.java.library.daos.JdbcCategoryDao;
import main.java.library.daos.JdbcUserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.CategoryDao;
import main.java.library.interfaces.UserDao;
import main.java.library.models.catalogs.Category;

/**
 * Category catalog use cases. Reads are open; mutations require active
 * staff/admin.
 */
public final class CategoryService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_DESCRIPTION_LENGTH = 10_000;

    private final CategoryDao categoryDao;
    private final UserDao userDao;

    public CategoryService() {
        this(new JdbcCategoryDao(), new JdbcUserDao());
    }

    public CategoryService(CategoryDao categoryDao, UserDao userDao) {
        if (categoryDao == null || userDao == null) {
            throw new IllegalArgumentException("CategoryDao and UserDao are required.");
        }
        this.categoryDao = categoryDao;
        this.userDao = userDao;
    }

    public List<Category> listAll() throws LibraryException {
        try {
            return categoryDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("Categories could not be listed.", exception);
        }
    }

    public Category findById(int categoryId) throws LibraryException {
        requireId(categoryId, "Category id");
        try {
            return categoryDao.findById(categoryId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Category could not be loaded.", exception);
        }
    }

    public List<Category> findByName(String name) throws LibraryException {
        String normalized = name == null ? "" : name.trim();
        if (normalized.isEmpty()) {
            throw new LibraryException("Category name is required.");
        }
        if (normalized.length() > MAX_NAME_LENGTH) {
            throw new LibraryException("Category name must be at most " + MAX_NAME_LENGTH + " characters.");
        }
        try {
            return categoryDao.findByName(normalized);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Categories could not be searched by name.", exception);
        }
    }

    public Category createCategory(int actorUserId, Category category) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        Category normalized = normalize(category, false);
        try {
            if (!categoryDao.create(normalized)) {
                throw new LibraryException("Category was not created.");
            }
            return normalized;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Category details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Category could not be created; its name may already be in use.", exception);
        }
    }

    public void updateCategory(int actorUserId, Category category) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        Category normalized = normalize(category, true);
        try {
            if (!categoryDao.update(normalized)) {
                throw new LibraryException("Category was not updated; it may no longer exist.");
            }
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Category details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Category could not be updated; its name may already be in use.", exception);
        }
    }

    /**
     * Deletes only when the database confirms that no books reference the category.
     */
    public void deleteCategory(int actorUserId, int categoryId) throws LibraryException {
        CatalogAuthorization.requireStaffOrAdmin(userDao, actorUserId);
        requireId(categoryId, "Category id");
        try {
            if (!categoryDao.delete(categoryId)) {
                throw new LibraryException("Category was not deleted; it may be missing or referenced by books.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Category could not be deleted; remove or reassign its books first.", exception);
        }
    }

    private Category normalize(Category category, boolean requireExistingId) throws LibraryException {
        if (category == null)
            throw new LibraryException("Category details are required.");
        if (requireExistingId)
            requireId(category.getId(), "Category id");

        String name = category.getName() == null ? "" : category.getName().trim();
        if (name.isEmpty())
            throw new LibraryException("Category name is required.");
        if (name.length() > MAX_NAME_LENGTH) {
            throw new LibraryException("Category name must be at most " + MAX_NAME_LENGTH + " characters.");
        }
        if (containsLineBreakOrNul(name)) {
            throw new LibraryException("Category name cannot contain line breaks or NUL characters.");
        }

        String description = category.getDescription();
        if (description != null) {
            description = description.trim();
            if (description.isEmpty())
                description = null;
            if (description != null && description.length() > MAX_DESCRIPTION_LENGTH) {
                throw new LibraryException("Category description must be at most "
                        + MAX_DESCRIPTION_LENGTH + " characters.");
            }
            if (description != null && description.indexOf('\0') >= 0) {
                throw new LibraryException("Category description cannot contain NUL characters.");
            }
        }

        Category normalized = new Category();
        normalized.setId(category.getId());
        normalized.setName(name);
        normalized.setDescription(description);
        return normalized;
    }

    private boolean containsLineBreakOrNul(String value) {
        return value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0 || value.indexOf('\0') >= 0;
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0)
            throw new LibraryException(label + " must be a positive number.");
    }
}
