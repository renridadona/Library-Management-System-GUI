package main.java.library.services;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;

import main.java.library.daos.JdbcStaffDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.StaffDao;
import main.java.library.models.users.Role;
import main.java.library.models.users.Staff;
import main.java.library.models.users.User;
import main.java.library.utils.PasswordHasher;

/** Staff profile provisioning and profile-rule operations. */
public final class StaffService {

    private static final int MIN_PASSWORD_LENGTH = 12;

    private final StaffDao staffDao;
    private final PasswordHasher passwordHasher;

    public StaffService() {
        this(new JdbcStaffDao(), new PasswordHasher());
    }

    public StaffService(StaffDao staffDao, PasswordHasher passwordHasher) {
        if (staffDao == null || passwordHasher == null) {
            throw new IllegalArgumentException("StaffDao and PasswordHasher are required.");
        }
        this.staffDao = staffDao;
        this.passwordHasher = passwordHasher;
    }

    /** Atomically creates a STAFF account and profile. */
    public Staff registerStaff(int actorUserId, User account, char[] rawPassword, Staff profile)
            throws LibraryException {
        requireId(actorUserId, "Actor user id");
        prepareProvisioning(account, rawPassword, profile);
        User normalized = copyWithoutPassword(account);
        try {
            normalized.setEmail(normalizeEmail(account.getEmail()));
            normalized.setPasswordHash(passwordHasher.hash(rawPassword));
            if (!staffDao.createStaffByAdmin(actorUserId, normalized, profile)) {
                throw new LibraryException("Staff provisioning was not applied; verify active administrator authorization.");
            }
            return staffDao.findByUserId(normalized.getId());
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Staff provisioning contains invalid data.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff provisioning could not be completed.", exception);
        } finally {
            Arrays.fill(rawPassword, '\0');
        }
    }

    /** Atomically creates a STAFF account/profile and promotes it to ADMIN. */
    public Staff provisionAdmin(int actorUserId, User account, char[] rawPassword, Staff profile)
            throws LibraryException {
        requireId(actorUserId, "Actor user id");
        prepareProvisioning(account, rawPassword, profile);
        User normalized = copyWithoutPassword(account);
        try {
            normalized.setEmail(normalizeEmail(account.getEmail()));
            normalized.setPasswordHash(passwordHasher.hash(rawPassword));
            if (!staffDao.createAdminByAdmin(actorUserId, normalized, profile)) {
                throw new LibraryException("Admin provisioning was not applied; verify active administrator authorization.");
            }
            return staffDao.findByUserId(normalized.getId());
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Admin provisioning contains invalid data.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Admin provisioning could not be completed.", exception);
        } finally {
            Arrays.fill(rawPassword, '\0');
        }
    }

    /** Creates the first administrator only when no user accounts exist. */
    public Staff bootstrapFirstAdmin(User account, char[] rawPassword, Staff profile)
            throws LibraryException {
        prepareProvisioning(account, rawPassword, profile);
        User normalized = copyWithoutPassword(account);
        try {
            normalized.setEmail(normalizeEmail(account.getEmail()));
            normalized.setPasswordHash(passwordHasher.hash(rawPassword));
            if (!staffDao.bootstrapFirstAdmin(normalized, profile)) {
                throw new LibraryException("First-admin bootstrap was refused because an account already exists.");
            }
            return staffDao.findByUserId(normalized.getId());
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Administrator bootstrap details are invalid.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("The first administrator could not be provisioned.", exception);
        } finally {
            Arrays.fill(rawPassword, '\0');
        }
    }

    public Staff findById(int staffId) throws LibraryException {
        requireId(staffId, "Staff id");
        try {
            Staff staff = staffDao.findById(staffId);
            if (staff != null) staff.setUser(copyWithoutPassword(staff.getUser()));
            return staff;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff profile could not be loaded.", exception);
        }
    }

    public Staff findByUserId(int userId) throws LibraryException {
        requireId(userId, "User id");
        try {
            Staff staff = staffDao.findByUserId(userId);
            if (staff != null) staff.setUser(copyWithoutPassword(staff.getUser()));
            return staff;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff profile could not be loaded.", exception);
        }
    }

    public java.util.List<Staff> listAll() throws LibraryException {
        try {
            java.util.List<Staff> staffMembers = staffDao.listAll();
            for (Staff staff : staffMembers) {
                if (staff.getUser() != null) staff.setUser(copyWithoutPassword(staff.getUser()));
            }
            return staffMembers;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff profiles could not be listed.", exception);
        }
    }

