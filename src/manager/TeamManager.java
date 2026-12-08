package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.JoinRequest;
import model.Post;
import model.Student;
import model.TeamFit;
import model.TeamPost;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Join requests for teams (JoinRequest[] + counter) and the teammate-fit calculation.
 * The team posts themselves live in PostManager.
 */
public class TeamManager {
    private static final int MAX_REQUESTS = 500;

    private final PostManager postManager;
    private final UserManager userManager;
    private CalendarManager calendar;
    private EventManager events;
    private JoinRequest[] requests = new JoinRequest[MAX_REQUESTS];
    private int requestCount = 0;
    private int nextNumber = 1;

    public TeamManager(PostManager postManager, UserManager userManager) {
        this.postManager = postManager;
        this.userManager = userManager;
    }

    /** Set after the calendar and events are loaded (needed by confirmTeam). */
    public void connect(CalendarManager calendar, EventManager events) {
        this.calendar = calendar;
        this.events = events;
    }

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        requestCount = 0;
        nextNumber = 1;
        String[] lines = FileManager.readLines(FileManager.REQUESTS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 6 || requestCount == MAX_REQUESTS) {
                continue;
            }
            requests[requestCount] = new JoinRequest(f[0], f[1], f[2], f[3], f[4], f[5]);
            requestCount++;
            try {
                int n = Integer.parseInt(f[0].substring(1));
                if (n >= nextNumber) {
                    nextNumber = n + 1;
                }
            } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
                // ignore an unusual ID
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[requestCount];
        for (int i = 0; i < requestCount; i++) {
            lines[i] = requests[i].toFileLine();
        }
        FileManager.writeLines(FileManager.REQUESTS_FILE, lines, requestCount);
    }

    /** Finds the post and makes sure it is a team. */
    private TeamPost findTeam(String teamId) throws NotFoundException, InvalidInputException {
        Post p = postManager.findById(teamId);
        if (!(p instanceof TeamPost)) {
            throw new InvalidInputException(p.getId() + " is not a team post.");
        }
        return (TeamPost) p;
    }

    /**
     * Rules: cannot join your own team, the team must be OPEN and not full,
     * and only one PENDING request per student per team.
     */
    public JoinRequest requestToJoin(Student student, String teamId, String message)
            throws NotFoundException, InvalidInputException, ArrayFullException, exception.SaveFailedException {
        UserManager.requireCompleteProfile(student);
        TeamPost team = findTeam(teamId);
        if (team.isOwnedBy(student.getId())) {
            throw new InvalidInputException("You cannot join your own team.");
        }
        if (!team.isOpen() || team.isFull()) {
            throw new InvalidInputException("This team is closed or already full.");
        }
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getTeamId().equals(team.getId()) && requests[i].getStudentId().equals(student.getId())
                    && (requests[i].isPending() || requests[i].getStatus().equals("ACCEPTED"))) {
                throw new InvalidInputException("You already sent a request to this team (" + requests[i].getStatus() + ").");
            }
        }
        String msg = TextUtil.optionalText("Message", message, 300);
        if (requestCount == MAX_REQUESTS) {
            throw new ArrayFullException("No more join requests can be stored (max " + MAX_REQUESTS + ").");
        }
        JoinRequest r = new JoinRequest(String.format("R%04d", nextNumber), team.getId(), student.getId(),
            msg, "PENDING", TextUtil.today());
        nextNumber++;
        requests[requestCount] = r;
        requestCount++;
        save();
        return r;
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String requestId) {
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getId().equalsIgnoreCase(requestId.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Only the team host can accept or reject. Accepting adds a member. */
    public void respond(User host, String requestId, boolean accept)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        int idx = indexOf(requestId);
        if (idx == -1) {
            throw new NotFoundException("No join request with ID " + requestId + ".");
        }
        JoinRequest r = requests[idx];
        TeamPost team = findTeam(r.getTeamId());
        if (!team.isOwnedBy(host.getId())) {
            throw new UnauthorizedException("Only the team host can answer this request.");
        }
        if (!r.isPending()) {
            throw new InvalidInputException("This request was already " + r.getStatus() + ".");
        }
        if (accept) {
            if (!team.isOpen() || team.isFull()) {
                throw new InvalidInputException("The team is closed or full, so you cannot accept more members.");
            }
            team.addMember();
            r.setStatus("ACCEPTED");
            postManager.save();                       // member count changed
        } else {
            r.setStatus("REJECTED");
        }
        save();
    }

    /**
     * The host confirms the team (rule: request -> accept -> confirm).
     *  - only the host, only while OPEN, at least one accepted member
     *  - the team becomes FORMED and remaining PENDING requests are rejected
     *  - the competition day is added to every member's calendar
     * Returns how many calendars got the event.
     */
    public int confirmTeam(User host, String teamId)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.ArrayFullException, exception.SaveFailedException {
        TeamPost team = findTeam(teamId);
        if (!team.isOwnedBy(host.getId())) {
            throw new UnauthorizedException("Only the team host can confirm the team.");
        }
        if (!team.isOpen()) {
            throw new InvalidInputException("This team is already " + team.getStatus() + ".");
        }
        if (team.getCurrentMembers() < 2) {
            throw new InvalidInputException("Accept at least 1 member first.");
        }
        // Validate EVERYTHING before changing any state, so a failure leaves the
        // team, its requests and the calendar exactly as they were.
        model.Event ev = events.findById(team.getEventId());   // throws NotFound if the event was deleted
        User[] members = getMembers(team.getId());
        if (calendar.freeSpace() < members.length) {
            throw new exception.ArrayFullException("The calendar is full (max entries reached).");
        }
        team.markFormed();
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getTeamId().equals(team.getId()) && requests[i].isPending()) {
                requests[i].setStatus("REJECTED");
            }
        }
        postManager.save();
        save();
        for (int i = 0; i < members.length; i++) {
            calendar.addTeamEvent(members[i].getId(), ev.getName() + " – Team " + team.getTitle(),
                ev.getDate(), "09:00", "18:00", team.getId());
        }
        return members.length;
    }

    /** Host first, then everyone whose request was ACCEPTED. */
    public User[] getMembers(String teamId) throws NotFoundException, InvalidInputException {
        TeamPost team = findTeam(teamId);
        User[] tmp = new User[team.getMaxMembers() + 1];
        int n = 0;
        tmp[n++] = userManager.findById(team.getOwnerId());
        for (int i = 0; i < requestCount && n < tmp.length; i++) {
            if (requests[i].getTeamId().equals(team.getId()) && requests[i].getStatus().equals("ACCEPTED")) {
                try {
                    tmp[n] = userManager.findById(requests[i].getStudentId());
                    n++;
                } catch (NotFoundException e) {
                    // the account was deleted: leave it out
                }
            }
        }
        User[] result = new User[n];
        for (int i = 0; i < n; i++) {
            result[i] = tmp[i];
        }
        return result;
    }

    /** Is the user the host or an accepted member of the team? */
    public boolean isMember(String userId, String teamId) {
        try {
            User[] m = getMembers(teamId);
            for (int i = 0; i < m.length; i++) {
                if (m[i].getId().equals(userId)) {
                    return true;
                }
            }
        } catch (NotFoundException | InvalidInputException e) {
            return false;
        }
        return false;
    }

    /**
     * Email rule: you see someone's email if it is you, if you are in the same team,
     * or if you host a team they asked to join.
     */
    public boolean canSeeEmail(User viewer, String targetId) {
        if (viewer.getId().equals(targetId) || viewer.canManageAllPosts()) {
            return true;
        }
        Post[] teams = postManager.search("TEAM", "");
        for (int i = 0; i < teams.length; i++) {
            if (isMember(viewer.getId(), teams[i].getId()) && isMember(targetId, teams[i].getId())) {
                return true;
            }
        }
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getStudentId().equals(targetId)) {
                try {
                    if (postManager.findById(requests[i].getTeamId()).isOwnedBy(viewer.getId())) {
                        return true;
                    }
                } catch (NotFoundException e) {
                    // team deleted
                }
            }
        }
        return false;
    }

    /** The request this user sent to the team, or null. */
    public JoinRequest findRequest(String userId, String teamId) {
        for (int i = requestCount - 1; i >= 0; i--) {
            if (requests[i].getStudentId().equals(userId) && requests[i].getTeamId().equals(teamId)) {
                return requests[i];
            }
        }
        return null;
    }

    /** "Find my fit": open teams the student is not in, best fit first, at most 'max'. */
    public TeamFit[] recommend(Student s, int max) {
        Post[] teams = postManager.search("TEAM", "");
        TeamFit[] tmp = new TeamFit[teams.length];
        int n = 0;
        for (int i = 0; i < teams.length; i++) {
            if (teams[i].isOpen() && !teams[i].isOwnedBy(s.getId()) && !isMember(s.getId(), teams[i].getId())) {
                try {
                    tmp[n] = calculateFit(s, teams[i].getId());
                    n++;
                } catch (NotFoundException | InvalidInputException e) {
                    // cannot happen for a team from the list
                }
            }
        }
        for (int i = 0; i < n - 1; i++) {                       // bubble sort, highest score first
            for (int j = 0; j < n - 1 - i; j++) {
                if (tmp[j].getScore() < tmp[j + 1].getScore()) {
                    TeamFit t = tmp[j]; tmp[j] = tmp[j + 1]; tmp[j + 1] = t;
                }
            }
        }
        int k = Math.min(max, n);
        TeamFit[] result = new TeamFit[k];
        for (int i = 0; i < k; i++) {
            result[i] = tmp[i];
        }
        return result;
    }

    /** Requests for one team (only the host may see them). */
    public JoinRequest[] getRequestsForTeam(User host, String teamId)
            throws NotFoundException, UnauthorizedException, InvalidInputException {
        TeamPost team = findTeam(teamId);
        if (!team.isOwnedBy(host.getId())) {
            throw new UnauthorizedException("Only the team host can see its requests.");
        }
        int n = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getTeamId().equals(team.getId())) {
                n++;
            }
        }
        JoinRequest[] result = new JoinRequest[n];
        int k = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getTeamId().equals(team.getId())) {
                result[k] = requests[i];
                k++;
            }
        }
        return result;
    }

    public JoinRequest[] getRequestsByStudent(String studentId) {
        int n = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getStudentId().equals(studentId)) {
                n++;
            }
        }
        JoinRequest[] result = new JoinRequest[n];
        int k = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].getStudentId().equals(studentId)) {
                result[k] = requests[i];
                k++;
            }
        }
        return result;
    }

    /** Counts PENDING requests for teams hosted by this student (for the dashboard). */
    public int countPendingForHost(String hostId) {
        int n = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].isPending()) {
                try {
                    if (postManager.findById(requests[i].getTeamId()).isOwnedBy(hostId)) {
                        n++;
                    }
                } catch (NotFoundException e) {
                    // team was deleted: ignore
                }
            }
        }
        return n;
    }

    /** Join requests that nobody has answered yet. */
    public int countPending() {
        int n = 0;
        for (int i = 0; i < requestCount; i++) {
            if (requests[i].isPending()) {
                n++;
            }
        }
        return n;
    }

    /** Removes all requests of a deleted team (shift left, loop from the end). */
    public void removeRequestsForTeam(String teamId)
            throws exception.SaveFailedException {
        for (int i = requestCount - 1; i >= 0; i--) {
            if (requests[i].getTeamId().equals(teamId)) {
                for (int j = i; j < requestCount - 1; j++) {
                    requests[j] = requests[j + 1];
                }
                requests[requestCount - 1] = null;
                requestCount--;
            }
        }
        save();
    }

    /**
     * Teammate fit, calculated by Java:
     * skill overlap = needed skills the student has / needed skills,
     * availability = do both texts share a word like "weekday" or "evening".
     */
    public TeamFit calculateFit(Student student, String teamId) throws NotFoundException, InvalidInputException {
        TeamPost team = findTeam(teamId);
        String[] needed = TextUtil.splitList(team.getSkillsNeeded());
        String[] has = student.getSkillList();
        String matched = "";
        String missing = "";
        int matchedCount = 0;
        for (int i = 0; i < needed.length; i++) {
            if (TextUtil.listContains(has, needed[i])) {
                matchedCount++;
                matched += (matched.isEmpty() ? "" : ", ") + needed[i];
            } else {
                missing += (missing.isEmpty() ? "" : ", ") + needed[i];
            }
        }
        boolean availabilityMatch = shareWord(student.getAvailability(), team.getAvailability());
        return new TeamFit(team.getId(), team.getTitle(), needed.length, matchedCount, matched, missing, availabilityMatch);
    }

    /** True if both texts have a common word of 4+ letters ("evenings" also matches "evening"). */
    private boolean shareWord(String a, String b) {
        if (TextUtil.isBlank(a) || TextUtil.isBlank(b)) {
            return false;
        }
        String[] wa = a.toLowerCase().split("[^a-z]+");
        String[] wb = b.toLowerCase().split("[^a-z]+");
        for (int i = 0; i < wa.length; i++) {
            for (int j = 0; j < wb.length; j++) {
                if (wa[i].length() >= 4 && wb[j].length() >= 4
                        && (wa[i].startsWith(wb[j]) || wb[j].startsWith(wa[i]))) {
                    return true;
                }
            }
        }
        return false;
    }
}
