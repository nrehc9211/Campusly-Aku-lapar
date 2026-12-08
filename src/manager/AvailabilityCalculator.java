package manager;

import java.time.LocalDate;
import model.CalendarEntry;
import util.JsonBuilder;

/**
 * Works out when people are free, without ever looking at activity names.
 * A week is a 2D array boolean[7][30]: 7 days x 30 half-hour slots from 08:00 to 23:00.
 * true = busy. "Everyone free" = a slot where nobody in the group is busy.
 */
public class AvailabilityCalculator {
    public static final int DAYS = 7;
    public static final int SLOTS = 30;          // 08:00-23:00 in 30-minute slots
    public static final int FIRST_MINUTE = 8 * 60;
    private static final String[] DAY_NAMES = { "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun" };

    private final CalendarManager calendar;

    public AvailabilityCalculator(CalendarManager calendar) {
        this.calendar = calendar;
    }

    /** Busy slots of one person for the week starting weekStart (a Monday). */
    public boolean[][] busyGrid(String userId, LocalDate weekStart) {
        boolean[][] grid = new boolean[DAYS][SLOTS];
        CalendarEntry[] week = calendar.getWeek(userId, false, weekStart);
        for (int i = 0; i < week.length; i++) {
            int day = (int) (LocalDate.parse(week[i].getDate()).toEpochDay() - weekStart.toEpochDay());
            if (day < 0 || day >= DAYS || week[i].isAllDay()) {     // all-day notes do not block teamwork
                continue;
            }
            int from = (week[i].getStartMinutes() - FIRST_MINUTE) / 30;
            int to = (week[i].getEndMinutes() - FIRST_MINUTE + 29) / 30;      // round up
            for (int s = Math.max(from, 0); s < Math.min(to, SLOTS); s++) {
                grid[day][s] = true;
            }
        }
        return grid;
    }

    /** Busy if ANY of the first 'count' people is busy in that slot. */
    public boolean[][] combinedBusy(String[] userIds, int count, LocalDate weekStart) {
        boolean[][] all = new boolean[DAYS][SLOTS];
        for (int p = 0; p < count; p++) {
            boolean[][] g = busyGrid(userIds[p], weekStart);
            for (int d = 0; d < DAYS; d++) {
                for (int s = 0; s < SLOTS; s++) {
                    if (g[d][s]) {
                        all[d][s] = true;
                    }
                }
            }
        }
        return all;
    }

    /** Total free hours in a grid. */
    public static double freeHours(boolean[][] busy) {
        int free = 0;
        for (int d = 0; d < DAYS; d++) {
            for (int s = 0; s < SLOTS; s++) {
                if (!busy[d][s]) {
                    free++;
                }
            }
        }
        return free / 2.0;
    }

    /** The longest 'max' free blocks, in day order, e.g. "Tue 17:00-23:00". */
    public static String[] longestFreeSlots(boolean[][] busy, int max) {
        int[] day = new int[DAYS * SLOTS], from = new int[DAYS * SLOTS], to = new int[DAYS * SLOTS];
        int n = 0;
        for (int d = 0; d < DAYS; d++) {
            int start = -1;
            for (int s = 0; s <= SLOTS; s++) {
                boolean free = s < SLOTS && !busy[d][s];
                if (free && start < 0) {
                    start = s;
                }
                if (!free && start >= 0) {
                    day[n] = d; from[n] = start; to[n] = s; n++;
                    start = -1;
                }
            }
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        for (int i = 0; i < n - 1; i++) {                  // longest first
            for (int j = 0; j < n - 1 - i; j++) {
                if (to[order[j]] - from[order[j]] < to[order[j + 1]] - from[order[j + 1]]) {
                    int t = order[j]; order[j] = order[j + 1]; order[j + 1] = t;
                }
            }
        }
        int k = Math.min(max, n);
        int[] chosen = new int[k];
        for (int i = 0; i < k; i++) {
            chosen[i] = order[i];
        }
        for (int i = 0; i < k - 1; i++) {                  // back to day order
            for (int j = 0; j < k - 1 - i; j++) {
                if (day[chosen[j]] * 100 + from[chosen[j]] > day[chosen[j + 1]] * 100 + from[chosen[j + 1]]) {
                    int t = chosen[j]; chosen[j] = chosen[j + 1]; chosen[j + 1] = t;
                }
            }
        }
        String[] result = new String[k];
        for (int i = 0; i < k; i++) {
            result[i] = DAY_NAMES[day[chosen[i]]] + " " + time(from[chosen[i]]) + "\u2013" + time(to[chosen[i]]);
        }
        return result;
    }

    /** Clock time of a half-hour slot. */
    private static String time(int slot) {
        int m = FIRST_MINUTE + slot * 30;
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    /** Grid as JSON: [[true,false,...],...] (7 rows of 30 values). */
    public static String gridJson(boolean[][] g) {
        StringBuilder sb = new StringBuilder("[");
        for (int d = 0; d < DAYS; d++) {
            if (d > 0) {
                sb.append(',');
            }
            sb.append('[');
            for (int s = 0; s < SLOTS; s++) {
                if (s > 0) {
                    sb.append(',');
                }
                sb.append(g[d][s] ? '1' : '0');
            }
            sb.append(']');
        }
        return sb.append(']').toString();
    }

    /** Summary object used by the Team availability section. */
    public static String summaryJson(boolean[][] busy) {
        return new JsonBuilder().putRaw("busy", gridJson(busy)).put("freeHours", freeHours(busy))
            .putList("longest", longestFreeSlots(busy, 4)).toString();
    }
}
