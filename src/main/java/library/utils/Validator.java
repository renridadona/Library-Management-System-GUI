package main.java.library.utils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

import main.java.library.exceptions.LibraryException;

/**
 * Stateless input validation. Every method either returns the cleaned value
 * or throws a LibraryException with a user-friendly message.
 */
public final class Validator {

    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L} .'-]+");
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\+?\\d{8,15}");

    private Validator() {}

    // ---------- Generic helpers ----------

    public static String required(String field, String raw) throws LibraryException {
        if (raw == null || raw.isBlank())
            throw new LibraryException(field + " cannot be empty.");
        return raw.trim();
    }

    /** Non-empty text, limited length, and safe for the '|' delimited storage files. */
    public static String text(String field, String raw, int maxLength) throws LibraryException {
        String v = required(field, raw);
        if (v.length() > maxLength)
            throw new LibraryException(field + " must be at most " + maxLength + " characters.");
        if (v.indexOf('|') >= 0 || v.indexOf('\n') >= 0 || v.indexOf('\r') >= 0)
            throw new LibraryException(field + " cannot contain the '|' character or line breaks.");
        return v;
    }

    public static int parseInt(String field, String raw) throws LibraryException {
        String v = required(field, raw);
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            throw new LibraryException(field + " must be a whole number.", e);
        }
    }

    public static double parseDouble(String field, String raw) throws LibraryException {
        String v = required(field, raw);
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            throw new LibraryException(field + " must be a number.", e);
        }
    }

    public static LocalDate parseDate(String field, String raw) throws LibraryException {
        String v = required(field, raw);
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new LibraryException(field + " must be a valid date in YYYY-MM-DD format.", e);
        }
    }

    public static double positiveValue(String field, double value) throws LibraryException {
        if (value < 0.0) throw new LibraryException(field + " must be a positive value.");
        return value;
    }

    public static int positiveId(String field, int id) throws LibraryException {
        if (id < 0) throw new LibraryException(field + " must be a positive number.");
        return id;
    }

    public static int id(String field, String raw) throws LibraryException {
        int id = parseInt(field, raw);
        if (id <= 0) throw new LibraryException(field + " must be a positive number.");
        return id;
    }

    // ---------- Book rules ----------

    public static int bookYear(int year) throws LibraryException {
        int current = LocalDate.now().getYear();
        if (year < 1000 || year > current)
            throw new LibraryException("Year must be between 1000 and " + current + ".");
        return year;
    }

    // ---------- Person rules ----------

    public static String name(String raw) throws LibraryException {
        String v = text("Name", raw, 60);
        if (!NAME_PATTERN.matcher(v).matches())
            throw new LibraryException("Name can only contain letters, spaces, dots, hyphens and apostrophes.");
        return v;
    }

    public static String gender(String raw) throws LibraryException {
        String v = required("Gender", raw).toLowerCase();
        return switch (v) {
            case "male" -> "Male";
            case "female" -> "Female";
            case "other" -> "Other";
            default -> throw new LibraryException("Gender must be Male, Female or Other.");
        };
    }

    /** Returns the phone number with spaces/dashes removed. */
    public static String phone(String raw) throws LibraryException {
        String v = required("Phone", raw).replaceAll("[\\s-]", "");
        if (!PHONE_PATTERN.matcher(v).matches())
            throw new LibraryException("Phone must be 8-15 digits (optionally starting with +).");
        return v;
    }

    // ---------- Student rules ----------

    public static int studentAge(int age) throws LibraryException {
        return range("Student age", age, 5, 100);
    }

    public static int studentYear(int year) throws LibraryException {
        return range("Student year", year, 1, 6);
    }

    // ---------- Staff rules ----------

    public static int staffAge(int age) throws LibraryException {
        return range("Staff age", age, 18, 100);
    }

    public static LocalDate hiredDate(LocalDate date) throws LibraryException {
        if (date == null) throw new LibraryException("Hired date is required.");
        if (date.isAfter(LocalDate.now()))
            throw new LibraryException("Hired date cannot be in the future.");
        return date;
    }

    public static double salary(double salary) throws LibraryException {
        if (!Double.isFinite(salary) || salary <= 0)
            throw new LibraryException("Salary must be greater than 0.");
        return salary;
    }

    private static int range(String field, int value, int min, int max) throws LibraryException {
        if (value < min || value > max)
            throw new LibraryException(field + " must be between " + min + " and " + max + ".");
        return value;
    }
}