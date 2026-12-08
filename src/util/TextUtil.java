package util;

import exception.InvalidInputException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Small helper methods for text, used by every other class.
 *
 * Our txt files put one record on each line and separate fields with '|'.
 * If a user types '|' or presses Enter inside a description, the line would break,
 * so every field is "escaped" before saving and "unescaped" after loading:
 *   \  becomes  \\
 *   |  becomes  \p
 *   newline becomes \n
 */
public class TextUtil {

    /** Makes one field safe to save inside a '|' separated line. */
    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '|') {
                sb.append("\\p");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c != '\r') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Turns an escaped field back into the original text. */
    public static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char next = s.charAt(i + 1);
                if (next == 'p') {
                    sb.append('|');
                } else if (next == 'n') {
                    sb.append('\n');
                } else {
                    sb.append(next);           // covers "\\" -> "\"
                }
                i++;                           // skip the character we just used
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Builds one txt line: escapes every field and puts '|' between them. */
    public static String join(String... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                sb.append('|');
            }
            sb.append(escape(fields[i]));
        }
        return sb.toString();
    }

    /** Splits one txt line into its fields (the opposite of join). */
    public static String[] fields(String line) {
        String[] parts = line.split("\\|", -1);   // -1 keeps empty fields at the end
        for (int i = 0; i < parts.length; i++) {
            parts[i] = unescape(parts[i]);
        }
        return parts;
    }

    public static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** "Java, Python,,SQL" -> ["Java", "Python", "SQL"] (empty items removed). */
    public static String[] splitList(String csv) {
        if (isBlank(csv)) {
            return new String[0];
        }
        String[] raw = csv.split(",");
        int n = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].trim().isEmpty()) {
                n++;
            }
        }
        String[] result = new String[n];
        int k = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].trim().isEmpty()) {
                result[k] = raw[i].trim();
                k++;
            }
        }
        return result;
    }

    /** True if the text contains the part, ignoring capital letters. */
    public static boolean containsIgnoreCase(String text, String part) {
        if (text == null || part == null) {
            return false;
        }
        return text.toLowerCase().contains(part.toLowerCase());
    }

    /** True if the array has the item (ignoring upper/lower case). */
    public static boolean listContains(String[] list, String item) {
        for (int i = 0; i < list.length; i++) {
            if (list[i].equalsIgnoreCase(item.trim())) {
                return true;
            }
        }
        return false;
    }

    /** Simple email check: one '@', a '.' after it, no spaces. */
    public static boolean isValidEmail(String email) {
        if (isBlank(email) || email.indexOf(' ') >= 0) {
            return false;
        }
        int at = email.indexOf('@');
        if (at <= 0 || at != email.lastIndexOf('@')) {
            return false;
        }
        int dot = email.indexOf('.', at);
        return dot > at + 1 && dot < email.length() - 1;
    }

    /** True if the text has only letters and digits. */
    public static boolean isAlphanumeric(String s) {
        if (isBlank(s)) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            if (!Character.isLetterOrDigit(s.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /** Checks a required field and returns it trimmed. */
    public static String requireText(String label, String value, int maxLength) throws InvalidInputException {
        if (isBlank(value)) {
            throw new InvalidInputException(label + " is required.");
        }
        String v = value.trim();
        if (v.length() > maxLength) {
            throw new InvalidInputException(label + " must be at most " + maxLength + " characters.");
        }
        return v;
    }

    /** Like requireText, but an empty value is allowed (returns ""). */
    public static String optionalText(String label, String value, int maxLength) throws InvalidInputException {
        if (isBlank(value)) {
            return "";
        }
        return requireText(label, value, maxLength);
    }

    /** Reads a date written as YYYY-MM-DD. */
    public static LocalDate parseDate(String text) throws InvalidInputException {
        try {
            return LocalDate.parse(text.trim());
        } catch (DateTimeParseException | NullPointerException e) {
            throw new InvalidInputException("Date must be in the format YYYY-MM-DD, e.g. 2026-12-05.");
        }
    }

    /** Today as YYYY-MM-DD. */
    public static String today() {
        return LocalDate.now().toString();
    }

    /** Date and time now. */
    public static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    /** Cuts long text for one-line display. */
    public static String shorten(String s, int max) {
        if (s == null) {
            return "";
        }
        String oneLine = s.replace('\n', ' ');
        if (oneLine.length() <= max) {
            return oneLine;
        }
        return oneLine.substring(0, max) + "...";
    }
}
