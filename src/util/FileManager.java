package util;

import exception.SaveFailedException;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * The only class that touches the txt files directly.
 * Reading uses Scanner(File) and writing uses PrintWriter, like WIX1002 Week 9-10.
 * All paths are relative to the project folder, so run the program from there.
 */
public class FileManager {

    public static final String DATA_DIR = "data";
    public static final String OUTPUT_DIR = "output";

    public static final String USERS_FILE = DATA_DIR + "/users.txt";
    public static final String POSTS_FILE = DATA_DIR + "/posts.txt";
    public static final String REQUESTS_FILE = DATA_DIR + "/join_requests.txt";
    public static final String RESUMES_FILE = DATA_DIR + "/resumes.txt";
    public static final String RESUME_ENTRIES_FILE = DATA_DIR + "/resume_entries.txt";
    public static final String COURSES_FILE = DATA_DIR + "/courses.txt";
    public static final String CLASSES_FILE = DATA_DIR + "/classes.txt";
    public static final String ASSIGNMENTS_FILE = DATA_DIR + "/assignments.txt";
    public static final String SPECTRUM_IMPORT_FILE = DATA_DIR + "/spectrum_import.txt";
    public static final String CAMPUS_INFO_FILE = DATA_DIR + "/campus_info.txt";
    public static final String CAMPUS_GUIDE_FILE = DATA_DIR + "/campus_guide.txt";
    public static final String LOCKS_FILE = DATA_DIR + "/locks.txt";
    public static final String RETIRED_IDS_FILE = DATA_DIR + "/retired_ids.txt";
    public static final String MESSAGES_FILE = DATA_DIR + "/messages.txt";
    public static final String TICKETS_FILE = DATA_DIR + "/tickets.txt";
    public static final String BANNED_WORDS_FILE = DATA_DIR + "/banned_words.txt";
    public static final String AI_LOG_FILE = DATA_DIR + "/ai_log.txt";
    public static final String REPORT_FILE = DATA_DIR + "/report.txt";
    public static final String EVENTS_FILE = DATA_DIR + "/events.txt";
    public static final String CALENDAR_FILE = DATA_DIR + "/calendar.txt";
    public static final String CHAT_FILE = DATA_DIR + "/chat_history.txt";
    public static final String UPLOADS_DIR = "uploads";
    public static final String CONFIG_FILE = "config.txt";          // holds the API keys: never submit or upload
    public static final String OTP_OUTBOX_FILE = OUTPUT_DIR + "/otp_outbox.txt";

    /**
     * Reads every line of a file into a String array.
     * Empty lines and lines starting with '#' (comments) are skipped.
     * A missing file returns an empty array (first run of the program).
     * We do not know the number of lines in advance, so the array grows by
     * copying into a bigger array, the same idea ArrayList uses inside.
     */
    public static String[] readLines(String path) {
        return read(path, false);
    }

    /** Like readLines, but keeps comments and empty lines (used to change config.txt without losing them). */
    public static String[] readAllLines(String path) {
        return read(path, true);
    }

    /** Reads the file line by line with Scanner. */
    private static String[] read(String path, boolean keepAll) {
        File file = new File(path);
        if (!file.exists()) {
            return new String[0];
        }
        String[] lines = new String[16];
        int count = 0;
        try (Scanner in = new Scanner(file, "UTF-8")) {
            while (in.hasNextLine()) {
                String line = in.nextLine();
                if (count == 0 && line.startsWith("\ufeff")) {
                    line = line.substring(1);       // remove Notepad's hidden BOM character
                }
                if (!keepAll && (line.trim().isEmpty() || line.startsWith("#"))) {
                    continue;
                }
                if (count == lines.length) {
                    lines = grow(lines);
                }
                lines[count] = line;
                count++;
            }
        } catch (FileNotFoundException e) {
            return new String[0];
        }
        String[] result = new String[count];
        for (int i = 0; i < count; i++) {
            result[i] = lines[i];
        }
        return result;
    }

    /** Makes a new array twice as big and copies the old items into it. */
    private static String[] grow(String[] old) {
        String[] bigger = new String[old.length * 2];
        for (int i = 0; i < old.length; i++) {
            bigger[i] = old[i];
        }
        return bigger;
    }

    /** Overwrites the whole file with the first 'count' lines of the array.
     *  Throws SaveFailedException when the write fails, so callers can tell the
     *  user instead of silently losing the change. */
    public static void writeLines(String path, String[] lines, int count) throws SaveFailedException {
        makeParentFolder(path);
        try (PrintWriter out = new PrintWriter(new File(path), "UTF-8")) {
            for (int i = 0; i < count; i++) {
                out.println(lines[i]);
            }
            if (out.checkError()) {                 // PrintWriter hides IO errors
                throw new SaveFailedException("Could not save " + path + " (write failed).");
            }
        } catch (IOException e) {
            throw new SaveFailedException("Could not save " + path + ": " + e.getMessage());
        }
    }

    /** Adds one line at the end of a file (used for logs). */
    public static void appendLine(String path, String line) throws SaveFailedException {
        makeParentFolder(path);
        try (PrintWriter out = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(path, true), StandardCharsets.UTF_8))) {
            out.println(line);
            if (out.checkError()) {
                throw new SaveFailedException("Could not write " + path + " (write failed).");
            }
        } catch (IOException e) {
            throw new SaveFailedException("Could not write " + path + ": " + e.getMessage());
        }
    }

    /** Writes free text (report, generated resume) to a file. */
    public static void writeText(String path, String text) throws SaveFailedException {
        makeParentFolder(path);
        try (PrintWriter out = new PrintWriter(new File(path), "UTF-8")) {
            out.print(text);
            if (out.checkError()) {
                throw new SaveFailedException("Could not save " + path + " (write failed).");
            }
        } catch (IOException e) {
            throw new SaveFailedException("Could not save " + path + ": " + e.getMessage());
        }
    }

    /** True if the file is there. */
    public static boolean exists(String path) {
        return new File(path).exists();
    }

    /** Creates the folder of a file if it is missing. */
    private static void makeParentFolder(String path) {
        File parent = new File(path).getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
    }
}
