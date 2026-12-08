package model;

/**
 * One question of the built-in guide (310 questions about UM, UMHackathon and the ILMU hackathon).
 * campus_guide.txt: number|section|question|answer
 * A GuideEntry is a FaqEntry that is found by the words of its question and answer
 * instead of by keywords (it overrides score, getSource and getPromptText).
 */
public class GuideEntry extends FaqEntry {
    private final int number;
    private final String section;
    private final String question;
    private final String questionText;      // prepared for searching
    private final String answerText;
    private final String sectionText;

    public GuideEntry(int number, String section, String question, String answer) {
        super("", answer);
        this.number = number;
        this.section = section;
        this.question = question;
        this.questionText = QuestionWords.normalise(question);
        this.sectionText = QuestionWords.normalise(section);
        this.answerText = QuestionWords.normalise(answer);
    }

    /** A word in the question counts fully, a word that is only in the answer for 35%, in the section title for 50%.
     *  A small bonus goes to short questions that are mostly made of the matched words. Result 0 to 1. */
    @Override
    public double score(QuestionWords q) {
        double got = 0;
        int hits = 0;
        for (int i = 0; i < q.getCount(); i++) {
            if (questionText.contains(" " + q.getWord(i))) {
                got += q.getWeight(i);
                hits++;
            } else if (sectionText.contains(" " + q.getWord(i))) {
                got += q.getWeight(i) * 0.5;
            } else if (answerText.contains(" " + q.getWord(i))) {
                got += q.getWeight(i) * 0.35;
            }
        }
        if (q.getTotalWeight() == 0) {
            return 0;
        }
        double about = isOtherHackathon(q) ? 0.5 : 1;
        return about * (0.9 * got / q.getTotalWeight() + 0.1 * Math.min(1, 2.0 * hits / questionText.trim().split(" ").length));
    }

    /** "The hackathon" means the WIX1002 FOP Hackathon (ILMU). UMHackathon is another event and must be named. */
    private boolean isOtherHackathon(QuestionWords q) {
        String t = q.getText();
        return sectionText.startsWith(" umhackathon") && !t.contains("umhackathon") && !t.contains(" um hackathon") && !t.contains(" pekom")
            && (t.contains("hackathon") || t.contains(" fop"));
    }

    /** True if the word is anywhere in this entry. */
    public boolean mentions(String word) {
        return questionText.contains(" " + word) || sectionText.contains(" " + word) || answerText.contains(" " + word);
    }

    @Override
    public String getSource() {
        return "Q" + number;
    }

    @Override
    public String getPromptText() {
        return "[Q" + number + "] " + question + "\n" + getAnswer();
    }

    public int getNumber() { return number; }
    public String getQuestion() { return question; }

    @Override
    public String toJson() {
        return new util.JsonBuilder().put("number", number).put("section", section)
            .put("question", question).put("answer", getAnswer()).toString();
    }
}
