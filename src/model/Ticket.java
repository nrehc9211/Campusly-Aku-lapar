package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * A question the campus assistant could not answer, sent to the Admin.
 * tickets.txt: id|userId|question|status|created|answer|answeredOn
 */
public class Ticket {
    private final String id;
    private final String userId;
    private final String question;
    private final String created;
    private String status;          // OPEN or ANSWERED
    private String answer;
    private String answeredOn;

    public Ticket(String id, String userId, String question, String status, String created, String answer, String answeredOn) {
        this.id = id;
        this.userId = userId;
        this.question = question;
        this.status = status;
        this.created = created;
        this.answer = answer;
        this.answeredOn = answeredOn;
    }

    public void setAnswer(String answer) {
        this.answer = answer;
        this.status = "ANSWERED";
        this.answeredOn = TextUtil.today();
    }

    public boolean isOpen() { return status.equals("OPEN"); }
    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getQuestion() { return question; }
    public String getAnswer() { return answer; }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, userId, question, status, created, answer, answeredOn);
    }

    /** userName is "" when students read their own tickets. */
    public String toJson(String userName) {
        return new JsonBuilder().put("id", id).put("question", question).put("status", status).put("created", created)
            .put("answer", answer).put("answeredOn", answeredOn).put("from", userName).toString();
    }
}
