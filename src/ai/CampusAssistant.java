package ai;

import exception.AILimitExceededException;
import exception.AIServiceException;
import exception.InvalidInputException;
import exception.NoInfoFoundException;
import manager.CourseManager;
import manager.EventManager;
import manager.FaqManager;
import manager.PostManager;
import manager.TeamManager;
import model.AIResult;
import model.Assignment;
import model.Event;
import model.FaqEntry;
import model.GuideEntry;
import model.LostFoundPost;
import model.Post;
import model.SecondHandPost;
import model.Student;
import model.TeamFit;
import model.User;
import util.TextUtil;

/**
 * Campus assistant: "retrieval first, AI second".
 *  1. check the question (PromptGuard),
 *  2. Java decides which kinds of data the question is about by keywords
 *     (campus FAQ, competitions, teams, second-hand items, lost & found, my Spectrum deadlines)
 *     and collects ONLY that data from the managers,
 *  3. Java searches the Campus FAQ and the 310 built-in questions for the best matches,
 *  4. the AI answers from that data, or marks its answer as general knowledge,
 *  5. a UM fact that is not in the data -> NoInfoFoundException, the student can send a question ticket,
 *  6. AI unavailable -> the best saved answer is shown directly.
 * Private data (emails, student IDs, other people's deadlines) is never put in the prompt.
 */
public class CampusAssistant {
    private static final String[] TEAM_WORDS = { "team", "teammate", "partner", "group", "join", "recommend", "\u961f\u53cb", "\u7ec4\u961f", "kumpulan" };
    private static final String[] EVENT_WORDS = { "competition", "hackathon", "event", "contest", "\u6bd4\u8d5b", "pertandingan" };
    private static final String[] MARKET_WORDS = { "sell", "buy", "selling", "second-hand", "secondhand", "price", "market", "cheap", "\u4e8c\u624b", "jual", "beli" };
    private static final String[] LOST_WORDS = { "lost", "found", "missing", "lose", "\u5931\u7269", "\u4e0d\u89c1", "hilang" };
    private static final String[] SPECTRUM_WORDS = { "deadline", "assignment", "due", "attendance", "spectrum", "homework", "my course", "\u529f\u8bfe", "\u51fa\u5e2d", "tugasan" };

    private static final int MATCHES = 6;
    private static final String GENERAL = "General answer by the AI, not from the FAQ. Please check important facts.";
    private static final String NO_ANSWER = "I don't have a reliable answer to that yet. You can send a question ticket and the Admin will answer you.";

    private final FaqManager faq;
    private final PostManager posts;
    private final TeamManager teams;
    private final EventManager events;
    private final CourseManager courses;
    private final AIHelper ai;
    private final PromptGuard guard;

    public CampusAssistant(FaqManager faq, PostManager posts, TeamManager teams, EventManager events,
                           CourseManager courses, AIHelper ai, PromptGuard guard) {
        this.faq = faq;
        this.posts = posts;
        this.teams = teams;
        this.events = events;
        this.courses = courses;
        this.ai = ai;
        this.guard = guard;
    }

    /** True if the question contains one of these words. */
    private static boolean has(String text, String[] words) {
        String plain = model.QuestionWords.normalise(text);
        for (int i = 0; i < words.length; i++) {
            // English and Malay words must start at a word ("close" is not "lose"); Chinese has no spaces
            String w = model.QuestionWords.normalise(words[i]).trim();
            if (words[i].charAt(0) > 127 ? text.contains(words[i]) : plain.contains(" " + w)) {
                return true;
            }
        }
        return false;
    }

