package ai;

import exception.AILimitExceededException;
import exception.AIServiceException;
import exception.InvalidInputException;
import model.AIResult;
import model.Student;

/**
 * Resume AI helper (Harvard style). The student writes every fact themselves in the resume editor;
 * the AI only rewrites ONE bullet point at a time into a short, action-verb bullet.
 * It must not invent anything (no new numbers, tools, results or employers).
 * If the AI is unavailable, Java tidies the bullet itself (capital letter, no "I", no full stop).
 */
public class ResumeBuilder {
    private final AIHelper ai;
    private final PromptGuard guard;

    public ResumeBuilder(AIHelper ai, PromptGuard guard) {
        this.ai = ai;
        this.guard = guard;
    }

    /** bullet = the text to improve; context = e.g. "Software intern at Grab" (only to pick the right verb). */
    public AIResult polish(Student s, String bullet, String context)
            throws InvalidInputException, AILimitExceededException, exception.SaveFailedException {
        guard.checkText("Bullet point", bullet);                    // empty, too long, banned words
        String ctx = context == null ? "" : context.trim();
        if (ctx.length() > 120) {
            ctx = ctx.substring(0, 120);
        }
        guard.checkBanned("Context", ctx);
        guard.checkDailyLimit(s);

        String prompt = PromptGuard.SYSTEM_PREFIX
            + "Rewrite this r\u00e9sum\u00e9 bullet point for a one-page Harvard-style r\u00e9sum\u00e9.\n"
            + "Rules: start with a strong past-tense action verb (Built, Led, Designed, Reduced...), "
            + "at most 25 words, no 'I', no full stop at the end, plain text only, ONE line.\n"
            + "STRICT: keep every fact and do NOT add any number, result, tool, company or skill that is not in the original.\n"
            + (ctx.isEmpty() ? "" : "Context (do not add it to the bullet): " + ctx + "\n")
            + "Original: " + bullet.trim() + "\n"
            + "Reply with the new bullet only.";
        try {
            String reply = ai.ask(prompt, s.getId()).trim();
            int nl = reply.indexOf('\n');
            if (nl > 0) {
                reply = reply.substring(0, nl).trim();               // keep one line only
            }
            reply = tidy(reply);
            AILogger.log(s.getId(), "RESUME_BULLET", reply);
            return new AIResult(reply, true, null);
        } catch (AIServiceException e) {
            return new AIResult(tidy(bullet), false,
                "AI is unavailable (" + e.getMessage() + ") \u2013 Java only tidied the wording. Start with a verb like Built or Led.");
        }
    }

    /** Java fallback: removes "- ", "I " and the final full stop, and capitalises the first letter. */
    static String tidy(String text) {
        String t = text.trim();
        while (t.startsWith("-") || t.startsWith("\u2022") || t.startsWith("*")) {
            t = t.substring(1).trim();
        }
        if (t.toLowerCase().startsWith("i ")) {
            t = t.substring(2).trim();
        }
        if (t.endsWith(".")) {
            t = t.substring(0, t.length() - 1);
        }
        if (!t.isEmpty()) {
            t = Character.toUpperCase(t.charAt(0)) + t.substring(1);
        }
        return t;
    }
}
