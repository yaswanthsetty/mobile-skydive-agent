package dev.local.dayplan.receiver;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;

/** No intent filter, provider, storage or successful result. Only a signed test caller. */
public final class DraftActivity extends Activity {
    private static final String SENDER = "dev.local.dayplan.sender";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        String summary;
        try {
            summary = state == null ? validate() : null;
        } catch (Exception ignored) {
            summary = null;
        }
        if (summary == null) {
            finish();
            return;
        }
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int inset = (int) (48 * getResources().getDisplayMetrics().density);
        panel.setPadding(inset / 2, inset * 2, inset / 2, inset);
        TextView label = new TextView(this);
        label.setTextSize(20);
        label.setText("Test receiver · Fields verified\nNothing saved.\n\n" + summary);
        label.setSaveEnabled(false);
        Button cancel = new Button(this);
        cancel.setText("Cancel draft");
        cancel.setAllCaps(false);
        cancel.setOnClickListener(view -> finish());
        panel.addView(cancel);
        panel.addView(label);
        setContentView(panel);
    }

    @SuppressWarnings("deprecation") // Preserve raw types. Never coerce a missing or malformed timestamp.
    private String validate() throws PackageManager.NameNotFoundException {
        PackageManager pm = getPackageManager();
        if (!SENDER.equals(getCallingPackage()) ||
                !new ComponentName(SENDER, "dev.local.packlist.PlannerActivity").equals(getCallingActivity()) ||
                pm.checkSignatures(SENDER, getPackageName()) != PackageManager.SIGNATURE_MATCH ||
                (pm.getApplicationInfo(SENDER, PackageManager.ApplicationInfoFlags.of(0)).flags &
                        ApplicationInfo.FLAG_TEST_ONLY) == 0) return null;
        Intent message = getIntent();
        if (!Intent.ACTION_INSERT.equals(message.getAction()) ||
                !getComponentName().equals(message.getComponent()) ||
                !getPackageName().equals(message.getPackage()) ||
                !"content://com.android.calendar/events".equals(message.getDataString()) ||
                message.getType() != null || message.getClipData() != null || message.getSelector() != null ||
                message.getCategories() != null || message.getFlags() != 0) return null;
        Bundle extras = message.getExtras();
        if (extras == null || extras.size() != 4) return null;
        Map<String, Object> fields = new HashMap<>();
        for (String key : extras.keySet()) fields.put(key, extras.get(key));
        return DraftFields.verify(fields, ZoneId.systemDefault());
    }
}
