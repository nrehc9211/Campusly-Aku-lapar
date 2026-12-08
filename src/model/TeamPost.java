package model;

import util.TextUtil;

/**
 * "Host a team" post for the teammate finder.
 * posts.txt: TEAM|id|owner|teamName|description|status|date|category|eventId|skillsNeeded|availability|maxMembers|currentMembers
 * Status: OPEN (recruiting) -> FORMED (host confirmed the team) or CLOSED (host stopped recruiting).
 */
public class TeamPost extends Post {
    private String category;        // Hackathon, Business, Design, Engineering, Other
    private String eventId;         // competition in events.txt
    private String skillsNeeded;    // comma separated
    private String availability;
    private int maxMembers;
    private int currentMembers;     // the host counts as member 1

    public TeamPost(String id, String ownerId, String title, String description, String status,
                    String createdDate, String category, String eventId, String skillsNeeded,
                    String availability, int maxMembers, int currentMembers) {
        super(id, ownerId, title, description, status, createdDate);
        this.category = category;
        this.eventId = eventId;
        this.skillsNeeded = skillsNeeded;
        this.availability = availability;
        this.maxMembers = maxMembers;
        this.currentMembers = currentMembers;
    }

    @Override
    public String getType() {
        return "TEAM";
    }

    @Override
    public String toFileLine() {
        return TextUtil.join("TEAM", id, ownerId, title, description, status, createdDate, category, eventId,
            skillsNeeded, availability, String.valueOf(maxMembers), String.valueOf(currentMembers));
    }

    @Override
    public String getSummary() {
        return id + " [TEAM] " + title + " | " + category + " | Needs: " + skillsNeeded
            + " | Members " + currentMembers + "/" + maxMembers + " | " + status;
    }

    @Override
    public void close() {
        status = "CLOSED";
    }

    @Override
    public boolean isOpen() {
        return status.equals("OPEN");
    }

    @Override
    public String toJson() {
        return baseJson().put("category", category).put("eventId", eventId)
            .putList("skills", TextUtil.splitList(skillsNeeded)).put("availability", availability)
            .put("maxMembers", maxMembers).put("currentMembers", currentMembers)
            .put("openSpots", maxMembers - currentMembers).toString();
    }

    @Override
    public boolean matches(String keyword) {
        return super.matches(keyword)
            || TextUtil.containsIgnoreCase(category, keyword)
            || TextUtil.containsIgnoreCase(skillsNeeded, keyword);
    }

    public boolean isFull() {
        return currentMembers >= maxMembers;
    }

    /** Called when the host accepts a join request. */
    public void addMember() {
        currentMembers++;
    }

    /** Called when the host confirms the team. */
    public void markFormed() {
        status = "FORMED";
    }

    public String getCategory() { return category; }
    public String getEventId() { return eventId; }
    public String getSkillsNeeded() { return skillsNeeded; }
    public String getAvailability() { return availability; }
    public int getMaxMembers() { return maxMembers; }
    public int getCurrentMembers() { return currentMembers; }
}