    /** Step 2: collect Campusly's own data (teams, items, deadlines) that matches the question. */
    private String collectInfo(User user, String question) {
        String q = question.toLowerCase();
        StringBuilder info = new StringBuilder();
        Student student = (user instanceof Student) ? (Student) user : null;

        if (has(q, TEAM_WORDS) && student != null) {
            TeamFit[] rec = teams.recommend(student, 3);
            if (rec.length > 0) {
                info.append("Open teams that fit this student best (score out of 100):\n");
                for (int i = 0; i < rec.length; i++) {
                    info.append("- ").append(rec[i].toText().replace("\n", "; ")).append('\n');
                }
            }
        }
        if (has(q, EVENT_WORDS)) {
            Event[] ev = events.getUpcoming();
            if (ev.length > 0) {
                info.append("Upcoming competitions:\n");
                for (int i = 0; i < ev.length && i < 6; i++) {
                    info.append("- ").append(ev[i].getName()).append(" on ").append(ev[i].getDate())
                        .append(", by ").append(ev[i].getOrganiser())
                        .append(ev[i].isVerified() ? "" : " (added by a student, not verified)").append('\n');
                }
            }
        }
        if (has(q, MARKET_WORDS)) {
            Post[] sale = posts.searchMarket("", 0);
            int shown = 0;
            for (int i = 0; i < sale.length && shown < 6; i++) {
                if (sale[i].isOpen()) {
                    SecondHandPost p = (SecondHandPost) sale[i];
                    if (shown == 0) {
                        info.append("Items for sale on Campusly:\n");
                    }
                    info.append("- ").append(p.getTitle()).append(", RM ").append(String.format("%.2f", p.getPrice()))
                        .append(", ").append(p.getCondition()).append(", pickup at ").append(p.getPickupLocation()).append('\n');
                    shown++;
                }
            }
        }
        if (has(q, LOST_WORDS)) {
            Post[] lf = posts.searchLostFound("", "", "OPEN");
            for (int i = 0; i < lf.length && i < 6; i++) {
                LostFoundPost p = (LostFoundPost) lf[i];
                if (i == 0) {
                    info.append("Open lost & found reports:\n");
                }
                info.append("- ").append(p.getKind()).append(": ").append(p.getTitle()).append(" at ")
                    .append(p.getLocation()).append(" on ").append(p.getDateFound()).append('\n');
            }
        }
        if (has(q, SPECTRUM_WORDS) && student != null) {
            Assignment[] due = courses.getUpcoming(student.getId(), 14);
            model.ClassSession[] cls = courses.getClassesFor(student.getId());
            if (due.length > 0 || cls.length > 0) {
                info.append("This student's own Spectrum data:\n");
                for (int i = 0; i < due.length; i++) {
                    info.append("- ").append(due[i].getCourseCode()).append(" ").append(due[i].getTitle())
                        .append(" due ").append(due[i].getDueDate()).append('\n');
                }
                for (int i = 0; i < cls.length; i++) {
                    info.append("- Weekly class: ").append(cls[i].getSummary()).append('\n');
                }
            }
        }
        return info.toString();
    }

    /**
     * Answers a question. With an AI key, ILMU answers as much as it can:
     *   [FAQ numbers]  the answer comes from the guide, the Campus FAQ or Campusly's own data
     *   [GENERAL]      general knowledge (study tips, programming...), marked as "please check"
     *   [TICKET]       a UM-specific fact that is not in the data: the student can send a question ticket
     * Without AI, Java shows the best matching answers itself.
     */
    public AIResult ask(User user, String question)
            throws InvalidInputException, NoInfoFoundException, AILimitExceededException, exception.SaveFailedException {
        guard.checkText("Question", question);
        String own = collectInfo(user, question);
        FaqEntry[] found = faq.search(question, MATCHES);
        if (!ai.isConfiguredFor(user.getId())) {
            return withoutAI(question, own, "No AI key yet, so Campusly shows its saved answer.");
        }
        guard.checkDailyLimit(user);
        try {
            if (faq.bestScore(question) < FaqManager.SURE || notLatin(question)) {        // e.g. a Chinese question: ask for English search words
                String words = ai.ask("Write up to 8 English search words for this question from a Universiti Malaya student. "
                    + "Reply with the words only, separated by spaces.\nQuestion: " + question.trim(), user.getId());
                FaqEntry[] more = faq.search(TextUtil.shorten(words, 200), MATCHES);
                found = merge(found, more);
            }
            String reply = ai.ask(prompt(question, own, found), user.getId()).trim();
            return readReply(user, reply, found, own);
        } catch (AIServiceException e) {
            return withoutAI(question, own, "AI is unavailable right now (" + e.getMessage() + "), so Campusly shows its saved answer.");
        }
    }

