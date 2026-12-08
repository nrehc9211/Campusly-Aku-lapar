package model;

/**
 * The result of comparing one student with one team.
 * All numbers are calculated by Java (TeamManager.calculateFit);
 * the AI is only asked to put them into friendly words.
 */
public class TeamFit {
    private String teamId;
    private String teamTitle;
    private int neededCount;
    private int matchedCount;
    private String matchedSkills;
    private String missingSkills;
    private boolean availabilityMatch;
    private int score;              // 0-100: 70% skills + 30% availability

    public TeamFit(String teamId, String teamTitle, int neededCount, int matchedCount,
                   String matchedSkills, String missingSkills, boolean availabilityMatch) {
        this.teamId = teamId;
        this.teamTitle = teamTitle;
        this.neededCount = neededCount;
        this.matchedCount = matchedCount;
        this.matchedSkills = matchedSkills;
        this.missingSkills = missingSkills;
        this.availabilityMatch = availabilityMatch;
        this.score = getSkillPercent() * 70 / 100 + (availabilityMatch ? 30 : 0);
    }

    public int getSkillPercent() {
        if (neededCount == 0) {
            return 100;
        }
        return matchedCount * 100 / neededCount;
    }

    /** Plain explanation built by Java (also used when AI is unavailable). */
    public String toText() {
        return "Team " + teamId + " (" + teamTitle + ")\n"
            + "Skill match: " + matchedCount + " of " + neededCount + " needed skills (" + getSkillPercent() + "%)\n"
            + "You have: " + (matchedSkills.isEmpty() ? "none of them" : matchedSkills) + "\n"
            + "Missing: " + (missingSkills.isEmpty() ? "nothing" : missingSkills) + "\n"
            + "Availability: " + (availabilityMatch ? "matches" : "does not clearly match") + "\n"
            + "Overall fit score: " + score + "/100";
    }

    public int getScore() { return score; }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new util.JsonBuilder().put("teamId", teamId).put("teamTitle", teamTitle).put("score", score)
            .put("skillPercent", getSkillPercent()).put("matchedCount", matchedCount).put("neededCount", neededCount)
            .putList("matched", util.TextUtil.splitList(matchedSkills))
            .putList("missing", util.TextUtil.splitList(missingSkills))
            .put("availabilityMatch", availabilityMatch).toString();
    }
    public String getTeamId() { return teamId; }
    public boolean isAvailabilityMatch() { return availabilityMatch; }
}
