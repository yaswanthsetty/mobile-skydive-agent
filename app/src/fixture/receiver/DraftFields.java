package dev.local.dayplan.receiver;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;

/** Independent oracle. No Dayplan code and no provider access. */
final class DraftFields {
    static String verify(Map<String, ?> fields, ZoneId zone) {
        if (!fields.keySet().equals(Set.of("title", "description", "beginTime", "endTime"))) return null;
        boolean two = "Coffee → Study".equals(fields.get("title"));
        if (!two && !"Coffee".equals(fields.get("title"))) return null;
        String schedule = "09:00–09:30  Coffee" + (two ? "\n09:45–10:45  Study" : "");
        if (!schedule.equals(fields.get("description"))) return null;
        LocalDate day = LocalDate.of(2035, 1, 15);
        long start = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli();
        long end = day.atTime(two ? 10 : 9, two ? 45 : 30).atZone(zone).toInstant().toEpochMilli();
        if (!Long.valueOf(start).equals(fields.get("beginTime")) ||
                !Long.valueOf(end).equals(fields.get("endTime"))) return null;
        return fields.get("title") + "\n" + schedule + "\n" + start + " to " + end + " ms";
    }
}
