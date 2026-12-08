package manager;

import ai.AILogger;
import exception.UnauthorizedException;
import model.Admin;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Admin feature: builds a text summary of the whole system and saves it to data/report.txt.
 */
public class ReportGenerator {
    private final UserManager users;
    private final PostManager posts;
    private final TeamManager teams;
    private final CourseManager courses;
    private final FaqManager faq;
    private final EventManager events;

    public ReportGenerator(UserManager users, PostManager posts, TeamManager teams,
                           CourseManager courses, FaqManager faq, EventManager events) {
        this.users = users;
        this.posts = posts;
        this.teams = teams;
        this.courses = courses;
        this.faq = faq;
        this.events = events;
    }

    /** Counts everything, saves report.txt and returns the text (Admin only). */
    public String generate(User requester) throws UnauthorizedException, exception.SaveFailedException {
        if (!(requester instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can generate a report.");
        }
        String r = "===== CAMPUSLY REPORT =====\n"
            + "Generated: " + TextUtil.now() + " by " + requester.getId() + "\n\n"
            + "Users\n"
            + "  Students: " + users.countByRole("STUDENT") + "\n"
            + "  Admins  : " + users.countByRole("ADMIN") + "\n\n"
            + "Posts (total " + posts.getCount() + ")\n"
            + "  Teams      : " + posts.countByType("TEAM", false) + " (" + posts.countByType("TEAM", true) + " open)\n"
            + "  Lost items : " + posts.countByType("LOST", false) + " (" + posts.countByType("LOST", true) + " not returned)\n"
            + "  Found items: " + posts.countByType("FOUND", false) + " (" + posts.countByType("FOUND", true) + " not returned)\n"
            + "  For sale   : " + posts.countByType("SALE", false) + " (" + posts.countByType("SALE", true) + " available)\n"
            + "  Pending join requests: " + teams.countPending() + "\n"
            + "  Teams formed (confirmed): " + posts.countFormedTeams() + "\n\n"
            + "Competitions\n"
            + "  Total: " + events.getCount() + " (" + events.countUnverified() + " waiting for verification)\n\n"
            + "Spectrum\n"
            + "  Courses saved: " + courses.getCourseCount() + "\n"
            + "  Assignments  : " + courses.getAssignmentCount() + "\n"
            + "  Weekly classes in timetables: " + courses.getClassCount() + "\n\n"
            + "Campus assistant\n"
            + "  FAQ entries: " + faq.getCount() + "\n"
            + "  AI replies today: " + AILogger.countToday(null) + "\n"
            + "  AI replies total: " + AILogger.countAll() + "\n";
        FileManager.writeText(FileManager.REPORT_FILE, r);
        return r;
    }
}
