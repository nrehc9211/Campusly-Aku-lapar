package model;

import java.time.LocalDate;
import util.JsonBuilder;
import util.TextUtil;

/**
 * A competition / campus event that teams can be formed for.
 * Students add new ones from the "Host a team" form (status UNVERIFIED);
 * the Admin can verify, edit or delete them.
 * events.txt: id|name|date|organiser|details|link|VERIFIED/UNVERIFIED|createdBy
 */
public class Event {
    private String id;
    private String name;
    private String date;        // YYYY-MM-DD
    private String organiser;
    private String details;
    private String link;
    private String status;
    private String createdBy;   // user ID

    public Event(String id, String name, String date, String organiser, String details,
                 String link, String status, String createdBy) {
        this.id = id;
        this.name = name;
        this.date = date;
        this.organiser = organiser;
        this.details = details;
        this.link = link;
        this.status = status;
        this.createdBy = createdBy;
    }

    public boolean isVerified() {
        return status.equals("VERIFIED");
    }

    /** True once the event date is before today. Past events are hidden from the dropdown. */
    public boolean isPast() {
        return LocalDate.parse(date).isBefore(LocalDate.now());
    }

    /** Same competition = same name (ignoring case and spaces) on the same date. */
    public boolean sameAs(String otherName, String otherDate) {
        return normalise(name).equals(normalise(otherName)) && date.equals(otherDate);
    }

    /** Lower case without extra spaces, to compare names. */
    private static String normalise(String s) {
        return s.toLowerCase().replace(" ", "");
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, name, date, organiser, details, link, status, createdBy);
    }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new JsonBuilder().put("id", id).put("name", name).put("date", date).put("organiser", organiser)
            .put("details", details).put("link", link).put("verified", isVerified()).put("past", isPast())
            .put("createdBy", createdBy).toString();
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDate() { return date; }
    public String getOrganiser() { return organiser; }
    public String getDetails() { return details; }
    public String getLink() { return link; }
    public String getCreatedBy() { return createdBy; }

    public void verify() { status = "VERIFIED"; }

    /** Replaces the changeable fields after they were checked. */
    public void update(String name, String date, String organiser, String details, String link) {
        this.name = name;
        this.date = date;
        this.organiser = organiser;
        this.details = details;
        this.link = link;
    }
}
