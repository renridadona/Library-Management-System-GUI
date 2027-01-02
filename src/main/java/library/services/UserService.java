package main.java.library.services;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import main.java.library.daos.JdbcUserDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.UserDao;
import main.java.library.models.users.User;
import main.java.library.utils.PasswordHasher;

/**
 * User-account use cases. Password hashes are kept inside this service and the
 * DAO.
 */
public final class UserService {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_PASSWORD_LENGTH = 1_024;

    private final UserDao userDao;
    private final PasswordHasher passwordHasher;

    public UserService() {
        this(new JdbcUserDao(), new PasswordHasher());
    }

    public UserService(UserDao userDao, PasswordHasher passwordHasher) {
        if (userDao == null || passwordHasher == null) {
            throw new IllegalArgumentException("UserDao and PasswordHasher are required.");
        }
        this.userDao = userDao;
        this.passwordHasher = passwordHasher;
    }

    /**
     * Authenticates a user; returns a hash-free User or throws a generic credential
     * error.
     */
    public User authenticate(String email, char[] rawPassword) throws LibraryException {
        try {
            String normalizedEmail = normalizeLoginEmail(email);
            if (normalizedEmail.isEmpty() || rawPassword == null) {
                throw invalidCredentials();
            }

            User authenticationUser = userDao.findByEmailForAuthentication(normalizedEmail);
            if (authenticationUser == null) {
                throw invalidCredentials();
            }

            String encodedHash = authenticationUser.getPasswordHash();
            boolean passwordMatches = passwordHasher.verify(rawPassword, encodedHash);
            boolean active = authenticationUser.isActive();
            User safeUser = withoutPasswordHash(authenticationUser);
            authenticationUser.setPasswordHash(null);
            if (!passwordMatches || !active) {
                throw invalidCredentials();
            }
            return safeUser;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Authentication could not be completed.", exception);
        } finally {
            clear(rawPassword);
        }
    }

    /**
     * Looks up a hash-free account by id; use the authenticated user's id for
     * self-service reads.
     */
    public User findAccountById(int userId) throws LibraryException {
        requireId(userId, "User id");
        try {
            return userDao.findById(userId);
        } catch (IllegalStateException exception) {
            throw new LibraryException("The account could not be loaded.", exception);
        }
    }

    /**
     * Lists all accounts; only an active staff or admin may call this operation.
     */
    public List<User> listAll() throws LibraryException {
        try {
            return userDao.listAll();
        } catch (IllegalStateException exception) {
            throw new LibraryException("The accounts could not be loaded.", exception);
        }
    }

