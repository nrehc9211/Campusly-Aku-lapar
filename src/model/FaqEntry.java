package model;

import util.TextUtil;

/**
 * One campus FAQ entry used by the campus assistant.
 * campus_info.txt: keyword1,keyword2,...|answer
 */
public class FaqEntry {
    private String keywordText;     // as saved, e.g. "scholarship,biasiswa"
    private String[] keywords;
    private String answer;

    public FaqEntry(String keywordText, String answer) {
        this.keywordText = keywordText;
        this.keywords = TextUtil.splitList(keywordText);
        this.answer = answer;
    }

    /** How many of this entry's keywords appear in the question. 0 = not related. */
    public int matchScore(String question) {
        String q = question.toLowerCase();
        int score = 0;
        for (int i = 0; i < keywords.length; i++) {
            if (q.contains(keywords[i].toLowerCase())) {
                score++;
            }
        }
        return score;
    }

    /** 0 = not related, 1 = sure. An Admin entry matches when one of its keywords is in the question as whole words. */
    public double score(QuestionWords q) {
        for (int i = 0; i < keywords.length; i++) {
            if (q.getText().contains(QuestionWords.normalise(keywords[i])) || keywords[i].charAt(0) > 127 && q.getText().contains(keywords[i])) {
                return 1.01;                    // an Admin answer comes before the built-in guide
            }
        }
        return 0;
    }

    /** Shown under an answer, so students know where it comes from. */
    public String getSource() { return "Campus FAQ"; }

    /** How this entry is written into the AI prompt. */
    public String getPromptText() { return "[Campus FAQ] " + keywordText + "\n" + answer; }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(keywordText, answer);
    }

    public String getKeywordText() { return keywordText; }
    public String getAnswer() { return answer; }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new util.JsonBuilder().putList("keywords", keywords).put("answer", answer)
            .put("sample", answer.startsWith("[SAMPLE")).toString();
    }
}
