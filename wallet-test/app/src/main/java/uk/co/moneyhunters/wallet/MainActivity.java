package uk.co.moneyhunters.wallet;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView out;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad * 2, pad, pad);

        Button allow = new Button(this);
        allow.setText("Allow notification access");
        allow.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        box.addView(allow);

        out = new TextView(this);
        out.setTextSize(18);
        out.setPadding(0, pad, 0, 0);
        out.setTextIsSelectable(true);
        box.addView(out);

        ScrollView s = new ScrollView(this);
        s.addView(box);
        setContentView(s);
    }

    @Override protected void onResume() {
        super.onResume();
        AlertListener.changed = () -> runOnUiThread(this::show);
        show();
    }

    @Override protected void onPause() {
        AlertListener.changed = null;
        super.onPause();
    }

    private void show() {
        String status = AlertListener.connected ? "Listening: YES" : "Listening: NO. Tap the button and switch it on.";
        String last = AlertListener.last.isEmpty()
                ? "No payment alert yet. Pay once with your phone, then come back here."
                : AlertListener.last;
        out.setText(status + "\n\n" + last + "\n\nNothing is saved or sent.");
    }
}
