package main.java.library.services;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;
import main.java.library.daos.JdbcMemberDao;
import main.java.library.exceptions.LibraryException;
import main.java.library.interfaces.MemberDao;
import main.java.library.models.users.Member;
import main.java.library.models.users.MemberStatus;
import main.java.library.models.users.User;
import main.java.library.utils.PasswordHasher;

/** Member profile registration and profile-rule operations. */
public final class MemberService {

    private static final int MIN_PASSWORD_LENGTH = 12;
    private static final int MAX_TEXT_LENGTH = 254;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final MemberDao memberDao;
    private final PasswordHasher passwordHasher;

    public MemberService() {
        this(new JdbcMemberDao(), new PasswordHasher());
    }

    public MemberService(MemberDao memberDao, PasswordHasher passwordHasher) {
        if (memberDao == null || passwordHasher == null) {
            throw new IllegalArgumentException("MemberDao and PasswordHasher are required.");
        }
        this.memberDao = memberDao;
        this.passwordHasher = passwordHasher;
    }

    /** Atomically registers a MEMBER user and member profile. */
    public Member registerMember(int actorUserId, User account, char[] rawPassword)
            throws LibraryException {
        requireId(actorUserId, "Actor user id");
        validateAccount(account);
        validatePassword(rawPassword);

        String number = generateMembershipNumber();
        User normalized = copyWithoutPassword(account);
        try {
            normalized.setEmail(normalizeEmail(account.getEmail()));
            normalized.setPasswordHash(passwordHasher.hash(rawPassword));
            if (!memberDao.createByStaff(actorUserId, normalized, number,
                    MemberStatus.ACTIVE, 3)) {
                throw new LibraryException("Member registration was not applied; verify staff authorization.");
            }

            Member created = memberDao.findByUserId(normalized.getId());
            if (created == null) {
                throw new LibraryException("Member registration completed but the profile could not be loaded.");
            }
            created.setUser(copyWithoutPassword(created.getUser()));
            return created;
        } catch (IllegalArgumentException exception) {
            throw new LibraryException("Member registration contains invalid data.", exception);
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member registration could not be completed.", exception);
        } finally {
            Arrays.fill(rawPassword, '\0');
        }
    }

    public Member findById(int memberId) throws LibraryException {
        requireId(memberId, "Member id");
        try {
            Member member = memberDao.findById(memberId);
            if (member != null) member.setUser(copyWithoutPassword(member.getUser()));
            return member;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member could not be loaded.", exception);
        }
    }

    public Member findByUserId(int userId) throws LibraryException {
        requireId(userId, "User id");
        try {
            Member member = memberDao.findByUserId(userId);
            if (member != null) member.setUser(copyWithoutPassword(member.getUser()));
            return member;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member could not be loaded.", exception);
        }
    }

    public java.util.List<Member> listAll() throws LibraryException {
        try {
            java.util.List<Member> members = memberDao.listAll();
            for (Member member : members) {
                if (member.getUser() != null) member.setUser(copyWithoutPassword(member.getUser()));
            }
            return members;
        } catch (IllegalStateException exception) {
            throw new LibraryException("Members could not be listed.", exception);
        }
    }

    /** Suspends/reactivates a member and optionally changes its active-loan limit. */
    public void updateMemberByStaff(int actorUserId, int memberId, MemberStatus status,
                                    int maxActiveLoans) throws LibraryException {
        updateMemberByStaff(actorUserId, memberId, status, maxActiveLoans, null);
    }

    public void updateMemberByStaff(int actorUserId, int memberId, MemberStatus status,
                                    int maxActiveLoans, LocalDateTime joinedAt) throws LibraryException {
        requireId(actorUserId, "Actor user id");
        requireId(memberId, "Member id");
        if (status == null) throw new LibraryException("Member status is required.");
        if (maxActiveLoans < 0) throw new LibraryException("Maximum active loans must not be negative.");
        if (joinedAt != null && joinedAt.isAfter(LocalDateTime.now())) {
            throw new LibraryException("Joined date cannot be in the future.");
        }
        try {
            if (!memberDao.updateByStaff(actorUserId, memberId, status, maxActiveLoans, joinedAt)) {
                throw new LibraryException("Member update was not applied; check staff authorization and member state.");
            }
        } catch (IllegalStateException exception) {
            throw new LibraryException("Member could not be updated.", exception);
        }
    }

    private void validateAccount(User account) throws LibraryException {
        if (account == null) throw new LibraryException("Account details are required.");
        requiredText("First name", account.getFirstName(), 100);
        requiredText("Last name", account.getLastName(), 100);
        normalizeEmail(account.getEmail());
        if (account.getPhone() != null && account.getPhone().trim().length() > 30) {
            throw new LibraryException("Phone must be at most 30 characters.");
        }
    }

    private void validatePassword(char[] password) throws LibraryException {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new LibraryException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }
        if (password.length > 1024) throw new LibraryException("Password must not exceed 1024 characters.");
    }

    private String normalizeEmail(String email) throws LibraryException {
        String value = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty() || value.length() > MAX_TEXT_LENGTH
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

    private String generateMembershipNumber() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        StringBuilder value = new StringBuilder("MEM-");
        for (byte item : bytes) value.append(String.format("%02X", item & 0xff));
        return value.toString();
    }

    private User copyWithoutPassword(User source) {
        if (source == null) return null;
        User copy = new User();
        copy.setId(source.getId());
        copy.setFirstName(source.getFirstName());
        copy.setLastName(source.getLastName());
        copy.setRole(source.getRole());
        copy.setEmail(source.getEmail());
        copy.setGender(source.getGender());
        copy.setPhone(source.getPhone());
        copy.setActive(source.isActive());
        return copy;
    }
}
