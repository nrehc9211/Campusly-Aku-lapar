package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * One line of the campus assistant conversation.
 * chat_history.txt: userId|time|USER or AI|text|note
 * The note says where an AI answer came from. Older lines without a note still load.
 */
public class ChatMessage {
    private String userId;
    private String time;
    private String role;
    private String text;
    private String note;

    public ChatMessage(String userId, String time, String role, String text, String note) {
        this.userId = userId;
        this.time = time;
        this.role = role;
        this.text = text;
        this.note = note;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(userId, time, role, text, note);
    }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new JsonBuilder().put("time", time).put("role", role).put("text", text).put("note", note).toString();
    }

    public String getUserId() { return userId; }
}
