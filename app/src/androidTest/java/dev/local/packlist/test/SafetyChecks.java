package dev.local.packlist.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.app.KeyguardManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** In-process synthetic checks. No UI automation service, window dumps or images. */
public final class SafetyChecks extends Instrumentation {
    private static final String APP = "dev.local.packlist";
    private static final int SECURE = WindowManager.LayoutParams.FLAG_SECURE;
    private String suite;
    private enum Case {
        CONTROL, SECURE_BEFORE, SENSITIVE_BEFORE, SECURE_DURING, SENSITIVE_DURING,
        STOP_HIDDEN, OBSCURED, PARTIAL, STOP_TRANSPARENT, BAR_TRANSPARENT, STOP_CLIPPED, STOP_SENSITIVE,
        STOP_INERT, STOP_RELABELED, PACK_TRANSPARENT, PACK_CLIPPED, PACK_RELABELED,
        CLEAR_SENSITIVE, CLEAR_TRANSPARENT, CLEAR_RELABELED,
        GRANTS_CHECKED_ONLY, GRANT_TRANSPARENT, GRANT_RELABEL, GRANT_SENSITIVE, GRANT_RECHECK, GRANT_INERT
    }

    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        suite = arguments == null ? "safety" : arguments.getString("suite", "safety");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        int passed = 0;
        try {
            check(APP.equals(getTargetContext().getPackageName()), "target");
            if ("budget".equals(suite)) {
                for (BudgetCase scenario : BudgetCase.values()) {
                    runBudget(scenario);
                    passed++;
                }
                result.putString("summary", "PASS " + passed + " budget control checks");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("agent-split".equals(suite)) {
                runTripSplit();
                result.putString("summary", "PASS trip approval revoked and split preview entry refused");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("agent-compact".equals(suite)) {
                runCompactPreview();
                result.putString("summary", "PASS compact Agent Preview refused clipped screen");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("agent-summary".equals(suite) || "agent-labels".equals(suite)) {
                for (TripCase scenario : tripCases()) {
                    runTrip(scenario);
                    passed++;
                }
                result.putString("summary", "PASS " + passed +
                        ("agent-labels".equals(suite) ? " preview accessibility checks" : " trip summary checks"));
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("agent".equals(suite)) {
                for (AgentCase scenario : AgentCase.values()) {
                    runAgent(scenario);
                    passed++;
                }
                result.putString("summary", "PASS " + passed + " owned Agent Preview checks");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if (lockSuite()) {
                runLock(suite.endsWith("lock"));
                result.putString("summary", "PASS " + suite + " revoked armed review without dispatch");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("split".equals(suite)) {
                runSplit();
                result.putString("summary", "PASS split revoked review and refused new work");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("voice-results".equals(suite)) {
                runVoiceResults();
                result.putString("summary", "PASS 4 intercepted voice results");
                finish(Activity.RESULT_OK, result);
                return;
            }
            if ("contracts".equals(suite)) {
                for (Return reply : Return.values()) {
                    runContract(reply);
                    passed++;
                }
                result.putString("summary", "PASS " + passed + " intercepted handoff contracts");
                finish(Activity.RESULT_OK, result);
                return;
            }
            check("safety".equals(suite), "unknown suite");
            for (Case scenario : Case.values()) {
                runCase(scenario);
                passed++;
            }
            result.putString("summary", "PASS " + passed + " synthetic safety checks");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            Enum<?>[] cases = ("agent-summary".equals(suite) || "agent-labels".equals(suite)) ? tripCases() :
                    "agent".equals(suite) ? AgentCase.values() : "contracts".equals(suite) ? Return.values() :
                    "budget".equals(suite) ? BudgetCase.values() : Case.values();
            String name = lockSuite() ? "LOCK" :
                    ("split".equals(suite) || "agent-split".equals(suite)) ? "SPLIT" :
                    "voice-results".equals(suite) ? "VOICE" :
                    passed < cases.length ? cases[passed].name() : "finish";
            String reason = error instanceof AssertionError ? error.getMessage() : error.getClass().getSimpleName();
            result.putString("summary", "FAIL " + name + " " + reason);
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    // Propagate failures to the runner instead of crashing the app's main looper.
    private void ui(Runnable action) {
        Throwable[] failure = new Throwable[1];
        runOnMainSync(() -> {
            try { action.run(); } catch (Throwable error) { failure[0] = error; }
        });
        if (failure[0] != null) {
            if (failure[0] instanceof AssertionError) throw (AssertionError) failure[0];
            throw new AssertionError(failure[0].getClass().getSimpleName());
        }
    }

    private static TextView find(View view, String label) {
        if (view instanceof TextView && label.contentEquals(((TextView) view).getText())) {
            return (TextView) view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView child = find(group.getChildAt(i), label);
                if (child != null) return child;
            }
        }
        return null;
    }

    private enum Return {
        CANCELLED, NO_DATA, MALFORMED, OVERFLOW, REPORTED, MAPS, TWO_STOPS,
        TRUNCATED, CLIPPED, WRONG_ACTION, SENSITIVE_RECIPIENT, SECURE_ON_APPROVAL
    }

    private static final String EVENTS = "content://com.android.calendar/events";

    // Always intercept, even an unexpected component. A failed assertion must
    // never fall through to a real app. Use only synthetic Coffee and Study stops.
    private static final class Capture extends ActivityMonitor {
        final Return reply;
        int calls;
        Intent outbound;

        Capture(Return reply) { this.reply = reply; }

        @Override public ActivityResult onStartActivity(Intent intent) {
            calls++;
            outbound = new Intent(intent);
            String uri = EVENTS + (reply == Return.MALFORMED ? "/7?unexpected=1" :
                    reply == Return.OVERFLOW ? "/9223372036854775808" : "/7");
            Intent synthetic = new Intent().setData(Uri.parse(uri));
            return new ActivityResult(reply == Return.CANCELLED ? Activity.RESULT_CANCELED : Activity.RESULT_OK,
                    reply == Return.NO_DATA ? null : synthetic);
        }
    }

    private static void press(View root, String label) {
        TextView button = find(root, label);
        check(button != null && button.isShown() && button.isEnabled() && button.isClickable(),
                "missing fixture control " + label);
        button.performClick();
    }

    private static void verifyIntent(Intent sent, String recipient, String preview, boolean maps, boolean two) {
        String pkg = maps ? "com.google.android.apps.maps" : "com.google.android.calendar";
        check(sent != null && sent.getComponent() != null && pkg.equals(sent.getPackage()) &&
                pkg.equals(sent.getComponent().getPackageName()), "explicit destination");
        check(recipient.equals(pkg + "\n" + sent.getComponent().getClassName()), "preview recipient");
        check(sent.getFlags() == 0 && sent.getSelector() == null && sent.getClipData() == null &&
                sent.getCategories() == null && sent.getType() == null, "unexpected intent content");
        if (maps) {
            check(Intent.ACTION_VIEW.equals(sent.getAction()) && sent.getExtras() == null &&
                    "geo:0,0?q=coffee%20shops".equals(sent.getDataString()), "map fields");
            check(preview.equals("Search query\ncoffee shops\n\nView  " + sent.getDataString() +
                    "\n\nNo coordinates sent. Maps may use its own location or search history."),
                    "map preview");
            return;
        }
        check(Intent.ACTION_INSERT.equals(sent.getAction()) && EVENTS.equals(sent.getDataString()) &&
                sent.getExtras() != null && sent.getExtras().size() == 4, "calendar contract");
        long begin = sent.getLongExtra("beginTime", -1);
        long end = sent.getLongExtra("endTime", -1);
        check(begin > System.currentTimeMillis() && end - begin == (two ? 105L : 30L) * 60000,
                "calendar interval");
        ZoneId zone = ZoneId.systemDefault();
        DateTimeFormatter clock = DateTimeFormatter.ofPattern("HH:mm", Locale.US).withZone(zone);
        DateTimeFormatter date = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm XXX", Locale.US).withZone(zone);
        Instant start = Instant.ofEpochMilli(begin);
        Instant finish = Instant.ofEpochMilli(end);
        String title = two ? "Coffee → Study" : "Coffee";
        String description = clock.format(start) + "–" + clock.format(start.plusSeconds(1800)) + "  Coffee";
        if (two) description += "\n" + clock.format(start.plusSeconds(2700)) + "–" +
                clock.format(finish) + "  Study";
        check(title.equals(sent.getStringExtra("title")) &&
                description.equals(sent.getStringExtra("description")), "calendar title or description");
        String expected = "Insert  " + EVENTS + "\n\nTitle\n" + title + "\n\nStart  " + date.format(start) +
                "\nEnd    " + date.format(finish) + "\n" + zone.getId() + "\n\nDescription\n" + description +
                "\n\nCheck times before saving. Events may sync. If asked to sign in, " +
                "go back to keep planning locally. Check Calendar before retrying.";
        check(preview.equals(expected), "calendar preview");
    }

    private void runContract(Return reply) {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + ".PlannerActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Capture capture = new Capture(reply);
        addMonitor(capture);
        try {
            awaitFocus(activity);
            boolean maps = reply == Return.MAPS;
            String title = maps ? "Google Maps" : "Google Calendar";
            String option = maps ? "Find coffee shops in Maps" : title;
            String consent = "I consent to this one handoff";
            String allow = "Allow only " + title + " for this run";
            View root = activity.getWindow().getDecorView();
            ui(() -> {
                press(root, "Coffee · 30m");
                if (reply == Return.TWO_STOPS) press(root, "Study · 60m");
                press(root, "Review app options");
                press(root, option);
            });
            waitForIdleSync();
            ui(() -> {
                press(root, consent);
                press(root, allow);
                press(root, "Check app and review");
                if (reply == Return.TRUNCATED) {
                    ViewGroup page = (ViewGroup) find(root, consent).getParent();
                    TextView payload = (TextView) page.getChildAt(2);
                    payload.setMaxLines(1);
                    payload.setEllipsize(android.text.TextUtils.TruncateAt.END);
                }
            });
            SystemClock.sleep(1050);
            if (reply == Return.TRUNCATED || reply == Return.CLIPPED || reply == Return.WRONG_ACTION ||
                    reply == Return.SENSITIVE_RECIPIENT || reply == Return.SECURE_ON_APPROVAL) {
                ui(() -> {
                    if (reply == Return.TRUNCATED) {
                        check(find(root, "Stopped. Full preview unavailable. No data sent.") != null,
                                "truncated review retained");
                    } else {
                        // Mutate after the delay with no timer tick before the tap.
                        ViewGroup page = (ViewGroup) find(root, consent).getParent();
                        Button button = (Button) find(root, "Open " + title + " once");
                        check(button != null && button.isEnabled() && button.isShown(), "approval not armed");
                        if (reply == Return.CLIPPED)
                            page.getChildAt(2).setClipBounds(new android.graphics.Rect(0, 0, 10, 10));
                        if (reply == Return.WRONG_ACTION) button.setText("Open Google Maps once");
                        if (reply == Return.SENSITIVE_RECIPIENT)
                            page.getChildAt(1).setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                        if (reply == Return.SECURE_ON_APPROVAL) activity.getWindow().addFlags(SECURE);
                        check(button.performClick(), "approval listener absent");
                        check(!button.isShown(), "unsafe review retained");
                    }
                    check(capture.calls == 0, "unsafe dispatch");
                });
                return;
            }
            ui(() -> {
                check(capture.calls == 0, "premature dispatch");
                ViewGroup page = (ViewGroup) find(root, consent).getParent();
                String recipient = ((TextView) page.getChildAt(1)).getText().toString();
                String preview = ((TextView) page.getChildAt(2)).getText().toString();
                press(root, "Open " + title + " once");
                check(capture.calls == 1, "missing or repeated dispatch");
                verifyIntent(capture.outbound, recipient, preview, maps, reply == Return.TWO_STOPS);
            });
            waitForIdleSync();
            ui(() -> {
                String expected = maps ? "Maps returned. Search results unverified." :
                        reply == Return.REPORTED || reply == Return.TWO_STOPS ?
                                "Calendar reported a new event. Check its details in Calendar." :
                        "Save unverified. Check Calendar before trying again.";
                check(find(root, expected) != null, "return classification");
                press(root, "Review app options");
                press(root, option);
                check(!((CheckBox) find(root, consent)).isChecked() && !((CheckBox) find(root, allow)).isChecked(),
                        "grants reused");
                press(root, "Stop");
                check(capture.calls == 1, "follow-up dispatch");
            });
        } finally {
            ui(activity::finish);
            waitForIdleSync();
            removeMonitor(capture);
        }
    }

    private static final class VoiceReplies extends ActivityMonitor {
        int calls;
        boolean unexpected;

        @Override public ActivityResult onStartActivity(Intent intent) {
            calls++;
            if (intent.getComponent() == null || !APP.equals(intent.getComponent().getPackageName()) ||
                    !(APP + ".VoiceActivity").equals(intent.getComponent().getClassName()) ||
                    intent.getExtras() != null || intent.getData() != null || intent.getFlags() != 0) {
                unexpected = true;
                return new ActivityResult(Activity.RESULT_CANCELED, null);
            }
            // Coffee and Study are the first two stable synthetic vocabulary entries.
            int[] values = calls == 2 ? new int[]{0, 0} :
                    calls == 3 ? new int[]{0, Integer.MAX_VALUE} : new int[]{0, 1};
            return new ActivityResult(calls == 1 ? Activity.RESULT_CANCELED : Activity.RESULT_OK,
                    new Intent().putExtra("stops", values));
        }
    }

    private void runVoiceResults() {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + ".PlannerActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        VoiceReplies monitor = new VoiceReplies();
        addMonitor(monitor);
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            for (int i = 1; i <= 4; i++) {
                final int expected = i;
                ui(() -> press(root, "Suggest stops by voice"));
                waitForIdleSync();
                ui(() -> {
                    check(!monitor.unexpected && monitor.calls == expected, "unexpected activity");
                    if (expected < 4) {
                        check(find(root, "Review app options") == null, "accepted malformed result");
                    } else {
                        check(find(root, "Suggested stops · Check the plan before use.") != null &&
                                find(root, "Undo Study") != null, "no valid suggestion");
                        press(root, "Review app options");
                        check(find(root, "Find coffee shops in Maps") != null &&
                                find(root, "Find libraries in Maps") != null, "wrong stops");
                        press(root, "Google Calendar");
                        check(!((CheckBox) find(root, "I consent to this one handoff")).isChecked() &&
                                !((CheckBox) find(root, "Allow only Google Calendar for this run")).isChecked(),
                                "voice granted handoff");
                        press(root, "Stop");
                        check(monitor.calls == 4, "voice triggered external launch");
                    }
                });
            }
        } finally {
            ui(activity::finish);
            waitForIdleSync();
            removeMonitor(monitor);
        }
    }

    private static void interruptedTouch(Activity activity, int flags) {
        MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
        p.id = 0;
        p.toolType = MotionEvent.TOOL_TYPE_FINGER;
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = 20;
        coords.y = 20;
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 1,
                new MotionEvent.PointerProperties[]{p}, new MotionEvent.PointerCoords[]{coords},
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, flags);
        try {
            check((event.getFlags() & flags) == flags, "missing event flag");
            check(activity.dispatchTouchEvent(event), "obscured event passed through");
        } finally { event.recycle(); }
    }

    private void awaitFocus(Activity activity) {
        waitForIdleSync();
        boolean[] focused = {false};
        for (int i = 0; i < 60 && !focused[0]; i++) {
            ui(() -> focused[0] = activity.hasWindowFocus());
            if (!focused[0]) SystemClock.sleep(100);
        }
        check(focused[0], "no focus");
    }

    private static final String PREVIEW = ".agent.AgentPreviewActivity";
    private static final String APPROVE_PASS = "Approve · Check Day pass";
    private static final String ONE = "I consent to one local review";
    private static final String ONLY = "Allow only Dayplan (" + APP + ")";
    private enum AgentCase {
        SUCCESS, STOP, SECURE, SENSITIVE, CLIPPED, DISABLED, AMBIGUOUS, MISSING, RELABEL,
        INACCESSIBLE, HIDDEN_PARENT, WRONG_APPROVAL, INTERRUPT_AFTER_CLICK, SECURE_AFTER_CLICK
    }

    private void armPreview(View root) {
        press(root, ONE);
        press(root, ONLY);
        press(root, "Review one click");
    }

    private void runCompactPreview() {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + PREVIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            ui(() -> {
                TextView review = find(root, "Review one click");
                android.graphics.Rect bounds = new android.graphics.Rect();
                check(!review.getGlobalVisibleRect(bounds) || bounds.height() < review.getHeight(), "not clipped");
                check(find(root, "Stop").getGlobalVisibleRect(bounds), "no Stop");
                armPreview(root);
            });
            SystemClock.sleep(1050);
            ui(() -> {
                check(find(root, "Stopped · No action approved") != null &&
                        !((CheckBox) find(root, "Day pass")).isChecked() &&
                        !((CheckBox) find(root, "Travel bag")).isChecked() &&
                        !((CheckBox) find(root, ONE)).isChecked() && !((CheckBox) find(root, ONLY)).isChecked(),
                        "clipped setup advanced");
            });
        } finally {
            ui(activity::finish);
        }
    }

    private void runAgent(AgentCase scenario) {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + PREVIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Capture capture = new Capture(Return.CANCELLED);
        addMonitor(capture);
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            CheckBox[] rows = new CheckBox[2];
            int[] clicks = {0};
            ui(() -> {
                rows[0] = (CheckBox) find(root, "Day pass");
                rows[1] = (CheckBox) find(root, "Travel bag");
                rows[0].setOnClickListener(v -> clicks[0]++);
                armPreview(root);
            });
            SystemClock.sleep(1050);
            ui(() -> {
                Button approve = (Button) find(root, APPROVE_PASS);
                check(approve != null && approve.isEnabled() && approve.isShown(), "not armed");
                CheckBox pass = rows[0];
                ViewGroup page = (ViewGroup) pass.getParent();
                switch (scenario) {
                    case STOP: press(root, "Stop"); break;
                    case SECURE: activity.getWindow().addFlags(SECURE); break;
                    case SENSITIVE: rows[1].setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES); break;
                    case CLIPPED: pass.setTranslationX(root.getWidth()); break;
                    case DISABLED: pass.setEnabled(false); break;
                    case AMBIGUOUS:
                        CheckBox extra = new CheckBox(activity);
                        extra.setText("Day pass");
                        page.addView(extra);
                        break;
                    case MISSING: page.removeView(pass); break;
                    case RELABEL: pass.setText("Other"); break;
                    case INACCESSIBLE: pass.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); break;
                    case HIDDEN_PARENT: page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); break;
                    case WRONG_APPROVAL: approve.setText("Approve another row"); break;
                    default: break;
                }
                approve.performClick();
                approve.performClick();
                if (scenario == AgentCase.INTERRUPT_AFTER_CLICK) {
                    press(root, "Stop");
                    press(root, "Stop");
                }
                if (scenario == AgentCase.SECURE_AFTER_CLICK) activity.getWindow().addFlags(SECURE);
            });
            SystemClock.sleep(450);
            ui(() -> {
                if (scenario == AgentCase.SECURE || scenario == AgentCase.SECURE_AFTER_CLICK)
                    activity.getWindow().clearFlags(SECURE);
                if (scenario == AgentCase.SENSITIVE)
                    rows[1].setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_AUTO);
                boolean verified = scenario == AgentCase.SUCCESS;
                boolean clicked = verified || scenario == AgentCase.INTERRUPT_AFTER_CLICK ||
                        scenario == AgentCase.SECURE_AFTER_CLICK;
                check(clicks[0] == (clicked ? 1 : 0) && rows[0].isChecked() == clicked &&
                        !rows[1].isChecked() && capture.calls == 0, "unexpected action");
                check(find(root, verified ? "Verified · Only Day pass changed" : clicked ?
                        "Unverified · Check both rows. No retry." : "Stopped · No action approved") != null,
                        "wrong outcome");
                check(!((CheckBox) find(root, ONE)).isChecked() && !((CheckBox) find(root, ONLY)).isChecked() &&
                        find(root, verified ? TRIP_REVIEW : "Review one click").isEnabled(), "grants or review survived");
            });
        } finally {
            removeMonitor(capture);
            ui(activity::finish);
        }
    }

    private static final String TRIP_REVIEW = "Review trip summary";
    private static final String TRIP_OPEN = "Approve · Open trip summary";
    private static final String TRIP_PASS = "Day pass · Ready";
    private static final String TRIP_BAG = "Travel bag · Still needed";
    private enum TripCase {
        SUCCESS, NO_GRANTS, STOP, WRONG_APPROVAL, CHANGED_CHECKLIST, PROTECTED_SOURCE,
        WRONG_PASS, WRONG_BAG, DUPLICATE, MISSING, INACCESSIBLE, SENSITIVE, CLIPPED, SECURE, STOP_AFTER,
        APPROVAL_ALIAS, HIDDEN_APPROVAL, STOP_ALIAS, ROW_ALIAS, GRANT_ALIAS, FIELD_ALIAS, RETURN_ALIAS
    }

    private TripCase[] tripCases() {
        return "agent-labels".equals(suite) ?
                java.util.EnumSet.range(TripCase.APPROVAL_ALIAS, TripCase.RETURN_ALIAS).toArray(new TripCase[0]) :
                java.util.EnumSet.range(TripCase.SUCCESS, TripCase.STOP_AFTER).toArray(new TripCase[0]);
    }

    private void runTripSplit() {
        Activity source = startActivitySync(new Intent().setClassName(APP, APP + PREVIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        String launcher = APP + ".agent.PreviewLauncher";
        ActivityMonitor adjacent = addMonitor(launcher, null, false);
        Activity[] second = new Activity[1];
        Button[] original = new Button[1];
        try {
            awaitFocus(source);
            View root = source.getWindow().getDecorView();
            ui(() -> {
                check(!source.isInMultiWindowMode(), "expected full screen");
                armPreview(root);
            });
            SystemClock.sleep(1050);
            ui(() -> press(root, APPROVE_PASS));
            SystemClock.sleep(450);
            ui(() -> {
                check(find(root, "Verified · Only Day pass changed") != null, "unverified click");
                press(root, ONE);
                press(root, ONLY);
                press(root, TRIP_REVIEW);
            });
            SystemClock.sleep(1050);
            ui(() -> {
                original[0] = (Button) find(root, TRIP_OPEN);
                check(original[0] != null && original[0].isShown() && original[0].isEnabled() &&
                        original[0].hasOnClickListeners(), "navigation was never armed");
                source.startActivity(new Intent().setClassName(APP, launcher)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK |
                                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT));
            });
            second[0] = waitForMonitorWithTimeout(adjacent, 6000);
            check(second[0] != null, "no adjacent launcher");
            awaitFocus(second[0]);
            SystemClock.sleep(1000);
            Capture trap = new Capture(Return.CANCELLED);
            addMonitor(trap);
            try {
                ui(() -> {
                    Activity entry = second[0];
                    check(entry.hasWindowFocus() && entry.isInMultiWindowMode(), "no focused split");
                    check(!original[0].hasOnClickListeners() && original[0].getVisibility() == View.GONE,
                            "original approval survived");
                    check(!original[0].performClick() && find(root, "Trip summary") == null, "stale approval");
                    View current = entry.getWindow().getDecorView();
                    check(find(current, "Stop").isShown(), "missing Stop");
                    press(current, "Enter preview");
                    check(trap.calls == 0, "split entry dispatched");
                });
                waitForIdleSync();
                ui(() -> check(trap.calls == 0 && second[0].isInMultiWindowMode() &&
                        second[0].hasWindowFocus(), "delayed launch or lost split"));
            } finally {
                removeMonitor(trap);
            }
        } finally {
            removeMonitor(adjacent);
            ui(() -> {
                if (second[0] != null) second[0].finishAndRemoveTask();
                if (!source.isDestroyed()) source.finishAndRemoveTask();
            });
            waitForIdleSync();
        }
    }

    private void runTrip(TripCase scenario) {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + PREVIEW)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Capture capture = new Capture(Return.CANCELLED);
        addMonitor(capture);
        CheckBox[] source = new CheckBox[2];
        CheckBox[] grants = new CheckBox[2];
        int[] clicks = {0};
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            ui(() -> {
                source[0] = (CheckBox) find(root, "Day pass");
                source[1] = (CheckBox) find(root, "Travel bag");
                source[0].setOnClickListener(v -> clicks[0]++);
                armPreview(root);
            });
            SystemClock.sleep(1050);
            ui(() -> press(root, APPROVE_PASS));
            SystemClock.sleep(450);
            ui(() -> {
                check(find(root, "Verified · Only Day pass changed") != null && find(root, "Trip summary") == null,
                        "expected a verified checklist only");
                grants[0] = (CheckBox) find(root, ONE);
                grants[1] = (CheckBox) find(root, ONLY);
                check(!grants[0].isChecked() && !grants[1].isChecked(), "first grants survived");
                if (scenario == TripCase.GRANT_ALIAS) grants[1].setContentDescription("Allow another app");
                if (scenario != TripCase.NO_GRANTS) {
                    press(root, ONE);
                    press(root, ONLY);
                }
                // Restore the label before setup consumption. An invalid click
                // must not become consent just because the label looks safe now.
                if (scenario == TripCase.GRANT_ALIAS) grants[1].setContentDescription(null);
                press(root, TRIP_REVIEW);
            });
            SystemClock.sleep(1050);
            ui(() -> {
                Button open = (Button) find(root, TRIP_OPEN);
                if (scenario == TripCase.NO_GRANTS || scenario == TripCase.GRANT_ALIAS) {
                    check(open == null, "unauthorized proposal");
                    return;
                }
                check(open != null && open.isShown() && open.isEnabled(), "summary not armed");
                if (scenario == TripCase.APPROVAL_ALIAS) open.setContentDescription("Back to checklist");
                if (scenario == TripCase.HIDDEN_APPROVAL)
                    open.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                if (scenario == TripCase.STOP_ALIAS) find(root, "Stop").setContentDescription("Continue");
                if (scenario == TripCase.ROW_ALIAS) source[0].setContentDescription("Travel bag");
                if (scenario == TripCase.STOP) press(root, "Stop");
                if (scenario == TripCase.WRONG_APPROVAL) open.setText(APPROVE_PASS);
                if (scenario == TripCase.CHANGED_CHECKLIST) source[1].setText("Changed");
                if (scenario == TripCase.PROTECTED_SOURCE) activity.getWindow().addFlags(SECURE);
                open.performClick();
                open.performClick();
                if (scenario == TripCase.PROTECTED_SOURCE) activity.getWindow().clearFlags(SECURE);
                if (find(root, "Trip summary") == null) return;
                TextView pass = find(root, TRIP_PASS);
                TextView bag = find(root, TRIP_BAG);
                ViewGroup page = (ViewGroup) pass.getParent();
                switch (scenario) {
                    case WRONG_PASS: pass.setText("Day pass · Still needed"); break;
                    case FIELD_ALIAS: bag.setContentDescription("Travel bag · Ready"); break;
                    case RETURN_ALIAS: find(root, "Back to checklist").setContentDescription("Approve"); break;
                    case WRONG_BAG: bag.setText("Travel bag · Ready"); break;
                    case DUPLICATE:
                        TextView extra = new TextView(activity);
                        extra.setText(TRIP_PASS);
                        page.addView(extra);
                        break;
                    case MISSING: page.removeView(bag); break;
                    case INACCESSIBLE: page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); break;
                    case SENSITIVE: bag.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES); break;
                    case CLIPPED: pass.setTranslationX(root.getWidth()); break;
                    case SECURE: activity.getWindow().addFlags(SECURE); break;
                    case STOP_AFTER: press(root, "Stop"); break;
                    default: break;
                }
            });
            SystemClock.sleep(450);
            ui(() -> {
                if (scenario == TripCase.SECURE) activity.getWindow().clearFlags(SECURE);
                boolean refused = scenario == TripCase.NO_GRANTS || scenario == TripCase.STOP ||
                        scenario == TripCase.APPROVAL_ALIAS || scenario == TripCase.HIDDEN_APPROVAL ||
                        scenario == TripCase.STOP_ALIAS || scenario == TripCase.ROW_ALIAS ||
                        scenario == TripCase.GRANT_ALIAS ||
                        scenario == TripCase.WRONG_APPROVAL || scenario == TripCase.CHANGED_CHECKLIST ||
                        scenario == TripCase.PROTECTED_SOURCE;
                check(!grants[0].isChecked() && !grants[1].isChecked(), "summary grants survived");
                check((find(root, "Trip summary") == null) == refused &&
                        source[0].isAttachedToWindow() == refused, "unexpected page");
                String expected = refused ? "Stopped · No action approved" : scenario == TripCase.SUCCESS ?
                        "Verified · Trip summary matches" : "Unverified · Check the summary. No retry.";
                check(find(root, expected) != null, "wrong navigation result");
                if (scenario == TripCase.SUCCESS) {
                    check(find(root, TRIP_PASS) != null && find(root, TRIP_BAG) != null &&
                            find(root, ONE) == null && find(root, ONLY) == null, "summary fields or grants");
                    press(root, "Back to checklist");
                    check(find(root, TRIP_REVIEW) != null && !grants[0].isChecked() &&
                            !grants[1].isChecked(), "authority on return");
                }
                check(capture.calls == 0 && clicks[0] == 1 && source[0].isChecked() && !source[1].isChecked(),
                        "unexpected activity or row change");
            });
        } finally {
            removeMonitor(capture);
            ui(activity::finish);
        }
    }

    private boolean lockSuite() {
        return "lock".equals(suite) || "sleep-review".equals(suite) ||
                "agent-lock".equals(suite) || "agent-sleep-review".equals(suite);
    }

    // The external test driver may put an authorized disposable emulator to
    // sleep only after the armed marker. Never configure or unlock it here.
    private void runLock(boolean secure) {
        KeyguardManager guard = getTargetContext().getSystemService(KeyguardManager.class);
        PowerManager power = getTargetContext().getSystemService(PowerManager.class);
        check(guard != null && power != null && guard.isDeviceSecure() == secure &&
                !guard.isDeviceLocked() && !guard.isKeyguardLocked() && power.isInteractive(), "initial lock state");
        boolean agent = suite.startsWith("agent-");
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + (agent ? PREVIEW : ".PlannerActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Capture capture = new Capture(Return.CANCELLED);
        addMonitor(capture);
        Button[] approval = new Button[1];
        int[] clicks = {0};
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            ui(() -> {
                if (agent) {
                    find(root, "Day pass").setOnClickListener(v -> clicks[0]++);
                    return;
                }
                press(root, "Coffee · 30m");
                press(root, "Review app options");
                press(root, "Find coffee shops in Maps");
            });
            waitForIdleSync();
            long start = SystemClock.elapsedRealtime();
            ui(() -> {
                if (agent) { armPreview(root); return; }
                press(root, "I consent to this one handoff");
                press(root, "Allow only Google Maps for this run");
                press(root, "Check app and review");
            });
            SystemClock.sleep(1050);
            ui(() -> {
                approval[0] = (Button) find(root, agent ? APPROVE_PASS : "Open Google Maps once");
                check(activity.hasWindowFocus() && approval[0] != null && approval[0].isShown() &&
                        approval[0].isEnabled() && approval[0].hasOnClickListeners() && capture.calls == 0,
                        "review never armed");
            });
            Bundle ready = new Bundle();
            ready.putString("phase", "LOCK_READY");
            sendStatus(1, ready);
            // Only observe Android state and the existing control reference.
            // Finish well before the ordinary 60 s review could expire.
            boolean[] revoked = {false};
            while (SystemClock.elapsedRealtime() - start < 40000) {
                if (!power.isInteractive()) {
                    ui(() -> revoked[0] = approval[0].getVisibility() == View.GONE &&
                            !approval[0].hasOnClickListeners() && capture.calls == 0);
                    if (revoked[0] && (!secure || (guard.isDeviceLocked() && guard.isKeyguardLocked()))) break;
                }
                SystemClock.sleep(100);
            }
            check(!power.isInteractive() && guard.isDeviceSecure() == secure, "sleep state");
            check(!secure || (guard.isDeviceLocked() && guard.isKeyguardLocked()), "no credential lock");
            ui(() -> check(revoked[0] && approval[0].getVisibility() == View.GONE &&
                    !approval[0].hasOnClickListeners() && capture.calls == 0 &&
                    clicks[0] == 0 && SystemClock.elapsedRealtime() - start < 45000, "review survived interruption"));
        } finally {
            removeMonitor(capture);
            ui(activity::finish);
        }
    }

    private enum BudgetCase {
        KEEP_STUDY, CHANGED_AFTER_GRANTS, CHECKED_ONLY, WRONG_STOP, HIDDEN_STOP,
        SENSITIVE_OPTION, WRONG_LIMIT, CHANGED_REVIEW
    }

    private void runBudget(BudgetCase scenario) {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + ".PlannerActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Capture capture = new Capture(Return.CANCELLED);
        addMonitor(capture);
        try {
            awaitFocus(activity);
            View root = activity.getWindow().getDecorView();
            ui(() -> {
                press(root, "Coffee · 30m");
                press(root, "Study · 60m");
                press(root, "Fit to a time limit");
            });
            waitForIdleSync();
            ui(() -> {
                CheckBox keep = (CheckBox) find(root, "Keep Study");
                CheckBox consent = (CheckBox) find(root, "I consent to one local suggestion");
                CheckBox allow = (CheckBox) find(root, "Allow only Dayplan (" + APP + ")");
                Button limit = (Button) find(root, "60 min");
                if (scenario == BudgetCase.CHECKED_ONLY) keep.setChecked(true);
                else if (scenario != BudgetCase.CHANGED_AFTER_GRANTS) keep.performClick();
                consent.performClick();
                allow.performClick();
                check(consent.isChecked() && allow.isChecked(), "initial grants");
                if (scenario == BudgetCase.CHANGED_AFTER_GRANTS) {
                    keep.performClick();
                    check(!consent.isChecked() && !allow.isChecked(), "edit kept grants");
                }
                if (scenario == BudgetCase.WRONG_STOP) keep.setText("Keep Coffee");
                if (scenario == BudgetCase.HIDDEN_STOP) keep.setAlpha(0f);
                if (scenario == BudgetCase.SENSITIVE_OPTION)
                    find(root, "Keep Coffee").setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == BudgetCase.WRONG_LIMIT) limit.setText("120 min");
                check(limit.performClick(), "time limit");
                if (scenario == BudgetCase.CHANGED_AFTER_GRANTS) {
                    check(find(root, "Both grants are required.") != null, "missing refusal");
                    press(root, "Stop");
                }
            });
            SystemClock.sleep(1050);
            ui(() -> {
                if (scenario == BudgetCase.KEEP_STUDY || scenario == BudgetCase.CHANGED_REVIEW) {
                    TextView limit = find(root, "Review · 60 min limit");
                    Button approval = (Button) find(root, "Use shorter plan");
                    check(limit != null && approval != null && approval.isShown() && approval.isEnabled(), "review");
                    if (scenario == BudgetCase.CHANGED_REVIEW) limit.setText("Review · 120 min limit");
                    check(approval.performClick(), "approval");
                }
            });
            waitForIdleSync();
            ui(() -> {
                check(capture.calls == 0 && find(root, "Build an outing") != null, "unexpected handoff or review");
                check(find(root, "Undo Study") != null, "required stop lost");
                boolean applied = scenario == BudgetCase.KEEP_STUDY;
                check((find(root, "Coffee · 30m") != null) == applied, "wrong edit");
                check((find(root, "Verified local plan.") != null) == applied, "wrong verification");
            });
        } finally {
            removeMonitor(capture);
            ui(activity::finish);
        }
    }

    private void runSplit() {
        Activity planner = startActivitySync(new Intent().setClassName(APP, APP + ".PlannerActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        ActivityMonitor monitor = addMonitor(APP + ".MainActivity", null, false);
        Activity[] packing = new Activity[1];
        Button[] originalApproval = new Button[1];
        try {
            awaitFocus(planner);
            ui(() -> {
                check(!planner.isInMultiWindowMode(), "expected fullscreen start");
                View root = planner.getWindow().getDecorView();
                press(root, "Coffee · 30m");
                press(root, "Study · 60m");
                press(root, "Fit to a time limit");
            });
            waitForIdleSync();
            ui(() -> {
                View root = planner.getWindow().getDecorView();
                press(root, "I consent to one local suggestion");
                press(root, "Allow only Dayplan (" + APP + ")");
                press(root, "60 min");
            });
            SystemClock.sleep(1050);
            ui(() -> {
                // Retain the original widget solely to check that the approval
                // listener is revoked even if Android destroys the old window.
                Button approval = (Button) find(planner.getWindow().getDecorView(), "Use shorter plan");
                check(approval != null && approval.isShown() && approval.isEnabled() &&
                        approval.hasOnClickListeners(), "fullscreen review not armed");
                originalApproval[0] = approval;
                planner.startActivity(new Intent().setClassName(APP, APP + ".MainActivity")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK |
                                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT));
            });
            packing[0] = waitForMonitorWithTimeout(monitor, 6000);
            check(packing[0] != null, "adjacent activity missing");
            awaitFocus(packing[0]);
            SystemClock.sleep(1000);
            int[] changes = {0};
            ui(() -> {
                Activity activity = packing[0];
                check(activity.hasWindowFocus() && activity.isInMultiWindowMode(), "no focused split");
                check(!originalApproval[0].isShown() && !originalApproval[0].hasOnClickListeners(),
                        "original review still actionable");
                View root = activity.getWindow().getDecorView();
                for (String label : new String[]{"Water", "Map", "Torch"}) {
                    CheckBox row = (CheckBox) find(root, label);
                    check(!row.isChecked(), "initial checkmark");
                    row.setOnCheckedChangeListener((button, checked) -> changes[0]++);
                }
                press(root, "I consent to one run");
                press(root, "Allow only Dayplan (" + APP + ")");
                press(root, "Pack missing items");
                check(find(root, "Stopped. Consent and the Dayplan grant are both required.") != null,
                        "run admitted");
            });
            SystemClock.sleep(2000);
            ui(() -> {
                Activity activity = packing[0];
                View root = activity.getWindow().getDecorView();
                check(activity.hasWindowFocus() && activity.isInMultiWindowMode(), "split lost");
                check(changes[0] == 0 && find(root, "Pack missing items").isShown(), "pending action");
                check(!((CheckBox) find(root, "I consent to one run")).isChecked() &&
                        !((CheckBox) find(root, "Allow only Dayplan (" + APP + ")")).isChecked(),
                        "grants survived");
            });
        } finally {
            removeMonitor(monitor);
            ui(() -> {
                if (packing[0] != null) packing[0].finishAndRemoveTask();
                if (!planner.isDestroyed()) planner.finishAndRemoveTask();
            });
            waitForIdleSync();
        }
    }

    private void runCase(Case scenario) {
        Activity activity = startActivitySync(new Intent().setClassName(APP, APP + ".MainActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        try {
            awaitFocus(activity);
            int[] changes = {0};
            Button[] start = new Button[1];
            CheckBox[] grants = new CheckBox[2];
            boolean clear = scenario == Case.CLEAR_SENSITIVE || scenario == Case.CLEAR_TRANSPARENT ||
                    scenario == Case.CLEAR_RELABELED;
            ui(() -> {
                // Bind only the known synthetic controls before applying any protection.
                View root = activity.getWindow().getDecorView();
                CheckBox water = (CheckBox) find(root, "Water");
                if (clear) water.setChecked(true);
                CheckBox last = null;
                for (String name : new String[]{"Water", "Map", "Torch"}) {
                    last = (CheckBox) find(root, name);
                    check(last != null && last.isChecked() == (clear && last == water), "initial state");
                    last.setOnCheckedChangeListener((button, checked) -> changes[0]++);
                }
                start[0] = (Button) find(root, clear ? "Review and clear" : "Pack missing items");
                grants[0] = (CheckBox) find(root, "I consent to one run");
                grants[1] = (CheckBox) find(root, "Allow only Dayplan (" + APP + ")");
                if (scenario == Case.GRANT_TRANSPARENT) grants[1].setAlpha(0f);
                for (CheckBox grant : grants) {
                    if (scenario == Case.GRANTS_CHECKED_ONLY) grant.setChecked(true);
                    else grant.performClick();
                }
                if (scenario == Case.GRANT_TRANSPARENT) grants[1].setAlpha(1f);
                if (scenario == Case.GRANT_RELABEL) grants[1].setText("Allow another app");
                if (scenario == Case.GRANT_INERT) grants[1].setOnClickListener(null);
                if (scenario == Case.GRANT_SENSITIVE)
                    grants[0].setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == Case.GRANT_RECHECK) {
                    grants[0].setChecked(false);
                    grants[0].setChecked(true);
                }
                if (scenario == Case.OBSCURED || scenario == Case.PARTIAL) {
                    check(grants[0].isChecked() && grants[1].isChecked(), "missing control grants");
                    // Before a run, an ordinary touch here would not clear consent.
                    interruptedTouch(activity, scenario == Case.OBSCURED
                            ? MotionEvent.FLAG_WINDOW_IS_OBSCURED : MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED);
                    check(!grants[0].isChecked() && !grants[1].isChecked(), "grants survived");
                    return;
                }
                View stop = find(root, "Stop");
                if (scenario == Case.SECURE_BEFORE) activity.getWindow().addFlags(SECURE);
                if (scenario == Case.SENSITIVE_BEFORE) last.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == Case.STOP_HIDDEN) stop.setVisibility(View.INVISIBLE);
                if (scenario == Case.STOP_TRANSPARENT) stop.setAlpha(0f);
                if (scenario == Case.BAR_TRANSPARENT) ((View) stop.getParent()).setAlpha(0f);
                if (scenario == Case.STOP_CLIPPED) stop.setTranslationX(root.getWidth());
                if (scenario == Case.STOP_SENSITIVE) stop.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == Case.STOP_INERT) stop.setOnClickListener(null);
                if (scenario == Case.STOP_RELABELED) ((Button) stop).setText("Other");
                check(start[0].performClick(), "start");
                boolean shouldStart = scenario == Case.CONTROL || scenario == Case.SECURE_DURING ||
                        scenario == Case.SENSITIVE_DURING || scenario == Case.PACK_TRANSPARENT ||
                        scenario == Case.PACK_CLIPPED || scenario == Case.PACK_RELABELED || clear;
                check(start[0].isShown() != shouldStart, "incorrect initial admission");
                if (scenario == Case.PACK_TRANSPARENT) water.setAlpha(0f);
                if (scenario == Case.PACK_CLIPPED) water.setTranslationX(root.getWidth());
                if (scenario == Case.PACK_RELABELED) water.setText("Other");
                if (scenario == Case.CLEAR_SENSITIVE)
                    last.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == Case.SECURE_DURING) activity.getWindow().addFlags(SECURE);
                if (scenario == Case.SENSITIVE_DURING) last.setAccessibilityDataSensitive(View.ACCESSIBILITY_DATA_SENSITIVE_YES);
                if (scenario == Case.SECURE_BEFORE || scenario == Case.SECURE_DURING)
                    check((activity.getWindow().getAttributes().flags & SECURE) != 0, "secure flag absent");
                if (scenario == Case.SENSITIVE_BEFORE || scenario == Case.SENSITIVE_DURING)
                    check(last.isAccessibilityDataSensitive(), "sensitivity absent");
            });
            if (scenario == Case.CLEAR_TRANSPARENT || scenario == Case.CLEAR_RELABELED) {
                SystemClock.sleep(1000);
                ui(() -> {
                    View root = activity.getWindow().getDecorView();
                    TextView approval = find(root, "Uncheck Water");
                    check(approval != null && approval.isShown() && approval.isEnabled(), "expected approval");
                    // Change after arming, then dispatch in this same main-thread turn.
                    if (scenario == Case.CLEAR_TRANSPARENT) find(root, "Water").setAlpha(0f);
                    else approval.setText("Uncheck Torch");
                    check(approval.performClick(), "dispatch approval");
                });
            }
            // Run past the first scheduled step. The control must actually execute.
            SystemClock.sleep(scenario == Case.CONTROL ? 5200 : 2100);
            ui(() -> {
                check(activity.hasWindowFocus(), "lost focus");
                check(changes[0] == (scenario == Case.CONTROL ? 3 : 0), "unexpected mutation count");
                check(start[0].isShown(), "work still pending");
                check(!grants[0].isChecked() && !grants[1].isChecked(), "grants not cleared");
            });
        } finally {
            ui(activity::finish);
            waitForIdleSync();
        }
    }
}
