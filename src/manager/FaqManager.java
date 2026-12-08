package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NoInfoFoundException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.Admin;
import model.FaqEntry;
import model.GuideEntry;
import model.QuestionWords;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Campus FAQ entries (FaqEntry[] entries + int entryCount), loaded from campus_info.txt.
 * findBest() is the "retrieval" step of the campus assistant: Java finds the
 * best matching entries by keyword before the AI is asked anything.
 */
public class FaqManager {
    private static final int MAX_ENTRIES = 100;

    private FaqEntry[] entries = new FaqEntry[MAX_ENTRIES];
    private int entryCount = 0;

    private static final int MAX_GUIDE = 500;
    private GuideEntry[] guide = new GuideEntry[MAX_GUIDE];   // built-in questions, read only
    private int guideCount = 0;

    /** An entry with at least this score really answers the question (used when the AI is not available). */
    public static final double SURE = 0.55;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        entryCount = 0;
        String[] lines = FileManager.readLines(FileManager.CAMPUS_INFO_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 2 || entryCount == MAX_ENTRIES) {
                continue;
            }
            entries[entryCount] = new FaqEntry(f[0], f[1]);
            entryCount++;
        }
        guideCount = 0;
        lines = FileManager.readLines(FileManager.CAMPUS_GUIDE_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 4 || guideCount == MAX_GUIDE || !f[0].matches("\\d{1,4}")) {
                continue;
            }
            guide[guideCount] = new GuideEntry(Integer.parseInt(f[0]), f[1], f[2], f[3]);
            guideCount++;
        }
    }

    /** Rare words say more about a question than common ones: weight = 1 + ln(all entries / entries with the word). */
    private QuestionWords prepare(String question) {
        QuestionWords q = new QuestionWords(question);
        for (int w = 0; w < q.getCount(); w++) {
            int found = 0;
            for (int i = 0; i < guideCount; i++) {
                if (guide[i].mentions(q.getWord(w))) {
                    found++;
                }
            }
            q.setWeight(w, 1 + Math.log((guideCount + 1.0) / (found + 1.0)));
        }
        return q;
    }

    /** Best score for this question, 0 to about 1. */
    public double bestScore(String question) {
        FaqEntry[] best = search(question, 1);
        return best.length == 0 ? 0 : best[0].score(prepare(question));
    }

    /** The entries that really answer the question (at most 2), for use without AI. */
    public FaqEntry[] searchSure(String question) {
        FaqEntry[] best = search(question, 2);
        QuestionWords q = prepare(question);
        double first = best.length == 0 ? 0 : best[0].score(q);
        int n = first < SURE ? 0 : 1;
        if (n == 1 && best.length == 2 && best[1].score(q) >= SURE && best[1].score(q) > first - 0.12) {
            n = 2;
        }
        FaqEntry[] result = new FaqEntry[n];
        for (int i = 0; i < n; i++) {
            result[i] = best[i];
        }
        return result;
    }

    /** The entries that fit the question best: Admin entries and built-in guide together, best first. */
    public FaqEntry[] search(String question, int max) {
        QuestionWords q = prepare(question);
        FaqEntry[] best = new FaqEntry[max];
        double[] scores = new double[max];
        int n = 0;
        for (int i = 0; i < entryCount + guideCount; i++) {
            FaqEntry e = i < entryCount ? entries[i] : guide[i - entryCount];
            double s = e.score(q);                       // polymorphism: FaqEntry or GuideEntry
            if (s <= 0.12 || n == max && s <= scores[n - 1]) {
                continue;
            }
            int k = n < max ? n : max - 1;               // insert it at the right place
            while (k > 0 && scores[k - 1] < s) {
                if (k < max) {
                    best[k] = best[k - 1];
                    scores[k] = scores[k - 1];
                }
                k--;
            }
            best[k] = e;
            scores[k] = s;
            if (n < max) {
                n++;
            }
        }
        FaqEntry[] result = new FaqEntry[n];
        for (int i = 0; i < n; i++) {
            result[i] = best[i];
        }
        return result;
    }

    public int getGuideCount() {
        return guideCount;
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[entryCount];
        for (int i = 0; i < entryCount; i++) {
            lines[i] = entries[i].toFileLine();
        }
        FileManager.writeLines(FileManager.CAMPUS_INFO_FILE, lines, entryCount);
    }

    /**
     * Gives each entry a score (number of its keywords found in the question),
     * sorts the indexes by score with selection sort, and returns the top 'max'.
     * Throws NoInfoFoundException if no entry matches at all.
     */
    public FaqEntry[] findBest(String question, int max) throws NoInfoFoundException {
        int[] scores = new int[entryCount];
        int[] order = new int[entryCount];
        for (int i = 0; i < entryCount; i++) {
            scores[i] = entries[i].matchScore(question);
            order[i] = i;
        }
        for (int i = 0; i < entryCount - 1; i++) {
            int best = i;
            for (int j = i + 1; j < entryCount; j++) {
                if (scores[order[j]] > scores[order[best]]) {
                    best = j;
                }
            }
            int tmp = order[i];
            order[i] = order[best];
            order[best] = tmp;
        }
        int n = 0;
        while (n < max && n < entryCount && scores[order[n]] > 0) {
            n++;
        }
        if (n == 0) {
            throw new NoInfoFoundException("I don't have information on that. Please contact the Student Affairs office.");
        }
        FaqEntry[] result = new FaqEntry[n];
        for (int i = 0; i < n; i++) {
            result[i] = entries[order[i]];
        }
        return result;
    }

    public FaqEntry[] getAll() {
        FaqEntry[] copy = new FaqEntry[entryCount];
        for (int i = 0; i < entryCount; i++) {
            copy[i] = entries[i];
        }
        return copy;
    }

    /** Business rule: only the Admin may do this. */
    private void requireAdmin(User u) throws UnauthorizedException {
        if (!(u instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can change the campus FAQ.");
        }
    }

    /** The Admin adds an entry (at least one keyword, limited length, limited number). */
    public FaqEntry add(User admin, String keywords, String answer)
            throws UnauthorizedException, InvalidInputException, ArrayFullException, exception.SaveFailedException {
        requireAdmin(admin);
        String k = TextUtil.requireText("Keywords", keywords, 150);
        String a = TextUtil.requireText("Answer", answer, 1000);
        if (TextUtil.splitList(k).length == 0) {
            throw new InvalidInputException("Give at least one keyword, separated by commas.");
        }
        if (entryCount == MAX_ENTRIES) {
            throw new ArrayFullException("The FAQ is full (max " + MAX_ENTRIES + " entries).");
        }
        FaqEntry e = new FaqEntry(k, a);
        entries[entryCount] = e;
        entryCount++;
        save();
        return e;
    }

    /** number is 1-based, as shown on the screen. */
    public void delete(User admin, int number) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        if (number < 1 || number > entryCount) {
            throw new NotFoundException("There is no FAQ entry number " + number + ".");
        }
        for (int i = number - 1; i < entryCount - 1; i++) {
            entries[i] = entries[i + 1];
        }
        entries[entryCount - 1] = null;
        entryCount--;
        save();
    }

    public int getCount() {
        return entryCount;
    }
}
