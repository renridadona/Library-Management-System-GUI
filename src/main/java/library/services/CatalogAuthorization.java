package main.java.library.services;

import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.UserDao;
import main.java.library.models.users.Role;
import main.java.library.models.users.User;

/** Shared write authorization for catalog use cases. */
final class CatalogAuthorization {

    private CatalogAuthorization() {}

    static void requireStaffOrAdmin(UserDao userDao, int actorUserId) throws LibraryException {
        if (actorUserId <= 0) {
            throw new LibraryException("An authenticated staff account is required.");
        }
        try {
            User actor = userDao.findById(actorUserId);
            if (actor == null || !actor.isActive()
                    || (actor.getRole() != Role.STAFF && actor.getRole() != Role.ADMIN)) {
                throw new LibraryException("Only active staff or administrators may change the catalog.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Catalog permissions could not be verified.", exception);
        }
    }
}
