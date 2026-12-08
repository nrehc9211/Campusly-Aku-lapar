package app;

import ai.AIHelper;
import ai.CampusAssistant;
import ai.PromptGuard;
import ai.ResumeBuilder;
import ai.StudyPlanner;
import ai.TeamFitAssistant;
import exception.CampuslyException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import manager.ApiKeyManager;
import manager.AvailabilityCalculator;
import manager.CalendarManager;
import manager.ChatHistoryManager;
import manager.ContactManager;
import manager.CourseManager;
import manager.EventManager;
import manager.FaqManager;
import manager.GoogleCalendarService;
import manager.OtpService;
import manager.PhotoManager;
import manager.PostManager;
import manager.ReportGenerator;
import manager.ResumeManager;
import manager.TeamManager;
import manager.TicketManager;
import manager.UserManager;
import model.LostFoundPost;
import model.Post;
import model.SecondHandPost;
import model.TeamPost;
import model.User;
import util.Config;
import util.FileManager;

/**
 * Creates every manager once, loads all txt files, and gives the web API one place
 * to reach the backend. It also holds the few actions that need two managers together.
 */
public class ServiceHub {
    /** The website and the text menu share the managers: only the one that holds this lock may use them. */
    public final java.util.concurrent.locks.ReentrantLock lock = new java.util.concurrent.locks.ReentrantLock();

    public final Config config;
    public final UserManager users;
    public final PostManager posts;
    public final TeamManager teams;
    public final CourseManager courses;
    public final ResumeManager resumes;
    public final FaqManager faq;
    public final TicketManager tickets;
    public final ContactManager contact;
    public final EventManager events;
    public final CalendarManager calendar;
    public final GoogleCalendarService google;
    public final AvailabilityCalculator availability;
    public final ChatHistoryManager chat;
    public final PhotoManager photos;
    public final OtpService otp;
    public final ApiKeyManager apiKeys;
    public final AIHelper ai;
    public final PromptGuard guard;
    public final CampusAssistant assistant;
    public final ResumeBuilder resumeBuilder;
    public final StudyPlanner planner;
    public final TeamFitAssistant teamFit;
    public final ReportGenerator reports;

    public ServiceHub() {
        config = new Config(FileManager.CONFIG_FILE);

        users = new UserManager();
        users.load();
        useAdminPasswordSetting();
        posts = new PostManager();
        posts.load();
        teams = new TeamManager(posts, users);
        teams.load();
        courses = new CourseManager();
        courses.load();
        resumes = new ResumeManager();
        resumes.load();
        faq = new FaqManager();
        faq.load();
        tickets = new TicketManager();
        tickets.load();
        contact = new ContactManager();
        contact.load();
        events = new EventManager();
        events.load();
        calendar = new CalendarManager(courses);
        calendar.load();
        google = new GoogleCalendarService(calendar);
        teams.connect(calendar, events);
        availability = new AvailabilityCalculator(calendar);
        chat = new ChatHistoryManager();
        chat.load();
        photos = new PhotoManager();
        otp = new OtpService();

        apiKeys = new ApiKeyManager();
        apiKeys.load();
        ai = new AIHelper(config, apiKeys);
        guard = new PromptGuard(config);
        assistant = new CampusAssistant(faq, posts, teams, events, courses, ai, guard);
        resumeBuilder = new ResumeBuilder(ai, guard);
        planner = new StudyPlanner(courses, ai, guard);
        teamFit = new TeamFitAssistant(teams, ai, guard);
        reports = new ReportGenerator(users, posts, teams, courses, faq, events);
    }

    /**
     * ADMIN_PASSWORD (environment variable or config.txt) replaces the demo admin password,
     * because the demo one is public on GitHub. Saved to users.txt so it stays after a reload.
     */
    private void useAdminPasswordSetting() {
        String pw = config.get("ADMIN_PASSWORD", "");
        if (pw.isEmpty()) {
            return;
        }
        try {
            User admin = users.findById("admin");
            if (!admin.checkPassword(pw)) {
                admin.setPassword(pw);
                users.save();
            }
        } catch (CampuslyException e) {
            System.out.println("Could not set the admin password: " + e.getMessage());
        }
    }

    /**
     * Reads every txt file again. Used after a SaveFailedException: the change was made
     * in memory but could not be written, so memory goes back to what the files hold.
     */
    public void reloadAll() {
        users.load();
        posts.load();
        teams.load();
        courses.load();
        resumes.load();
        faq.load();
        tickets.load();
        contact.load();
        events.load();
        calendar.load();
        chat.load();
        apiKeys.load();
    }

    /** Deletes a post; a team's join requests and a post's photo are removed too. */
    public Post deletePost(User user, String postId, String group)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        Post removed = posts.deletePost(user, postId, group);
        if (removed instanceof TeamPost) {
            teams.removeRequestsForTeam(removed.getId());
        } else if (removed instanceof LostFoundPost) {
            photos.deletePhoto(((LostFoundPost) removed).getPhoto());
        } else if (removed instanceof SecondHandPost) {
            photos.deletePhoto(((SecondHandPost) removed).getPhoto());
        }
        return removed;
    }

    /**
     * Claim (lost & found) / Contact seller (market): returns the poster so the
     * page can show their email. You cannot contact yourself or a closed post.
     */
    public User getPosterContact(User requester, String postId, String group)
            throws NotFoundException, InvalidInputException {
        Post p = posts.findById(postId);
        if (group.equals("LOSTFOUND") && !(p instanceof LostFoundPost) || group.equals("SALE") && !(p instanceof SecondHandPost)) {
            throw new InvalidInputException("Post " + p.getId() + " is not a " + group + " post.");
        }
        if (p.isOwnedBy(requester.getId())) {
            throw new InvalidInputException("This is your own post.");
        }
        if (!p.isOpen()) {
            throw new InvalidInputException("This item is already " + p.getStatus() + ".");
        }
        return users.findById(p.getOwnerId());
    }
}
