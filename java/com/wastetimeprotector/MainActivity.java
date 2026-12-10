package com.wastetimeprotector;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/** Settings screen. Filled in by Task 7. */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText("Waste Time Protector");
        setContentView(t);
    }
}
