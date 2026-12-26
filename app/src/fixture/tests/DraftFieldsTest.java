package dev.local.dayplan.receiver;

import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

public final class DraftFieldsTest {
    private static final ZoneId UTC = ZoneId.of("UTC");

    private static void rejected(Map<String, Object> draft) {
        if (DraftFields.verify(draft, UTC) != null) throw new AssertionError("unexpected acceptance");
    }

    public static void main(String[] args) {
        long start = Instant.parse("2035-01-15T09:00:00Z").toEpochMilli();
        for (boolean two : new boolean[]{false, true}) {
            Map<String, Object> draft = Map.of(
                    "title", two ? "Coffee → Study" : "Coffee",
                    "description", two ? "09:00–09:30  Coffee\n09:45–10:45  Study" : "09:00–09:30  Coffee",
                    "beginTime", start, "endTime", start + (two ? 6300000 : 1800000));
            if (DraftFields.verify(draft, UTC) == null ||
                    DraftFields.verify(draft, ZoneId.of("Asia/Kolkata")) != null)
                throw new AssertionError("time zone");
            for (String key : draft.keySet()) {
                Map<String, Object> copy = new HashMap<>(draft);
                copy.remove(key);
                rejected(copy);
                copy.put(key, null);
                rejected(copy);
                copy.put(key, draft.get(key) instanceof Long ? draft.get(key).toString() : 0L);
                rejected(copy);
                copy.put(key, draft.get(key) instanceof Long ? (Long) draft.get(key) + 1 : draft.get(key) + " ");
                rejected(copy);
            }
            Map<String, Object> expanded = new HashMap<>(draft);
            expanded.put("attendees", "unexpected");
            rejected(expanded);
        }
        System.out.println("PASS receiver field oracle, 2 exact drafts and 36 rejections");
    }
}
