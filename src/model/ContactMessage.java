package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * A message from the Contact form of the Welcome page (no account needed).
 * messages.txt: id|date|name|email|topic|message|NEW/DONE
 */
public class ContactMessage {
    private final String id;
    private final String date;
    private final String name;
    private final String email;
    private final String topic;
    private final String message;
    private String status;

    public ContactMessage(String id, String date, String name, String email, String topic, String message, String status) {
        this.id = id;
        this.date = date;
        this.name = name;
        this.email = email;
        this.topic = topic;
        this.message = message;
        this.status = status;
    }

    public void markDone() { status = "DONE"; }
    public boolean isNew() { return status.equals("NEW"); }
    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getMessage() { return message; }

    /** One line for the text menu. */
    public String getSummary() {
        return id + " [" + status + "] " + date + " " + topic + " from " + name + " <" + email + ">: " + message;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, date, name, email, topic, message, status);
    }

    /** The data the Admin page needs, as JSON text. */
    public String toJson() {
        return new JsonBuilder().put("id", id).put("date", date).put("name", name).put("email", email)
            .put("topic", topic).put("message", message).put("status", status).toString();
    }
}
