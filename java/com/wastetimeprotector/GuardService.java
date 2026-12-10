package com.wastetimeprotector;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.time.LocalDate;
import java.util.List;

/**
 * Watches YouTube in Brave. Reads Brave's address bar on events, ticks once a
 * second, and applies what GuardBrain decides. Never logs addresses.
 */
public class GuardService extends AccessibilityService {
    static final String TAG = "WasteTime";
    static final String BRAVE = "com.brave.browser";
    static final String URL_BAR = BRAVE + ":id/url_bar";

    static volatile GuardService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Budget budget;
    private GuardBrain brain;
    private String lastUrl = null;
    private GuardBrain.Action lastAction = null;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            onTick();
            handler.postDelayed(this, 1000);
        }
    };

    static Budget budget() {
        GuardService s = instance;
        return s == null ? null : s.budget;
    }

    @Override
    protected void onServiceConnected() {
        budget = new Budget(new PrefsStore(this));
        brain = new GuardBrain(budget);
        instance = this;
        handler.post(tick);
        Log.i(TAG, "service connected");
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null || !BRAVE.contentEquals(e.getPackageName())) return;
        readUrlBar();
    }

    @Override public void onInterrupt() { }

    private void readUrlBar() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null
                || !BRAVE.contentEquals(root.getPackageName())) return;
        List<AccessibilityNodeInfo> bars = root.findAccessibilityNodeInfosByViewId(URL_BAR);
        if (bars != null && !bars.isEmpty()) {
            CharSequence t = bars.get(0).getText();
            // Never take the text while Bar is typing in the bar.
            if (t != null && t.length() > 0 && !bars.get(0).isFocused()) {
                lastUrl = t.toString();
            }
        }
    }

    private boolean braveOnTop() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        return root != null && root.getPackageName() != null
                && BRAVE.contentEquals(root.getPackageName());
    }

    private void onTick() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        boolean onTop = screenOn && braveOnTop();
        if (onTop) readUrlBar();
        UrlRules.Kind kind = UrlRules.classify(lastUrl);
        GuardBrain.Action a = brain.tick(screenOn, onTop, kind,
                System.currentTimeMillis(), LocalDate.now());
        if (a != lastAction) {
            Log.i(TAG, "action " + a + " used=" + budget.usedSeconds(LocalDate.now()));
            lastAction = a;
        }
        apply(a);
    }

    /** Filled by Task 6 with overlays. */
    void apply(GuardBrain.Action a) {
        if (a == GuardBrain.Action.LEAVE_SHORTS && a != lastActionApplied) {
            performGlobalAction(GLOBAL_ACTION_BACK);
        }
        lastActionApplied = a;
    }
    private GuardBrain.Action lastActionApplied = null;
}
