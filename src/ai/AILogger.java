package ai;

import exception.UnauthorizedException;
import model.Admin;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Writes every AI reply that is shown to a user into data/ai_log.txt.
 * ai_log.txt: yyyy-MM-dd HH:mm:ss|userId|feature|reply
 * The same file is used to count how many AI requests a user made today.
 */
public class AILogger {

    /** Appends one AI reply that was shown to a user to ai_log.txt.
     *  A failed log write must never break the AI feature, so it is printed. */
    public static void log(String userId, String feature, String reply) {
        try {
            FileManager.appendLine(FileManager.AI_LOG_FILE, TextUtil.join(TextUtil.now(), userId, feature, reply));
        } catch (exception.SaveFailedException e) {
            System.out.println("[AILogger] " + e.getMessage());
        }
    }

    /** Lines from today. userId null = all users. */
    public static int countToday(String userId) {
        String today = TextUtil.today();
        String[] lines = FileManager.readLines(FileManager.AI_LOG_FILE);
        int n = 0;
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length >= 2 && f[0].startsWith(today) && (userId == null || f[1].equals(userId))) {
                n++;
            }
        }
        return n;
    }

    /** Number of AI replies in the log. */
    public static int countAll() {
        return FileManager.readLines(FileManager.AI_LOG_FILE).length;
    }

    /** Admin only: every log line, already split into readable text. */
    public static String[] readLog(User requester) throws UnauthorizedException {
        if (!(requester instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can view the AI log.");
        }
        String[] lines = FileManager.readLines(FileManager.AI_LOG_FILE);
        String[] result = new String[lines.length];
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length >= 4) {
                result[i] = f[0] + " | " + f[1] + " | " + f[2] + " | " + TextUtil.shorten(f[3], 80);
            } else {
                result[i] = lines[i];
            }
        }
        return result;
    }
}
