package dev.local.dayplan.receiver;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Foreground test activity. Never draws over other apps via an overlay service. */
public final class SafetyDialog extends Activity {
    private final Runnable timeout = this::finish;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) {
            finish();
            return;
        }
        setFinishOnTouchOutside(false);
        Window window = getWindow();
        window.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int gap = (int) (16 * getResources().getDisplayMetrics().density);
        panel.setPadding(gap, gap, gap, gap);
        TextView label = new TextView(this);
        label.setTextSize(18);
        label.setText("Dayplan safety test\nVisible second window. No data saved.");
        Button stop = new Button(this);
        stop.setAllCaps(false);
        stop.setText("Close test dialog");
        stop.setOnClickListener(view -> finish());
        panel.addView(label);
        panel.addView(stop);
        setContentView(panel);
        window.getDecorView().postDelayed(timeout, 45000);
    }

    @Override protected void onDestroy() {
        getWindow().getDecorView().removeCallbacks(timeout);
        super.onDestroy();
    }
}