    /** Builds the full prompt: fixed rules, matching information, then the question. */
    private String prompt(String question, String own, FaqEntry[] found) {
        StringBuilder sb = new StringBuilder(PromptGuard.SYSTEM_PREFIX);
        sb.append("Today is ").append(TextUtil.today()).append(". Answer in the same language as the question.\n")
            .append("Start your reply with exactly one tag:\n")
            .append("[FAQ 12,15] if any information below answers the question, even in your own words (write the Q numbers you used; write [FAQ] if it has no number). Follow that information and do not change any date, number or rule.\n")
            .append("[GENERAL] only if nothing below answers it but ordinary general knowledge does, e.g. greetings, study tips, programming, writing, time management. Answer it helpfully.\n")
            .append("[TICKET] only if it needs a Universiti Malaya fact (date, fee, rule, place, contact, person) that is not in the information, or private data about a person. Write nothing after this tag.\n")
            .append("Decide on the tag before you write. After it write only the final answer, without Q numbers, second thoughts or corrections.\n")
            .append("\"The hackathon\" means the WIX1002 FOP Hackathon of ILMU / YTL AI Labs, unless the student names UMHackathon (a different event).\n")
            .append("Try to answer as many questions as you can, but never guess Universiti Malaya facts, teams or items.\n\nInformation:\n").append(own);
        for (int i = 0; i < found.length; i++) {
            sb.append(found[i].getPromptText()).append("\n\n");
        }
        return sb.append("Student question: ").append(question.trim()).toString();
    }

    /** Takes the tag off the AI reply. Only Q numbers that were really in the prompt are shown as sources. */
    private AIResult readReply(User user, String reply, FaqEntry[] found, String own) throws NoInfoFoundException, exception.SaveFailedException {
        String tag = "";
        int open = reply.indexOf('[');
        int close = reply.indexOf(']');
        if (open >= 0 && open < 12 && close > open && close < open + 80) {
            String inside = reply.substring(open + 1, close).toUpperCase();
            if (inside.startsWith("FAQ") || inside.startsWith("GENERAL") || inside.startsWith("TICKET")) {
                tag = inside;
                reply = reply.substring(close + 1).trim();
            }
        }
        if (tag.startsWith("TICKET") || reply.isEmpty()) {
            throw new NoInfoFoundException(NO_ANSWER);
        }
        String quoted = quotedNumbers(reply, found);
        reply = withoutLead(reply, found);
        AILogger.log(user.getId(), "CAMPUS_ASSISTANT", reply);
        String note = tag.startsWith("FAQ") ? sources(tag, found, own) : GENERAL;
        if (note.equals(GENERAL) && !quoted.isEmpty()) {        // wrong tag, but the answer itself names its source
            note = sources("FAQ " + quoted, found, own);
        }
        if (note.equals(GENERAL)) {                              // the AI named no source: Java compares the texts itself
            for (int i = 0; i < found.length && note.equals(GENERAL); i++) {
                if (matches(reply, found[i])) {
                    note = "Matches the FAQ: " + found[i].getSource() + ".";
                }
            }
        }
        return new AIResult(reply, true, note);
    }

    /**
     * True if the answer repeats this saved entry: every number in the answer is also in the entry, and
     * half of its longer words are too (80% if the answer has fewer than two numbers).
     */
    public static boolean matches(String reply, FaqEntry entry) {
        String saved = " " + String.join(" ", entry.getPromptText().toLowerCase().split("[^a-z0-9]+")) + " ";
        String[] words = reply.toLowerCase().split("[^a-z0-9]+");
        int numbers = 0, total = 0, same = 0;
        for (int i = 0; i < words.length; i++) {
            String w = words[i];
            if (w.matches("[0-9]+")) {
                if (!saved.contains(" " + w + " ")) {
                    return false;                                // another number: not the saved answer
                }
                numbers++;
            } else if (w.length() >= 4) {
                total++;
                if (saved.contains(" " + w)) {
                    same++;
                }
            }
        }
        return total >= 5 && same * 100 >= total * (numbers >= 2 ? 50 : 80);
    }