    /**
     * Updates another account; only an active administrator may call this
     * operation.
     */
    public void updateAccountByAdmin(int adminUserId, User account) throws LibraryException {
        requireId(adminUserId, "Administrator id");
        User normalized = validateAndNormalizeAccount(account);
        if (adminUserId == normalized.getId()) {
            throw new LibraryException("Administrators cannot update their own account through this operation.");
        }
        try {
            if (!userDao.updateByAdmin(adminUserId, normalized)) {
                throw new LibraryException(
                        "Account update was not applied; check authorization, account state, and profile role rules.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("The account could not be updated.", exception);
        }
    }

    /** A member may update their own name, email, gender, and phone only. */
    public void updateOwnMemberProfile(int memberUserId, User profile) throws LibraryException {
        requireId(memberUserId, "Member user id");
        User normalized = normalizeProfile(memberUserId, profile);
        try {
            if (!userDao.updateOwnMemberProfile(normalized)) {
                throw new LibraryException(
                        "Profile update was not applied; only an active member may edit their own profile.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member profile could not be updated; the email may already be in use.",
                    exception);
        }
    }

    /**
     * Active staff or admins may update a member's name, email, gender, and phone.
     */
    public void updateMemberProfileByStaff(int staffUserId, int memberUserId, User profile)
            throws LibraryException {
        requireId(staffUserId, "Staff user id");
        requireId(memberUserId, "Member user id");
        User normalized = normalizeProfile(memberUserId, profile);
        try {
            if (!userDao.updateMemberProfileByStaff(staffUserId, memberUserId, normalized)) {
                throw new LibraryException("Profile update was not applied; verify staff access and member account.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member profile could not be updated; the email may already be in use.",
                    exception);
        }
    }

    /**
     * An active admin may update personal fields on any account, including their
     * own.
     */
    public void updateProfileByAdmin(int adminUserId, int targetUserId, User profile) throws LibraryException {
        requireId(adminUserId, "Administrator id");
        requireId(targetUserId, "Target user id");
        User normalized = normalizeProfile(targetUserId, profile);
        try {
            if (!userDao.updateProfileByAdmin(adminUserId, targetUserId, normalized)) {
                throw new LibraryException(
                        "Profile update was not applied; verify administrator access and target account.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("User profile could not be updated; the email may already be in use.",
                    exception);
        }
    }

    /**
     * Switches another account between active and inactive; only an active
     * administrator may call this operation.
     */
    public void setActiveStatusByAdmin(int adminUserId, int targetUserId) throws LibraryException {
        requireId(adminUserId, "Administrator id");
        requireId(targetUserId, "User id");
        if (adminUserId == targetUserId) {
            throw new LibraryException("Administrators cannot change their own active status through this operation.");
        }
        try {
            if (!userDao.setActiveStatusByAdmin(adminUserId, targetUserId)) {
                throw new LibraryException(
                        "Account active status was not changed; check authorization and account state.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("The account active status could not be changed.", exception);
        }
    }

    /**
     * Changes the authenticated user's password after verifying the current
     * password.
     */
    public void changeOwnPassword(int authenticatedUserId, char[] currentPassword, char[] newPassword)
            throws LibraryException {
        try {
            requireId(authenticatedUserId, "User id");
            validateNewPassword(newPassword);

            User authenticationUser = userDao.findByIdForAuthentication(authenticatedUserId);
            if (authenticationUser == null || !authenticationUser.isActive()
                    || !passwordHasher.verify(currentPassword, authenticationUser.getPasswordHash())) {
                throw new LibraryException("The current password is incorrect or the account is unavailable.");
            }

            String verifiedHash = authenticationUser.getPasswordHash();
            String newHash = passwordHasher.hash(newPassword);
            try {
                if (!userDao.changeOwnPassword(authenticatedUserId, verifiedHash, newHash)) {
                    throw new LibraryException(
                            "Password change was not applied; the password may have changed concurrently.");
                }
            } finally {
                authenticationUser.setPasswordHash(null);
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("The password could not be changed.", exception);
        } finally {
            clear(currentPassword);
            clear(newPassword);
        }
    }

    /**
     * Resets any user's password; the DAO verifies that the actor is an active
     * administrator.
     */
    public void resetUserPasswordByAdmin(int adminUserId, int userId, char[] newPassword)
            throws LibraryException {
        try {
            requireId(adminUserId, "Administrator id");
            requireId(userId, "User id");
            validateNewPassword(newPassword);

            String newHash = passwordHasher.hash(newPassword);
            if (!userDao.resetUserPassword(adminUserId, userId, newHash)) {
                throw new LibraryException(
                        "Password reset was not applied; verify administrator access and target account.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("The password reset could not be completed.", exception);
        } finally {
            clear(newPassword);
        }
    }

    private User validateAndNormalizeAccount(User account) throws LibraryException {
        if (account == null) {
            throw new LibraryException("Account details are required.");
        }
        requireId(account.getId(), "User id");
        User normalized = withoutPasswordHash(account);
        normalized.setFirstName(requiredField("First name", account.getFirstName(), 100));
        normalized.setLastName(requiredField("Last name", account.getLastName(), 100));
        normalized.setEmail(normalizeAccountEmail(account.getEmail()));
        if (account.getPhone() != null && !account.getPhone().isBlank()) {
            normalized.setPhone(account.getPhone().trim());
            if (normalized.getPhone().length() > 30) {
                throw new LibraryException("Phone must be at most 30 characters.");
            }
        } else {
            normalized.setPhone(null);
        }
        if (account.getRole() == null) {
            throw new LibraryException("Role is required.");
        }
        return normalized;
    }

    private User normalizeProfile(int targetUserId, User profile) throws LibraryException {
        if (profile == null)
            throw new LibraryException("Profile details are required.");
        User normalized = new User();
        normalized.setId(targetUserId);
        normalized.setFirstName(requiredField("First name", profile.getFirstName(), 100));
        normalized.setLastName(requiredField("Last name", profile.getLastName(), 100));
        normalized.setEmail(normalizeAccountEmail(profile.getEmail()));
        if (profile.getPhone() != null && !profile.getPhone().isBlank()) {
            normalized.setPhone(profile.getPhone().trim());
            if (normalized.getPhone().length() > 30) {
                throw new LibraryException("Phone must be at most 30 characters.");
            }
        } else {
            normalized.setPhone(null);
        }
        normalized.setGender(profile.getGender());
        return normalized;
    }

    private String normalizeAccountEmail(String email) throws LibraryException {
        String normalized = normalizeLoginEmail(email);
        if (normalized.isEmpty() || normalized.length() > 254
                || normalized.indexOf('@') <= 0 || normalized.indexOf('@') != normalized.lastIndexOf('@')
                || normalized.endsWith("@") || normalized.chars().anyMatch(Character::isWhitespace)) {
            throw new LibraryException("A valid email address is required (maximum 254 characters).");
        }
        return normalized;
    }

    private String normalizeLoginEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String requiredField(String field, String value, int maxLength) throws LibraryException {
        if (value == null || value.isBlank()) {
            throw new LibraryException(field + " is required.");
        }
        String cleaned = value.trim();
        if (cleaned.length() > maxLength) {
            throw new LibraryException(field + " must be at most " + maxLength + " characters.");
        }
        return cleaned;
    }

    private void validateNewPassword(char[] password) throws LibraryException {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new LibraryException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (password.length > MAX_PASSWORD_LENGTH) {
            throw new LibraryException("Password must not exceed " + MAX_PASSWORD_LENGTH + " characters.");
        }
    }

    private void requireId(int id, String label) throws LibraryException {
        if (id <= 0) {
            throw new LibraryException(label + " must be a positive number.");
        }
    }

    private LibraryException invalidCredentials() {
        return new LibraryException("Invalid email or password.");
    }

    private User withoutPasswordHash(User source) {
        User safe = new User();
        safe.setId(source.getId());
        safe.setFirstName(source.getFirstName());
        safe.setLastName(source.getLastName());
        safe.setRole(source.getRole());
        safe.setEmail(source.getEmail());
        safe.setGender(source.getGender());
        safe.setPhone(source.getPhone());
        safe.setActive(source.isActive());
        return safe;
    }

    private void clear(char[] password) {
        if (password != null) {
            Arrays.fill(password, '\0');
        }
    }
}