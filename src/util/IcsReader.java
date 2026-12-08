package util;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Reads the events of an iCalendar (.ics) text with String methods only.
 * Repeating events (RRULE) are written out day by day between two dates.
 * Result: parallel arrays titles / dates / starts / ends with one counter. All times are Malaysia time.
 * An all-day event is stored as 00:00-23:59.
 */
public class IcsReader {
    public static final int MAX_EVENTS = 1000;
    private static final int MAX_OVERRIDES = 2000;
    private static final ZoneId MALAYSIA = ZoneId.of("Asia/Kuala_Lumpur");
    private static final String[] DAY_CODES = { "MO", "TU", "WE", "TH", "FR", "SA", "SU" };

    private final LocalDate from;
    private final LocalDate to;
    private final String[] titles = new String[MAX_EVENTS];
    private final String[] dates = new String[MAX_EVENTS];
    private final String[] starts = new String[MAX_EVENTS];
    private final String[] ends = new String[MAX_EVENTS];
    private int count = 0;
    private final String[] overrides = new String[MAX_OVERRIDES];   // uid + "|" + original date of a changed repeat
    private int overrideCount = 0;

    public IcsReader(String text, LocalDate from, LocalDate to) {
        this.from = from;
        this.to = to;
        String[] lines = unfold(text);
        for (int pass = 1; pass <= 2; pass++) {          // 1: find changed repeats, 2: read every event
            int begin = -1;
            for (int i = 0; i < lines.length && lines[i] != null; i++) {
                if (lines[i].equals("BEGIN:VEVENT")) {
                    begin = i;
                } else if (lines[i].equals("END:VEVENT") && begin != -1) {
                    try {
                        if (pass == 1) {
                            readOverride(lines, begin, i);
                        } else {
                            readEvent(lines, begin, i);
                        }
                    } catch (DateTimeException | NumberFormatException | StringIndexOutOfBoundsException e) {
                        // one broken event must not stop the others
                    }
                    begin = -1;
                }
            }
        }
    }

    public int getCount() { return count; }
    public String getTitle(int i) { return titles[i]; }
    public String getDate(int i) { return dates[i]; }
    public String getStart(int i) { return starts[i]; }
    public String getEnd(int i) { return ends[i]; }

    /** A line that starts with a space continues the line before it. */
    private static String[] unfold(String text) {
        String[] raw = text.replace("\r", "").split("\n");
        String[] lines = new String[raw.length];
        int n = 0;
        for (int i = 0; i < raw.length; i++) {
            if ((raw[i].startsWith(" ") || raw[i].startsWith("\t")) && n > 0) {
                lines[n - 1] += raw[i].substring(1);
            } else {
                lines[n] = raw[i].trim();
                n++;
            }
        }
        return lines;
    }

    /** The line of a property (NAME:... or NAME;PARAM=...:...) directly inside this event, or "". */
    private static String find(String[] lines, int begin, int end, String name) {
        boolean inAlarm = false;
        for (int i = begin + 1; i < end; i++) {
            if (lines[i].equals("BEGIN:VALARM")) {
                inAlarm = true;
            } else if (lines[i].equals("END:VALARM")) {
                inAlarm = false;
            } else if (!inAlarm && (lines[i].startsWith(name + ":") || lines[i].startsWith(name + ";"))) {
                return lines[i];
            }
        }
        return "";
    }

    /** The part of a line after the colon. */
    private static String value(String line) {
        return line.substring(line.indexOf(':') + 1).trim();
    }

    private static boolean isDateOnly(String line) {
        return value(line).length() == 8;
    }

