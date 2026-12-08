package manager;

import model.ChatMessage;
import util.FileManager;
import util.TextUtil;

/**
 * Saves the campus assistant conversation (ChatMessage[] + counter, chat_history.txt),
 * so the chat is still there after the page or the program restarts.
 * Each user only ever gets their own messages.
 */
public class ChatHistoryManager {
    private static final int MAX_MESSAGES = 2000;

    private ChatMessage[] messages = new ChatMessage[MAX_MESSAGES];
    private int count = 0;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        count = 0;
        String[] lines = FileManager.readLines(FileManager.CHAT_FILE);
        for (int i = 0; i < lines.length && count < MAX_MESSAGES; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length >= 4) {
                messages[count] = new ChatMessage(f[0], f[1], f[2], f[3], f.length > 4 ? f[4] : "");
                count++;
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    private void save()
            throws exception.SaveFailedException {
        String[] lines = new String[count];
        for (int i = 0; i < count; i++) {
            lines[i] = messages[i].toFileLine();
        }
        FileManager.writeLines(FileManager.CHAT_FILE, lines, count);
    }

    /** Adds one message without a note. */
    public void add(String userId, String role, String text)
            throws exception.SaveFailedException {
        add(userId, role, text, "");
    }

    /** Adds one message. When the array is full the oldest message is dropped. */
    public void add(String userId, String role, String text, String note)
            throws exception.SaveFailedException {
        if (count == MAX_MESSAGES) {
            for (int i = 0; i < count - 1; i++) {
                messages[i] = messages[i + 1];
            }
            count--;
        }
        messages[count] = new ChatMessage(userId, TextUtil.now(), role, text, note);
        count++;
        save();
    }

    /** The last 'max' messages of one user, oldest first. */
    public ChatMessage[] getFor(String userId, int max) {
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (messages[i].getUserId().equals(userId)) {
                n++;
            }
        }
        int skip = Math.max(0, n - max);
        ChatMessage[] result = new ChatMessage[n - skip];
        int seen = 0, k = 0;
        for (int i = 0; i < count; i++) {
            if (messages[i].getUserId().equals(userId)) {
                if (seen >= skip) {
                    result[k] = messages[i];
                    k++;
                }
                seen++;
            }
        }
        return result;
    }

    /** Deletes one user's whole conversation. */
    public void clear(String userId)
            throws exception.SaveFailedException {
        int k = 0;
        for (int i = 0; i < count; i++) {
            if (!messages[i].getUserId().equals(userId)) {
                messages[k] = messages[i];
                k++;
            }
        }
        for (int i = k; i < count; i++) {
            messages[i] = null;
        }
        count = k;
        save();
    }
}
