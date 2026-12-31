package top.newrain.dayguide;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Iterator;
import java.util.function.Predicate;

/** A Monday-first weekly template or a contiguous range of dated tasks. */
final class Plan {
    static final int SLOTS = 3;
    final LocalDate first;
    final LocalDate last;
    private final JSONArray times;
    private final JSONArray week;
    private final JSONObject days;

    Plan(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        times = root.getJSONArray("times");
        if (times.length() != SLOTS) throw new JSONException("Expected three times");
        for (int i = 0; i < SLOTS; i++) LocalTime.parse(times.getString(i));

        week = root.optJSONArray("week");
        days = root.optJSONObject("days");
        if ((week == null) == (days == null)) throw new JSONException("Choose either week or days");
        if (week != null) {
            if (week.length() != 7) throw new JSONException("Expected Monday through Sunday");
            for (int i = 0; i < 7; i++) validate(week.getJSONObject(i));
            first = LocalDate.of(1900, 1, 1);
            last = LocalDate.of(2100, 12, 31);
        } else {
            if (days.length() == 0) throw new JSONException("Empty dated plan");
            LocalDate min = LocalDate.MAX;
            LocalDate max = LocalDate.MIN;
            for (Iterator<String> it = days.keys(); it.hasNext();) {
                String key = it.next();
                LocalDate date = LocalDate.parse(key);
                if (date.isBefore(min)) min = date;
                if (date.isAfter(max)) max = date;
                validate(days.getJSONObject(key));
            }
            if (max.toEpochDay() - min.toEpochDay() + 1 != days.length()) {
                throw new JSONException("Missing date in plan");
            }
            first = min;
            last = max;
        }
    }

    private static void validate(JSONObject day) throws JSONException {
        JSONArray tasks = day.getJSONArray("tasks");
        if (tasks.length() != SLOTS) throw new JSONException("Expected three tasks per day");
        for (int i = 0; i < SLOTS; i++) {
            JSONArray task = tasks.getJSONArray(i);
            if (task.length() != 2 || task.getString(0).trim().isEmpty() || task.getString(1).trim().isEmpty()) {
                throw new JSONException("Expected a title and a hint");
            }
        }
    }

    boolean repeatsWeekly() { return week != null; }

    LocalDate clamp(LocalDate day) {
        if (day.isBefore(first)) return first;
        if (day.isAfter(last)) return last;
        return day;
    }

    LocalDate next(long now, ZoneId zone, Predicate<LocalDate> pending) {
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        if (today.isAfter(last)) return null;
        for (LocalDate day = clamp(today); !day.isAfter(last); day = day.plusDays(1)) {
            if (pending.test(day)) return day;
        }
        return null;
    }

    private JSONObject entry(LocalDate day) {
        if (week != null) return week.optJSONObject(day.getDayOfWeek().getValue() - 1);
        return days.optJSONObject(day.toString());
    }

    String theme(LocalDate day) { return entry(day).optString("month"); }
    String time(int slot) { return times.optString(slot); }

    String title(LocalDate day, int slot) {
        return entry(day).optJSONArray("tasks").optJSONArray(slot).optString(0);
    }

    String hint(LocalDate day, int slot) {
        return entry(day).optJSONArray("tasks").optJSONArray(slot).optString(1);
    }
}
