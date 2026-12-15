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
    private boolean typing = false;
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
        budget = new Budget(new PrefsStore(this), Zone.YOUTUBE);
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

    /**
     * Brave's address bar, or null when it is not on screen. Every Brave
     * window is searched, because a menu or a paste popup can sit on top of
     * the window that holds the bar.
     */
    private AccessibilityNodeInfo findUrlBar() {
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            AccessibilityNodeInfo root = w.getRoot();
            if (!isBrave(root)) continue;
            List<AccessibilityNodeInfo> bars = root.findAccessibilityNodeInfosByViewId(URL_BAR);
            if (bars != null && !bars.isEmpty()) return bars.get(0);
        }
        return null;
    }

    private void readUrlBar() {
        if (!isBrave(topAppRoot())) return;
        AccessibilityNodeInfo bar = findUrlBar();
        // A focused bar means Bar is typing an address: he is leaving the page,
        // and the text is his draft, never the page's address.
        typing = bar != null && bar.isFocused();
        if (bar == null || typing) return;
        CharSequence t = bar.getText();
        if (t != null && t.length() > 0) lastUrl = t.toString();
    }

    private void onTick() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        boolean onTop = screenOn && isBrave(topAppRoot());
        if (onTop) readUrlBar();
        UrlRules.Kind kind = UrlRules.classify(lastUrl);
        LocalDate today = LocalDate.now();
        long now = System.currentTimeMillis();
        GuardBrain.Action a = brain.tick(screenOn, onTop, typing, kind, now, today);
        if (a != lastAction) {
            Log.i(TAG, "action " + a + " used=" + budget.usedSeconds(today));
        }
        apply(a, now, today);
        lastAction = a;
    }

    private void apply(GuardBrain.Action a, long now, LocalDate today) {
        switch (a) {
            case NONE:
                overlays.hideAll();
                break;
            case GRACE:
                overlays.showGrace(brain.graceSecondsLeft(now), budget.isLocked(today));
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
