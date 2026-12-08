package model;

/**
 * The important words of a student's question, kept in parallel arrays (words[] and weights[]) with a counter.
 * Small words ("the", "how", "my") are left out, common Malay / Chinese / campus words are changed to the
 * English word used in the guide, and FaqManager gives rare words a higher weight.
 */
public class QuestionWords {
    private static final int MAX_WORDS = 60;
    private static final String STOP_WORDS = " a an the is are was were be been am do does did can could will would should shall may might must"
        + " i me my mine we our you your he she it its they them their this that these those there here what when where which who whom why how"
        + " to of in on at by for from with about into and or but if then so as not no yes any some all more most much many also just only"
        + " have has had get got need want know tell please thanks hi hello um universiti malaya university student students"
        + " apa adakah saya boleh macam mana bagaimana di ke dan yang untuk bila kat nak ada ";
    private static final String[][] SAME_MEANING = {
        { "hostel", "residential" }, { "dorm", "residential" }, { "dormitory", "residential" }, { "asrama", "residential" }, { "kolej", "residential" },
        { "exams", "examination" }, { "exam", "examination" }, { "peperiksaan", "examination" }, { "biasiswa", "scholarship" },
        { "perpustakaan", "library" }, { "yuran", "fee" }, { "bas", "bus" }, { "klinik", "clinic" }, { "wifi", "wifi" },
        { "kaunseling", "counselling" }, { "counseling", "counselling" }, { "depressed", "counselling" }, { "konvokesyen", "convocation" },
        { "tarikh", "date" }, { "lulus", "pass" }, { "gagal", "fail" }, { "daftar", "register" }, { "registration", "register" }, { "timetables", "timetable" },
        { "\u5bbf\u820d", "residential" }, { "\u5956\u5b66\u91d1", "scholarship" }, { "\u56fe\u4e66\u9986", "library" }, { "\u5b66\u8d39", "fee" }, { "\u8003\u8bd5", "examination" },
        { "\u5df4\u58eb", "bus" }, { "\u8bca\u6240", "clinic" }, { "\u8f85\u5bfc", "counselling" }, { "\u6bd5\u4e1a", "convocation" }, { "\u6ce8\u518c", "register" }, { "\u7b7e\u8bc1", "visa" },
        { "\u6210\u7ee9", "grade" }, { "\u8bfe\u7a0b", "course" }, { "\u65f6\u95f4\u8868", "timetable" }, { "\u5bc6\u7801", "password" }, { "\u9ed1\u5ba2\u677e", "hackathon" }, { "\u505c\u8f66", "car" }, { "\u9000\u5b66", "withdraw" },
        { "\u501f", "borrow" }, { "\u4e66", "book" }, { "\u7533\u8bf7", "apply" }, { "\u4ed8", "pay" }, { "\u7f34", "pay" }, { "\u5b66\u751f\u8bc1", "matric" }, { "\u533b\u7597", "medical" }, { "\u770b\u533b\u751f", "medical" },
        { "doctor", "medical" }, { "lost", "lose" }, { "lose", "lose" }, { "missed", "miss" }
    };

    private final String[] words = new String[MAX_WORDS];
    private final double[] weights = new double[MAX_WORDS];
    private final String text;
    private int count = 0;

    public QuestionWords(String question) {
        text = normalise(question);
        for (int i = 0; i < SAME_MEANING.length; i++) {          // Chinese words have no spaces around them
            if (SAME_MEANING[i][0].charAt(0) > 127 && question.contains(SAME_MEANING[i][0])) {
                add(SAME_MEANING[i][1]);
            }
        }
        String[] parts = text.trim().split(" ");
        for (int i = 0; i < parts.length; i++) {
            String w = parts[i];
            if (w.isEmpty() || w.charAt(0) > 127 || STOP_WORDS.contains(" " + w + " ")) {
                continue;
            }
            for (int k = 0; k < SAME_MEANING.length; k++) {
                if (SAME_MEANING[k][0].equals(w)) {
                    w = SAME_MEANING[k][1];
                }
            }
            add(stem(w));
        }
    }

    /** "fees" -> "fee", "libraries" -> "librar", so that both forms are found. */
    private static String stem(String w) {
        if (w.length() > 5 && w.endsWith("ies")) {
            return w.substring(0, w.length() - 3);
        }
        if (w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    /** Adds a word once. */
    private void add(String w) {
        for (int i = 0; i < count; i++) {
            if (words[i].equals(w)) {
                return;
            }
        }
        if (count < MAX_WORDS) {
            words[count] = w;
            weights[count] = 1;
            count++;
        }
    }

    /** Lower case, "wi-fi" -> "wifi", every other sign becomes a space, and one space at both ends. */
    public static String normalise(String s) {
        StringBuilder sb = new StringBuilder(" ");
        String lower = s.toLowerCase();
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(c);
            } else if (c != '-' && c != '\'' && c != '\u2019' && sb.charAt(sb.length() - 1) != ' ') {
                sb.append(' ');
            }
        }
        return sb.append(' ').toString().replace("  ", " ");
    }

    public double getTotalWeight() {
        double sum = 0;
        for (int i = 0; i < count; i++) {
            sum += weights[i];
        }
        return sum;
    }

    public String getText() { return text; }
    public int getCount() { return count; }
    public String getWord(int i) { return words[i]; }
    public double getWeight(int i) { return weights[i]; }
    public void setWeight(int i, double w) { weights[i] = w; }
}
