package com.wastetimeprotector;

import android.accessibilityservice.AccessibilityService;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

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
    private Overlays overlays;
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
        overlays = new Overlays(this);
        instance = this;
        handler.post(tick);
        Log.i(TAG, "service connected");
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        if (overlays != null) overlays.hideAll();
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getPackageName() == null || !BRAVE.contentEquals(e.getPackageName())) return;
        readUrlBar();
    }

    @Override public void onInterrupt() { }

    /** Root of the topmost app window. Ignores our own overlays and system UI. */
    private AccessibilityNodeInfo topAppRoot() {
        AccessibilityWindowInfo best = null;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            if (best == null || w.getLayer() > best.getLayer()) best = w;
        }
        return best == null ? null : best.getRoot();
    }

    private static boolean isBrave(AccessibilityNodeInfo root) {
        return root != null && root.getPackageName() != null
                && BRAVE.contentEquals(root.getPackageName());
    }

    private void readUrlBar() {
        AccessibilityNodeInfo root = topAppRoot();
        if (!isBrave(root)) return;
        List<AccessibilityNodeInfo> bars = root.findAccessibilityNodeInfosByViewId(URL_BAR);
        if (bars != null && !bars.isEmpty()) {
            CharSequence t = bars.get(0).getText();
            // Never take the text while Bar is typing in the bar.
            if (t != null && t.length() > 0 && !bars.get(0).isFocused()) {
                lastUrl = t.toString();
            }
        }
    }

    private void onTick() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        boolean onTop = screenOn && isBrave(topAppRoot());
        if (onTop) readUrlBar();
        UrlRules.Kind kind = UrlRules.classify(lastUrl);
        LocalDate today = LocalDate.now();
        GuardBrain.Action a = brain.tick(screenOn, onTop, kind, System.currentTimeMillis(), today);
        if (a != lastAction) {
            Log.i(TAG, "action " + a + " used=" + budget.usedSeconds(today));
        }
        apply(a, today);
        lastAction = a;
    }

    private void apply(GuardBrain.Action a, LocalDate today) {
        switch (a) {
            case NONE:
                overlays.hideAll();
                break;
            case COUNT:
                overlays.showPill(budget.remainingSeconds(today));
                break;
            case SHOW_PAUSE:
                overlays.showPause(budget.remainingSeconds(today) / 60,
                        () -> brain.pauseAnswered(System.currentTimeMillis()),
                        this::goHome);
                break;
            case SHOW_LOCK:
                overlays.showLock(this::goHome);
                break;
            case LEAVE_SHORTS:
                if (lastAction != GuardBrain.Action.LEAVE_SHORTS) {
                    overlays.hideAll();
                    performGlobalAction(GLOBAL_ACTION_BACK);
                } else {
                    overlays.showShorts(this::goHome);
                }
                break;
        }
    }

    private void goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME);
    }
}
