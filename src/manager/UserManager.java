package manager;

import exception.ArrayFullException;
import exception.DuplicateAccountException;
import exception.InvalidInputException;
import exception.LoginFailedException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.Admin;
import model.Student;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Keeps every account in a plain User[] array with a separate counter.
 * Sign-up needs only email + password (+ OTP); the rest is filled in on the Profile page.
 * Login works with the email, the student ID (once added) or "admin". 3 wrong passwords lock the account.
 */
public class UserManager {
    private static final int MAX_USERS = 200;
    private static final int MAX_ATTEMPTS = 3;
    private static final int MAX_RETIRED = 500;

    private User[] users = new User[MAX_USERS];
    private int[] failedAttempts = new int[MAX_USERS];  // same index as users[]; saved in locks.txt
    private int userCount = 0;
    private int nextNumber = 1;                          // for U0001, U0002, ...
    private String[] retiredIds = new String[MAX_RETIRED]; // user IDs ever assigned, never reused
    private int retiredCount = 0;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {   // also creates the admin + retired-id file; save failure is logged, not fatal
        userCount = 0;
        nextNumber = 1;
        String[] lines = FileManager.readLines(FileManager.USERS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 13 || userCount == MAX_USERS) {
                continue;                               // skip a broken line
            }
            User u;
            if (f[0].equals("ADMIN")) {
                u = new Admin(f[1], f[3], f[4], f[5]);
            } else {
                u = new Student(f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9], f[10], f[11], f[12]);
            }
            users[userCount] = u;
            failedAttempts[userCount] = 0;
            userCount++;
            if (f[1].startsWith("U")) {
                try {
                    int n = Integer.parseInt(f[1].substring(1));
                    if (n >= nextNumber) {
                        nextNumber = n + 1;
                    }
                } catch (NumberFormatException e) {
                    // not a U-number: ignore
                }
            }
        }
        if (!hasAdmin()) {
            users[userCount] = new Admin("admin", "Campus Admin", "admin@campusly.test", "admin123");
            userCount++;
            try {
                save();
            } catch (exception.SaveFailedException e) {
                System.out.println("[UserManager] " + e.getMessage());
            }
        }
        lines = FileManager.readLines(FileManager.LOCKS_FILE);          // userId|wrong passwords
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            int idx = f.length == 2 && f[1].matches("\\d") ? indexOfId(f[0]) : -1;
            if (idx != -1) {
                failedAttempts[idx] = Integer.parseInt(f[1]);
            }
        }
        loadRetiredIds();
    }

    /** Reads retired_ids.txt: every user ID ever given out, so a deleted ID is never reused. */
    private void loadRetiredIds() {
        retiredCount = 0;
        String[] lines = FileManager.readLines(FileManager.RETIRED_IDS_FILE);
        for (int i = 0; i < lines.length && retiredCount < MAX_RETIRED; i++) {
            String id = lines[i].trim();
            if (!id.isEmpty()) {
                retiredIds[retiredCount] = id;
                retiredCount++;
            }
        }
        // remember the accounts that exist now too (they can never be given again)
        for (int i = 0; i < userCount && retiredCount < MAX_RETIRED; i++) {
            if (!isRetired(users[i].getId())) {
                retiredIds[retiredCount] = users[i].getId();
                retiredCount++;
            }
        }
        try {
            saveRetiredIds();
        } catch (exception.SaveFailedException e) {
            System.out.println("[UserManager] " + e.getMessage());
        }
    }

    private boolean isRetired(String id) {
        for (int i = 0; i < retiredCount; i++) {
            if (retiredIds[i].equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    /** The next free U-number that was never used before. */
    private int firstFreeNumber() {
        int n = nextNumber;
        while (isRetired(String.format("U%04d", n))) {
            n++;
        }
        return n;
    }

    private void saveRetiredIds() throws exception.SaveFailedException {
        FileManager.writeLines(FileManager.RETIRED_IDS_FILE, retiredIds, retiredCount);
    }

    /** Saves the accounts that have wrong passwords, so that a lock is kept after a restart. */
    private void saveLocks() throws exception.SaveFailedException {
        String[] lines = new String[userCount];
        int n = 0;
        for (int i = 0; i < userCount; i++) {
            if (failedAttempts[i] > 0) {
                lines[n] = TextUtil.join(users[i].getId(), String.valueOf(failedAttempts[i]));
                n++;
            }
        }
        FileManager.writeLines(FileManager.LOCKS_FILE, lines, n);
    }

    /** Writes every stored object back to its txt file. */
    public void save() throws exception.SaveFailedException {
        String[] lines = new String[userCount];
        for (int i = 0; i < userCount; i++) {
            lines[i] = users[i].toFileLine();       // polymorphism: role comes from the subclass
        }
        FileManager.writeLines(FileManager.USERS_FILE, lines, userCount);
    }

    /** True if an Admin account was loaded. */
    private boolean hasAdmin() {
        for (int i = 0; i < userCount; i++) {
            if (users[i] instanceof Admin) {
                return true;
            }
        }
        return false;
    }

    /** Position of a user ID, or -1. */
    private int indexOfId(String id) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Position of an email, or -1. */
    private int indexOfEmail(String email) {
        for (int i = 0; i < userCount; i++) {
            if (users[i].getEmail().equalsIgnoreCase(email.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Position of a student ID, or -1. */
    private int indexOfStudentId(String studentId) {
        for (int i = 0; i < userCount; i++) {
            if (!TextUtil.isBlank(users[i].getStudentId()) && users[i].getStudentId().equalsIgnoreCase(studentId.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Checks a new account BEFORE the OTP is sent. */
    public void validateNewAccount(String email, String password, String confirm)
            throws InvalidInputException, DuplicateAccountException, ArrayFullException {
        if (!TextUtil.isValidEmail(email)) {
            throw new InvalidInputException("Please enter a valid email, e.g. name@siswa.um.edu.my or name@gmail.com.");
        }
        if (password == null || password.length() < 6) {
            throw new InvalidInputException("Password must be at least 6 characters.");
        }
        if (!password.equals(confirm)) {
            throw new InvalidInputException("Passwords do not match.");
        }
        if (indexOfEmail(email) != -1) {
            throw new DuplicateAccountException("Email is already registered (one account per email).");
        }
        if (userCount == MAX_USERS) {
            throw new ArrayFullException("No more accounts can be created (max " + MAX_USERS + ").");
        }
    }

    /** Creates a Student account (call after the OTP was verified). */
    public Student register(String email, String password, String confirm)
            throws InvalidInputException, DuplicateAccountException, ArrayFullException,
            exception.SaveFailedException {
        validateNewAccount(email, password, confirm);
        nextNumber = firstFreeNumber();                  // skip any ID that was used before
        Student s = new Student(String.format("U%04d", nextNumber), email.trim(), password);
        nextNumber++;
        users[userCount] = s;
        failedAttempts[userCount] = 0;
        userCount++;
        if (retiredCount < MAX_RETIRED) {
            retiredIds[retiredCount] = s.getId();        // this ID is taken forever now
            retiredCount++;
        }
        saveRetiredIds();
        save();
        return s;
    }

    /** Login with email, student ID or user ID. */
    public User login(String login, String password) throws LoginFailedException {
        if (TextUtil.isBlank(login)) {
            throw new LoginFailedException("Please enter your email or student ID.");
        }
        int idx = indexOfEmail(login);
        if (idx == -1) {
            idx = indexOfStudentId(login);
        }
        if (idx == -1) {
            idx = indexOfId(login);
        }
        if (idx == -1) {
            throw new LoginFailedException("No account found for " + login.trim() + ".");
        }
        if (failedAttempts[idx] >= MAX_ATTEMPTS) {
            throw new LoginFailedException("This account is locked after 3 wrong passwords. Ask the Admin to unlock it.");
        }
        if (!users[idx].checkPassword(password)) {
            failedAttempts[idx]++;
            try {
                saveLocks();
            } catch (exception.SaveFailedException e) {
                System.out.println("[UserManager] " + e.getMessage());
            }
            int left = MAX_ATTEMPTS - failedAttempts[idx];
            if (left == 0) {
                throw new LoginFailedException("Wrong password. The account is now locked.");
            }
            throw new LoginFailedException("Wrong password. " + left + " attempt(s) left.");
        }
        if (failedAttempts[idx] > 0) {
            failedAttempts[idx] = 0;
            try {
                saveLocks();
            } catch (exception.SaveFailedException e) {
                System.out.println("[UserManager] " + e.getMessage());
            }
        }
        return users[idx];
    }

    /** The user with this ID, or NotFoundException. */
    public User findById(String id) throws NotFoundException {
        int idx = TextUtil.isBlank(id) ? -1 : indexOfId(id);
        if (idx == -1) {
            throw new NotFoundException("No user with ID " + id + ".");
        }
        return users[idx];
    }

    /**
     * Saves the Profile page. The student ID must be unique; name, student ID, skills
     * and availability may stay empty until the student wants to use the teammate finder.
     */
    public void updateProfile(User user, String studentId, String name, String university, String faculty,
                              String courseYear, String skills, String availability, String experience, String honours)
            throws InvalidInputException, DuplicateAccountException, exception.SaveFailedException {
        String sid = TextUtil.optionalText("Student ID", studentId, 15);
        if (!sid.isEmpty() && !TextUtil.isAlphanumeric(sid)) {
            throw new InvalidInputException("Student ID must be letters and digits only, e.g. 24001234.");
        }
        if (!sid.isEmpty()) {
            int other = indexOfStudentId(sid);
            if (other != -1 && users[other] != user) {
                throw new DuplicateAccountException("Student ID " + sid + " is already used by another account.");
            }
        }
        user.setProfile(sid,
            TextUtil.optionalText("Full name", name, 50),
            TextUtil.optionalText("University", university, 60),
            TextUtil.optionalText("Faculty", faculty, 60),
            TextUtil.optionalText("Course / year", courseYear, 60),
            TextUtil.optionalText("Skills", skills, 150),
            TextUtil.optionalText("Availability", availability, 60),
            TextUtil.optionalText("Experience", experience, 300),
            TextUtil.optionalText("Honours & awards", honours, 300));
        save();
    }

    /** Teammate features need a complete profile. */
    public static void requireCompleteProfile(User user) throws InvalidInputException {
        if (!user.isProfileComplete()) {
            throw new InvalidInputException("Complete your profile first \u2013 teammates need to see your name, student ID, skills and availability.");
        }
    }

    /** Changes the password after checking the old one. */
    public void changePassword(User user, String oldPassword, String newPassword) throws InvalidInputException, exception.SaveFailedException {
        if (!user.checkPassword(oldPassword)) {
            throw new InvalidInputException("Current password is wrong.");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new InvalidInputException("New password must be at least 6 characters.");
        }
        user.setPassword(newPassword);
        save();
    }

    // ---------- Admin only ----------

    /** Business rule: only the Admin may do this. */
    private void requireAdmin(User requester) throws UnauthorizedException {
        if (!(requester instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can do this.");
        }
    }

    public User[] getAllUsers(User requester) throws UnauthorizedException {
        requireAdmin(requester);
        User[] copy = new User[userCount];
        for (int i = 0; i < userCount; i++) {
            copy[i] = users[i];
        }
        return copy;
    }

    public boolean isLocked(User u) {
        int idx = indexOfId(u.getId());
        return idx != -1 && failedAttempts[idx] >= MAX_ATTEMPTS;
    }

    /** The Admin unlocks an account after 3 wrong passwords. */
    public void unlock(User requester, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(requester);
        int idx = indexOfId(id);
        if (idx == -1) {
            throw new NotFoundException("No user with ID " + id + ".");
        }
        failedAttempts[idx] = 0;
        saveLocks();
    }

    /** Deletes only the account (posts and other data stay, as decided).
     *  The user ID is retired in retired_ids.txt so it can never be given to a
     *  new account: old private data (calendar, courses...) can never leak. */
    public void deleteUser(User requester, String id)
            throws UnauthorizedException, NotFoundException, InvalidInputException,
            exception.SaveFailedException {
        requireAdmin(requester);
        int idx = indexOfId(id);
        if (idx == -1) {
            throw new NotFoundException("No user with ID " + id + ".");
        }
        if (users[idx] instanceof Admin) {
            throw new InvalidInputException("The Admin account cannot be deleted.");
        }
        String retired = users[idx].getId();
        for (int i = idx; i < userCount - 1; i++) {
            users[i] = users[i + 1];
            failedAttempts[i] = failedAttempts[i + 1];
        }
        users[userCount - 1] = null;
        userCount--;
        if (!isRetired(retired) && retiredCount < MAX_RETIRED) {
            retiredIds[retiredCount] = retired;
            retiredCount++;
        }
        saveRetiredIds();
        save();
        saveLocks();
    }

    /** Number of students or admins. */
    public int countByRole(String role) {
        int n = 0;
        for (int i = 0; i < userCount; i++) {
            if (users[i].getRole().equals(role)) {
                n++;
            }
        }
        return n;
    }

    public int getCount() {
        return userCount;
    }
}