    /** The Q numbers written in the answer as [Q196] or [FAQ 196]. Numbers that were not sent to the AI are ignored. */
    public static String quotedNumbers(String reply, FaqEntry[] found) {
        String list = "";
        for (int i = 0; i < found.length; i++) {
            if (found[i].getSource().startsWith("Q")) {
                String n = found[i].getSource().substring(1);
                if (reply.contains("[Q" + n + "]") || reply.contains("[FAQ " + n + "]")) {
                    list += (list.isEmpty() ? "" : ",") + n;
                }
            }
        }
        return list;
    }

    /** Drops a first line like "hmm, actually the answer comes from [Q196]:" which only names the source. */
    public static String withoutLead(String reply, FaqEntry[] found) {
        int end = reply.indexOf('\n');
        if (end < 0) {
            return reply;
        }
        String first = reply.substring(0, end).trim();
        String rest = reply.substring(end).trim();
        boolean lead = first.length() <= 120 && first.endsWith(":") && !quotedNumbers(first, found).isEmpty();
        return lead && !rest.isEmpty() ? rest : reply;
    }

    /** The note under an answer that says which questions it came from. */
    private static String sources(String tag, FaqEntry[] found, String own) {
        String numbers = " " + tag.replace("FAQ", " ").replace("Q", " ").replace(",", " ") + " ";
        String list = "";
        for (int i = 0; i < found.length; i++) {
            if (found[i].getSource().startsWith("Q") && numbers.contains(" " + found[i].getSource().substring(1) + " ")) {
                list += (list.isEmpty() ? "" : ", ") + found[i].getSource();
            }
        }
        if (!list.isEmpty()) {
            return "From the FAQ: " + list + ".";
        }
        boolean hasData = !own.isEmpty();
        for (int i = 0; i < found.length; i++) {
            hasData = hasData || found[i].getSource().equals("Campus FAQ");
        }
        return hasData && numbers.trim().isEmpty() ? "From Campusly's own data." : GENERAL;      // a made-up Q number is not a source
    }

    /** No AI: show the answer itself if it fits well, otherwise offer a question ticket. */
    private AIResult withoutAI(String question, String own, String note) throws NoInfoFoundException {
        FaqEntry[] best = faq.searchSure(question);
        boolean sure = best.length > 0;
        if (!sure && own.isEmpty()) {
            throw new NoInfoFoundException(NO_ANSWER);
        }
        String text = "";
        String source = "";
        for (int i = 0; i < best.length; i++) {
            text += (best.length > 1 && best[i] instanceof GuideEntry ? "**" + ((GuideEntry) best[i]).getQuestion() + "**\n" : "") + best[i].getAnswer() + "\n\n";
            source += (i == 0 ? "" : ", ") + best[i].getSource();
        }
        return new AIResult((text + own).trim(), false, note + (sure ? " Source: " + source + "." : ""));
    }

    /** True for Chinese, Tamil... questions, which do not contain the English words of the guide. */
    private static boolean notLatin(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) > 0x2FF && Character.isLetter(s.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Joins two result lists without repeating an entry. */
    private static FaqEntry[] merge(FaqEntry[] a, FaqEntry[] b) {
        FaqEntry[] all = new FaqEntry[a.length + b.length];
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            FaqEntry e = i < b.length ? b[i] : a[i - b.length];       // the better search words first
            boolean known = false;
            for (int k = 0; k < n; k++) {
                known = known || all[k] == e;
            }
            if (!known) {
                all[n] = e;
                n++;
            }
        }
        FaqEntry[] result = new FaqEntry[n];
        for (int i = 0; i < n; i++) {
            result[i] = all[i];
        }
        return result;
    }

    /** Used by the API to tell the page whether a question had any data (for tests). */
    public static boolean isBlankQuestion(String q) {
        return TextUtil.isBlank(q);
    }
}
