package top.newrain.dayguide;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.Assert.*;

public class PlanTest {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private String weekly() throws Exception {
        return Files.readString(Path.of("src/weekly/assets/plan.json"));
    }

    private long midnight(LocalDate day) {
        return day.atStartOfDay(ZONE).toInstant().toEpochMilli();
    }

    @Test public void weeklyTemplateUsesLocalWeekdaysAcrossNewYear() throws Exception {
        Plan plan = new Plan(weekly());
        LocalDate monday = LocalDate.of(2029, 1, 1);
        assertTrue(plan.repeatsWeekly());
        assertEquals(plan.title(monday.minusWeeks(1), 1), plan.title(monday, 1));
        assertEquals(monday, plan.next(midnight(monday.minusDays(1)), ZONE, day -> !day.isBefore(monday)));
        assertEquals(monday, plan.next(midnight(monday), ZONE, day -> true));
        assertEquals(monday, plan.clamp(monday));
    }

    @Test public void everySlotHasContentOnLeapDay() throws Exception {
        Plan plan = new Plan(weekly());
        LocalDate leap = LocalDate.of(2028, 2, 29);
        for (int slot = 0; slot < Plan.SLOTS; slot++) {
            assertFalse(plan.title(leap, slot).isEmpty());
            assertFalse(plan.hint(leap, slot).isEmpty());
        }
        assertEquals(plan.title(leap, 0), plan.title(leap.plusWeeks(1), 0));
    }

    private JSONObject dated() throws Exception {
        JSONObject source = new JSONObject(weekly());
        JSONObject first = source.getJSONArray("week").getJSONObject(0);
        JSONObject second = source.getJSONArray("week").getJSONObject(1);
        source.remove("week");
        return source.put("days", new JSONObject().put("2028-03-01", second).put("2028-02-29", first));
    }

    @Test public void datedPlansKeepTheirBoundariesAndSkipCompletedDays() throws Exception {
        Plan plan = new Plan(dated().toString());
        LocalDate start = LocalDate.of(2028, 2, 29);
        assertFalse(plan.repeatsWeekly());
        assertEquals(start, plan.clamp(start.minusDays(2)));
        assertEquals(start.plusDays(1), plan.next(midnight(start), ZONE, d -> !d.equals(start)));
        assertNull(plan.next(midnight(start.plusDays(2)), ZONE, d -> true));
        assertNull(plan.next(midnight(start), ZONE, d -> false));
    }

    @Test public void rejectMissingDatesAndMixedFormats() throws Exception {
        JSONObject broken = dated();
        JSONObject entries = broken.getJSONObject("days");
        entries.put("2028-03-03", entries.get("2028-03-01"));
        assertThrows(JSONException.class, () -> new Plan(broken.toString()));
        JSONObject mixed = dated().put("week", new JSONObject(weekly()).getJSONArray("week"));
        assertThrows(JSONException.class, () -> new Plan(mixed.toString()));
    }
}
