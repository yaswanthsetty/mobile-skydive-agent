package dev.local.mobileagent.test;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.Switch;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

/** Synthetic in-process checks only. Never reads a different application. */
public final class SafetyChecks extends Instrumentation {
    private static final String APP = "dev.local.mobileagent";
    private static final String CONSENT = "I consent to one action";
    private static final String GRANT = "Allow only " + APP;
    private static final String APPROVE = "Approve once · Turn on Highlight";
    private static final String DETAILS = "Turn on Highlight · Local test panel\n" + APP;
    private enum Case { SUCCESS, STOP, MISSING_CONSENT, NO_GRANT, HIDDEN_STOP, CLIPPED,
        SENSITIVE, SECURE, FOCUS_CALLBACK, ALTERED, INACCESSIBLE, AFTER_CLICK }

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }

    @Override public void onStart() {
        Bundle result = new Bundle();
        Case running = null;
        try {
            check(APP.equals(getTargetContext().getPackageName()));
            for (Case test : Case.values()) {
                running = test;
                exercise(test);
            }
            result.putString("summary", "PASS " + Case.values().length + " owned mobile agent checks");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable failure) {
            result.putString("summary", "FAIL " + running);
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private void ui(Runnable block) throws Exception {
        FutureTask<Void> task = new FutureTask<>(block, null);
        runOnMainSync(task);
        task.get();
        waitForIdleSync();
    }

    private static void collect(View v, String text, List<TextView> found) {
        if (v instanceof TextView && text.contentEquals(((TextView)v).getText())) found.add((TextView)v);
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)v;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), text, found);
        }
    }

    private static TextView one(Activity a, String text) {
        List<TextView> hits = new ArrayList<>();
        collect(a.getWindow().getDecorView(), text, hits);
        check(hits.size() == 1);
        return hits.get(0);
    }

    private static void visible(TextView v) {
        Rect bounds = new Rect();
        check(v.isShown() && v.isEnabled() && v.getAlpha() == 1f && v.getContentDescription() == null &&
            v.getGlobalVisibleRect(bounds) && bounds.width() == v.getWidth() && bounds.height() == v.getHeight());
    }

    private void click(Activity a, String label) throws Exception {
        ui(() -> {
            TextView v = one(a, label);
            check(a.hasWindowFocus());
            visible(v);
            check(v.isClickable() && v.performClick());
        });
    }

    private void exercise(Case scenario) throws Exception {
        Activity a = startActivitySync(new Intent().setClassName(APP, APP + ".ui.ReviewActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        int[] clicks = {0};
        try {
            waitForIdleSync();
            SystemClock.sleep(400);
            ui(() -> {
                check(a.hasWindowFocus());
                visible(one(a, DETAILS));
                TextView stop = one(a, "Stop");
                visible(stop);
                check(stop.isClickable() && stop.hasOnClickListeners());
                Switch target = (Switch)one(a, "Highlight");
                visible(target);
                check(!target.isChecked());
                target.setOnClickListener(v -> clicks[0]++);
                visible(one(a, "Reference"));
            });
            if (scenario != Case.MISSING_CONSENT) click(a, CONSENT);
            if (scenario != Case.NO_GRANT) click(a, GRANT);
            click(a, "Review action");
            SystemClock.sleep(950);
            boolean armed = scenario != Case.MISSING_CONSENT && scenario != Case.NO_GRANT;
            if (armed) {
                ui(() -> {
                    TextView approve = one(a, APPROVE);
                    visible(approve);
                    switch (scenario) {
                        case HIDDEN_STOP: one(a, "Stop").setAlpha(0f); break;
                        case CLIPPED: one(a, "Reference").setClipBounds(new Rect(0,0,2,2)); break;
                        case SECURE: a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); break;
                        case SENSITIVE: one(a, "Highlight").setAccessibilityDataSensitive(
                            View.ACCESSIBILITY_DATA_SENSITIVE_YES); break;
                        case FOCUS_CALLBACK: a.onWindowFocusChanged(false); break;
                        case ALTERED: one(a, DETAILS).setText("Different operation"); break;
                        case INACCESSIBLE: approve.setContentDescription("Different action"); break;
                        case STOP: one(a, "Stop").performClick(); break;
                        default: break;
                    }
                    approve.performClick();
                    if (scenario == Case.AFTER_CLICK) one(a, "Reference").setText("Unexpected");
                    if (scenario == Case.SUCCESS) {
                        check(!approve.isEnabled() && clicks[0] == 1);
                        // Still in the click callback's frame. Success requires a later layout read.
                        visible(one(a, "Review · 60 seconds"));
                        approve.performClick();
                        check(clicks[0] == 1);
                    }
                });
            }
            SystemClock.sleep(350);
            ui(() -> {
                boolean issued = scenario == Case.SUCCESS || scenario == Case.AFTER_CLICK;
                check(clicks[0] == (issued ? 1 : 0));
                check(((Switch)one(a, "Highlight")).isChecked() == issued);
                check(!((CheckBox)one(a, CONSENT)).isChecked() && !((CheckBox)one(a, GRANT)).isChecked());
                check(!one(a, APPROVE).isShown());
                if (scenario == Case.SUCCESS) {
                    visible(one(a, "Verified locally"));
                    visible(one(a, "Reference"));
                }
                if (scenario == Case.AFTER_CLICK) visible(one(a, "Unverified · Check the panel"));
            });
        } finally { ui(a::finish); }
    }
}