    public void updateStaffByAdmin(int actorUserId, Staff profile) throws LibraryException {
        requireId(actorUserId, "Actor user id");
        if (profile == null) throw new LibraryException("Staff profile is required.");
        requireId(profile.getId(), "Staff id");
        requireId(profile.getUserId(), "User id");
        if (profile.getMaxActiveLoans() < 0) {
            throw new LibraryException("Maximum active loans must not be negative.");
        }
        if (profile.getSalary() != null && profile.getSalary().signum() < 0) {
            throw new LibraryException("Salary must not be negative.");
        }
        if (profile.getHiredAt() != null && profile.getHiredAt().isAfter(LocalDateTime.now())) {
            throw new LibraryException("Hired date cannot be in the future.");
        }
        try {
            if (!staffDao.updateByAdmin(actorUserId, profile)) {
                throw new LibraryException("Staff update was not applied; verify administrator authorization and profile state.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff profile could not be updated.", exception);
        }
    }

    public void promoteToAdmin(int actorUserId, int staffUserId) throws LibraryException {
        requireId(actorUserId, "Actor user id");
        requireId(staffUserId, "Staff user id");
        try {
            if (!staffDao.promoteToAdminByAdmin(actorUserId, staffUserId)) {
                throw new LibraryException("Promotion was not applied; verify the target is an active STAFF account with a profile.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Staff account could not be promoted.", exception);
        }
    }

    public void demoteAdmin(int actorUserId, int adminUserId) throws LibraryException {
        requireId(actorUserId, "Actor user id");
        requireId(adminUserId, "Admin user id");
        try {
            if (!staffDao.demoteAdminByAdmin(actorUserId, adminUserId)) {
                throw new LibraryException("Demotion was not applied; verify authorization and protect the last active administrator.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Admin account could not be demoted.", exception);
        }
    }

    private void prepareProvisioning(User account, char[] rawPassword, Staff profile)
            throws LibraryException {
        if (account == null) throw new LibraryException("Account details are required.");
        if (profile == null) throw new LibraryException("Staff profile is required.");
        requiredText("First name", account.getFirstName(), 100);
        requiredText("Last name", account.getLastName(), 100);
        normalizeEmail(account.getEmail());
        if (account.getPhone() != null && account.getPhone().trim().length() > 30) {
            throw new LibraryException("Phone must be at most 30 characters.");
        }
        if (rawPassword == null || rawPassword.length < MIN_PASSWORD_LENGTH) {
            throw new LibraryException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (rawPassword.length > 1024) throw new LibraryException("Password must not exceed 1024 characters.");
        if (profile.getMaxActiveLoans() < 0) {
            throw new LibraryException("Maximum active loans must not be negative.");
        }
        if (profile.getSalary() != null && profile.getSalary().signum() < 0) {
            throw new LibraryException("Salary must not be negative.");
        }
        if (profile.getHiredAt() != null && profile.getHiredAt().isAfter(LocalDateTime.now())) {
            throw new LibraryException("Hired date cannot be in the future.");
        }
    }

    private String normalizeEmail(String email) throws LibraryException {
        String value = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > 254
                || value.indexOf('@') <= 0 || value.indexOf('@') != value.lastIndexOf('@')
                || value.endsWith("@") || value.chars().anyMatch(Character::isWhitespace)) {
            throw new LibraryException("A valid email address is required (maximum 254 characters).");
        }
        return value;
    }

    private void requiredText(String field, String value, int maxLength) throws LibraryException {
        if (value == null || value.isBlank()) throw new LibraryException(field + " is required.");
        if (value.trim().length() > maxLength) {
            throw new LibraryException(field + " must be at most " + maxLength + " characters.");
        }
    }

    private void requireId(int id, String field) throws LibraryException {
        if (id <= 0) throw new LibraryException(field + " must be a positive number.");
    }

    private User copyWithoutPassword(User source) {
        if (source == null) return null;
        User copy = new User();
        copy.setId(source.getId());
        copy.setFirstName(source.getFirstName().trim());
        copy.setLastName(source.getLastName().trim());
        copy.setRole(source.getRole() == null ? Role.STAFF : source.getRole());
        copy.setEmail(source.getEmail());
        copy.setGender(source.getGender());
        copy.setPhone(source.getPhone());
        copy.setActive(source.isActive());
        return copy;
    }
}