    /** 20261214T090000Z, 20261214T170000 (with TZID) or 20261214 as Malaysia time. */
    private static LocalDateTime time(String line, String v) {
        LocalDate d = LocalDate.of(Integer.parseInt(v.substring(0, 4)), Integer.parseInt(v.substring(4, 6)),
            Integer.parseInt(v.substring(6, 8)));
        if (v.length() == 8) {
            return d.atStartOfDay();
        }
        LocalDateTime t = d.atTime(Integer.parseInt(v.substring(9, 11)), Integer.parseInt(v.substring(11, 13)));
        ZoneId zone = MALAYSIA;
        int tz = line.indexOf("TZID=");
        if (v.endsWith("Z")) {
            zone = ZoneId.of("UTC");
        } else if (tz != -1 && tz < line.indexOf(':')) {
            String name = line.substring(tz + 5, line.indexOf(':'));
            if (name.indexOf(';') != -1) {
                name = name.substring(0, name.indexOf(';'));
            }
            try {
                zone = ZoneId.of(name.replace("\"", ""));
            } catch (DateTimeException e) {
                zone = MALAYSIA;                          // unknown zone name
            }
        }
        return t.atZone(zone).withZoneSameInstant(MALAYSIA).toLocalDateTime();
    }

    /** Remembers a changed occurrence of a repeating event. */
    private void readOverride(String[] lines, int begin, int end) {
        String r = find(lines, begin, end, "RECURRENCE-ID");
        if (!r.isEmpty() && overrideCount < MAX_OVERRIDES) {
            overrides[overrideCount] = find(lines, begin, end, "UID") + "|" + time(r, value(r)).toLocalDate();
            overrideCount++;
        }
    }

    /** True if this occurrence was changed and is stored separately. */
    private boolean isOverridden(String uid, LocalDate d) {
        for (int i = 0; i < overrideCount; i++) {
            if (overrides[i].equals(uid + "|" + d)) {
                return true;
            }
        }
        return false;
    }

