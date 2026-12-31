package top.newrain.dayguide;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.Locale;

final class Schedule {
    static final String[] NAMES = {"早间安排", "傍晚行动", "睡前收尾"};
    static final int COUNT = Plan.SLOTS;
    private static Plan cached;
    final Plan template;
    private final SharedPreferences prefs;

    Schedule(Context context) {
        prefs = context.getSharedPreferences("plan", Context.MODE_PRIVATE);
        if (cached == null) {
            try (InputStream stream = context.getAssets().open("plan.json")) {
                cached = new Plan(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException | JSONException e) {
                throw new IllegalStateException("无法读取内置日程", e);
            }
        }
        template = cached;
    }

    static String key(LocalDate day, int slot) {
        return day + "/" + slot;
    }

    String theme(LocalDate day) {
        return template.theme(day);
    }

    String title(LocalDate day, int slot) {
        return prefs.getString("text:" + key(day, slot), template.title(day, slot));
    }

    String hint(LocalDate day, int slot) {
        if (prefs.contains("text:" + key(day, slot))) return "这是你为今天选的事。先做五分钟，完成后打勾。";
        return template.hint(day, slot);
    }

    void rename(LocalDate day, int slot, String text) {
        String name = "text:" + key(day, slot);
        SharedPreferences.Editor edit = prefs.edit();
        if (text.isEmpty() || text.equals(template.title(day, slot))) edit.remove(name);
        else edit.putString(name, text);
        edit.apply();
    }

    boolean done(LocalDate day, int slot) {
        return prefs.getBoolean("done:" + key(day, slot), false);
    }

    int total(LocalDate day) {
        int result = 0;
        for (int i = 0; i < COUNT; i++) if (done(day, i)) result++;
        return result;
    }

    void complete(LocalDate day, int slot, boolean value) {
        String key = key(day, slot);
        prefs.edit().putBoolean("done:" + key, value).remove("later:" + key).apply();
    }

    String time(int slot) {
        return prefs.getString("time:" + slot, template.time(slot));
    }

    void changeTime(int slot, int hour, int minutes) {
        prefs.edit().putString("time:" + slot, String.format(Locale.ROOT, "%02d:%02d", hour, minutes))
                .remove("later:" + key(LocalDate.now(), slot)).apply();
    }

    boolean enabled(int slot) {
        return prefs.getBoolean("enabled:" + slot, true);
    }

    void enable(int slot, boolean on) {
        prefs.edit().putBoolean("enabled:" + slot, on).apply();
    }

    long later(LocalDate day, int slot) {
        return prefs.getLong("later:" + key(day, slot), 0);
    }

    void postpone(LocalDate day, int slot) {
        prefs.edit().putLong("later:" + key(day, slot), System.currentTimeMillis() + 600000).apply();
    }

    long trigger(LocalDate day, int slot) {
        long later = later(day, slot);
        if (later > 0) return later;
        return ZonedDateTime.of(day, LocalTime.parse(time(slot)), ZoneId.systemDefault())
                .toInstant().toEpochMilli();
    }

    LocalDate next(int slot, long now) {
        if (!enabled(slot)) return null;
        return template.next(now, ZoneId.systemDefault(),
                day -> !done(day, slot) && trigger(day, slot) > now);
    }
}
