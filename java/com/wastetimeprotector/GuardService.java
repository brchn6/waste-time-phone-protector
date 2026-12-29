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
 * Watches YouTube and Facebook in Brave. Reads Brave's address bar on events,
 * ticks once a second, and applies what GuardBrain decides. Never logs
 * addresses: only the action and the zone's name.
 */
public class GuardService extends AccessibilityService {
    static final String TAG = "WasteTime";
    static final String BRAVE = "com.brave.browser";
    static final String URL_BAR = BRAVE + ":id/url_bar";

    static volatile GuardService instance;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Budgets budgets;
    private GuardBrain brain;
    private Overlays overlays;
    private final PageTracker page = new PageTracker();
    private boolean typing = false;
    private GuardBrain.Action lastAction = null;
    private Zone lastZone = null;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            onTick();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onServiceConnected() {
        budgets = new Budgets(new PrefsStore(this));
        brain = new GuardBrain(budgets);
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
        if (t != null && t.length() > 0) page.read(t.toString());
    }

    private void onTick() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean screenOn = pm != null && pm.isInteractive();
        boolean onTop = screenOn && isBrave(topAppRoot());
        if (onTop) readUrlBar();
        UrlRules.Kind kind = page.kind();
        LocalDate today = LocalDate.now();
        long now = System.currentTimeMillis();
        GuardBrain.Action a = brain.tick(screenOn, onTop, typing, kind, now, today);
        Zone zone = brain.zone();
        if (a != lastAction || zone != lastZone) {
            Log.i(TAG, "action " + a
                    + (zone == null ? "" : " " + zone + " used=" + budgets.get(zone).usedSeconds(today)));
        }
        if (zone != null) apply(a, zone, kind, now, today);
        else overlays.hideAll();
        lastAction = a;
        lastZone = zone;
    }

    private void apply(GuardBrain.Action a, Zone zone, UrlRules.Kind kind, long now, LocalDate today) {
        Budget budget = budgets.get(zone);
        switch (a) {
            case NONE:
                overlays.hideAll();
                break;
            case GRACE:
                overlays.showGrace(brain.graceSecondsLeft(now), budget.isLocked(today));
                break;
            case COUNT:
                int left = budget.remainingSeconds(today);
                int session = brain.sessionSecondsLeft(now);
                // Show whichever ends first: the session or the day's budget.
                overlays.showPill(zone, session >= 0 ? Math.min(session, left) : left);
                break;
            case SHOW_PAUSE:
                overlays.showPause(zone, budget.remainingSeconds(today) / 60,
                        () -> brain.pauseAnswered(System.currentTimeMillis()),
                        why -> brain.pauseAnswered(System.currentTimeMillis(), why),
                        this::goHome);
                break;
            case SHOW_LOCK:
                overlays.showLock(zone, this::goHome);
                break;
            case BOUNCE:
                if (lastAction != GuardBrain.Action.BOUNCE) {
                    overlays.hideAll();
                    performGlobalAction(GLOBAL_ACTION_BACK);
                } else {
                    overlays.showBlocked(kind == UrlRules.Kind.REELS ? "Reels" : "Shorts",
                            zone, this::goHome);
                }
                break;
        }
    }

    private void goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME);
    }
}
