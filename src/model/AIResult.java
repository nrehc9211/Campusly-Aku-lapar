package model;

/**
 * What an AI feature gives back to the screen.
 * fromAI = false means the AI was unavailable and Java made the text itself;
 * note explains why (shown as a small message on the screen).
 */
public class AIResult {
    private String text;
    private boolean fromAI;
    private String note;

    public AIResult(String text, boolean fromAI, String note) {
        this.text = text;
        this.fromAI = fromAI;
        this.note = note;
    }

    public String getText() { return text; }
    public boolean isFromAI() { return fromAI; }
    public String getNote() { return note; }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new util.JsonBuilder().put("text", text).put("fromAI", fromAI).put("note", note).toString();
    }
}
