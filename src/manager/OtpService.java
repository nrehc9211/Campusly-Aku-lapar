package manager;

import exception.InvalidInputException;
import java.util.Random;
import util.FileManager;
import util.TextUtil;

/**
 * SIMULATED email verification for "Create account".
 * A real email is NOT sent. The 6-digit code is written to
 * output/otp_outbox.txt (our fake "inbox") and also returned so the screen
 * can show it during the demo. Codes expire after 5 minutes.
 *
 * Pending codes are kept in parallel arrays: emails[i], codes[i], expiresAt[i].
 */
public class OtpService {
    private static final int MAX_PENDING = 50;
    private static final long VALID_MILLIS = 5 * 60 * 1000;   // 5 minutes

    private String[] emails = new String[MAX_PENDING];
    private String[] codes = new String[MAX_PENDING];
    private long[] expiresAt = new long[MAX_PENDING];
    private int count = 0;
    private Random random = new Random();

    /** Makes a new code for this email, "sends" it, and returns it. */
    public String sendCode(String email)
            throws exception.SaveFailedException {
        removeEmail(email);                                   // old code for the same email is replaced
        if (count == MAX_PENDING) {
            removeAt(0);                                      // drop the oldest one
        }
        String code = String.format("%06d", random.nextInt(1000000));
        emails[count] = email.trim().toLowerCase();
        codes[count] = code;
        expiresAt[count] = System.currentTimeMillis() + VALID_MILLIS;
        count++;
        FileManager.appendLine(FileManager.OTP_OUTBOX_FILE,
            TextUtil.now() + " | To: " + email.trim() + " | Your Campusly verification code is " + code + " (valid 5 minutes)");
        return code;
    }

    /** Checks the code. A correct code can only be used once. */
    public void verify(String email, String code) throws InvalidInputException {
        int idx = indexOf(email);
        if (idx == -1) {
            throw new InvalidInputException("No code was sent to " + email + ". Please request a new code.");
        }
        if (System.currentTimeMillis() > expiresAt[idx]) {
            removeAt(idx);
            throw new InvalidInputException("The code has expired. Please request a new code.");
        }
        if (code == null || !codes[idx].equals(code.trim())) {
            throw new InvalidInputException("Wrong verification code.");
        }
        removeAt(idx);
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String email) {
        for (int i = 0; i < count; i++) {
            if (emails[i].equals(email.trim().toLowerCase())) {
                return i;
            }
        }
        return -1;
    }

    /** Forgets the code of an email after it was used. */
    private void removeEmail(String email) {
        int idx = indexOf(email);
        if (idx != -1) {
            removeAt(idx);
        }
    }

    /** Removes one item by shifting the rest of all three arrays left. */
    private void removeAt(int idx) {
        for (int i = idx; i < count - 1; i++) {
            emails[i] = emails[i + 1];
            codes[i] = codes[i + 1];
            expiresAt[i] = expiresAt[i + 1];
        }
        count--;
    }
}
