package model;

import util.TextUtil;

/**
 * A student's request to join a team.
 * join_requests.txt: id|teamId|studentId|message|status|date
 * Status: PENDING, ACCEPTED or REJECTED.
 */
public class JoinRequest {
    private String id;
    private String teamId;
    private String studentId;
    private String message;
    private String status;
    private String date;

    public JoinRequest(String id, String teamId, String studentId, String message, String status, String date) {
        this.id = id;
        this.teamId = teamId;
        this.studentId = studentId;
        this.message = message;
        this.status = status;
        this.date = date;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, teamId, studentId, message, status, date);
    }

    public String getSummary() {
        String s = id + " | team " + teamId + " | from " + studentId + " | " + status;
        if (!message.isEmpty()) {
            s += " | \"" + message + "\"";
        }
        return s;
    }

    public boolean isPending() {
        return status.equals("PENDING");
    }

    public String getId() { return id; }
    public String getTeamId() { return teamId; }
    public String getStudentId() { return studentId; }
    public String getMessage() { return message; }
    public String getStatus() { return status; }

    public void setStatus(String status) { this.status = status; }

    public String getDate() { return date; }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new util.JsonBuilder().put("id", id).put("teamId", teamId).put("userId", studentId)
            .put("message", message).put("status", status).put("date", date).toString();
    }
}