    /** True if the repeat on this day was deleted (EXDATE lines). */
    private static boolean isExcluded(String[] lines, int begin, int end, LocalDate d) {
        for (int i = begin + 1; i < end; i++) {
            if (lines[i].startsWith("EXDATE")) {
                String[] v = value(lines[i]).split(",");
                for (int k = 0; k < v.length; k++) {
                    if (time(lines[i], v[k].trim()).toLocalDate().equals(d)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** One part of the repeat rule, e.g. FREQ. */
    private static String rule(String rrule, String name) {
        String[] parts = rrule.split(";");
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].startsWith(name + "=")) {
                return parts[i].substring(name.length() + 1);
            }
        }
        return "";
    }

    /** Reads one event and writes out its repeats. */
    private void readEvent(String[] lines, int begin, int end) {
        String startLine = find(lines, begin, end, "DTSTART");
        if (startLine.isEmpty() || find(lines, begin, end, "STATUS").equals("STATUS:CANCELLED")) {
            return;
        }
        boolean allDay = isDateOnly(startLine);
        LocalDateTime s = time(startLine, value(startLine));
        String endLine = find(lines, begin, end, "DTEND");
        LocalDateTime e = endLine.isEmpty() ? (allDay ? s.plusDays(1) : s.plusHours(1)) : time(endLine, value(endLine));
        String title = value(find(lines, begin, end, "SUMMARY")).replace("\\,", ",").replace("\\;", ";")
            .replace("\\n", " ").replace("\\N", " ").replace("\\\\", "\\").trim();
        title = title.isEmpty() ? "(No title)" : title.length() > 80 ? title.substring(0, 80) : title;
        String rruleLine = find(lines, begin, end, "RRULE");
        if (rruleLine.isEmpty()) {
            addSpan(title, s, e, allDay);
            return;
        }
        String r = value(rruleLine);
        String uid = find(lines, begin, end, "UID");
        int interval = rule(r, "INTERVAL").isEmpty() ? 1 : Math.max(1, Integer.parseInt(rule(r, "INTERVAL")));
        int left = rule(r, "COUNT").isEmpty() ? Integer.MAX_VALUE : Integer.parseInt(rule(r, "COUNT"));
        LocalDate last = to;
        if (!rule(r, "UNTIL").isEmpty()) {
            LocalDate until = time(rruleLine, rule(r, "UNTIL")).toLocalDate();
            last = until.isBefore(to) ? until : to;
        }
        long length = ChronoUnit.MINUTES.between(s, e);
        LocalDate first = s.toLocalDate();
        for (LocalDate d = first; !d.isAfter(last) && left > 0; d = d.plusDays(1)) {
            if (!matches(r, first, d, interval)) {
                continue;
            }
            left--;
            if (d.isBefore(from.minusDays(1)) || isExcluded(lines, begin, end, d) || isOverridden(uid, d)) {
                continue;
            }
            LocalDateTime start = d.atTime(s.toLocalTime());
            addSpan(title, start, start.plusMinutes(length), allDay);
        }
    }

    /** Does a repeating event that began on 'first' happen on day d? (DAILY, WEEKLY, MONTHLY, YEARLY) */
    private static boolean matches(String r, LocalDate first, LocalDate d, int interval) {
        String freq = rule(r, "FREQ");
        String byDay = rule(r, "BYDAY");
        if (freq.equals("DAILY")) {
            return ChronoUnit.DAYS.between(first, d) % interval == 0 && (byDay.isEmpty() || hasDay(byDay, d));
        }
        if (freq.equals("WEEKLY")) {
            LocalDate m1 = first.minusDays(first.getDayOfWeek().getValue() - 1);
            LocalDate m2 = d.minusDays(d.getDayOfWeek().getValue() - 1);
            boolean dayOk = byDay.isEmpty() ? d.getDayOfWeek() == first.getDayOfWeek() : hasDay(byDay, d);
            return dayOk && ChronoUnit.WEEKS.between(m1, m2) % interval == 0;
        }
        long months = (d.getYear() - first.getYear()) * 12L + d.getMonthValue() - first.getMonthValue();
        if (freq.equals("MONTHLY")) {
            String byMonthDay = rule(r, "BYMONTHDAY");
            boolean dayOk = !byDay.isEmpty() ? hasDay(byDay, d)
                : byMonthDay.isEmpty() ? d.getDayOfMonth() == first.getDayOfMonth()
                : ("," + byMonthDay + ",").contains("," + d.getDayOfMonth() + ",");
            return dayOk && months % interval == 0;
        }
        return freq.equals("YEARLY") && d.getMonthValue() == first.getMonthValue()
            && d.getDayOfMonth() == first.getDayOfMonth() && (d.getYear() - first.getYear()) % interval == 0;
    }

    /** BYDAY: "MO,WE" (weekdays) or "2TU" / "-1FR" (second Tuesday / last Friday of the month). */
    private static boolean hasDay(String byDay, LocalDate d) {
        String[] parts = byDay.split(",");
        DayOfWeek dow = d.getDayOfWeek();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (!p.endsWith(DAY_CODES[dow.getValue() - 1])) {
                continue;
            }
            String nth = p.substring(0, p.length() - 2);
            int week = (d.getDayOfMonth() - 1) / 7 + 1;
            int fromEnd = (d.lengthOfMonth() - d.getDayOfMonth()) / 7 + 1;
            if (nth.isEmpty() || nth.equals("-" + fromEnd) || nth.replace("+", "").equals(String.valueOf(week))) {
                return true;
            }
        }
        return false;
    }

    /** Stores one event, split at midnight. Days outside from..to are left out. */
    private void addSpan(String title, LocalDateTime s, LocalDateTime e, boolean allDay) {
        LocalDate d = s.toLocalDate().isBefore(from) ? from : s.toLocalDate();
        for (int guard = 0; guard < 400 && !d.isAfter(to) && d.atStartOfDay().isBefore(e); guard++) {
            String a = allDay || d.isAfter(s.toLocalDate()) ? "00:00" : s.toLocalTime().toString().substring(0, 5);
            String b = allDay || e.toLocalDate().isAfter(d) ? "23:59" : e.toLocalTime().toString().substring(0, 5);
            if (b.compareTo(a) > 0 && count < MAX_EVENTS) {
                titles[count] = title;
                dates[count] = d.toString();
                starts[count] = a;
                ends[count] = b;
                count++;
            }
            d = d.plusDays(1);
        }
    }
}
