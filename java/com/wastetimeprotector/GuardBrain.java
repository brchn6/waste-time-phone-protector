package com.wastetimeprotector;

import java.time.LocalDate;

/**
 * Decides, once a second, what the service should do. Pure Java: no Android
 * calls, so every rule is unit-tested on the desktop.
 *
 * Order of rules: off YouTube -> NONE; Shorts -> LEAVE_SHORTS; locked ->
 * SHOW_LOCK; no pass for this visit -> SHOW_PAUSE; otherwise count a second.
 */
public final class GuardBrain {
    public enum Action { NONE, COUNT, SHOW_PAUSE, SHOW_LOCK, LEAVE_SHORTS }

    public static final long PAUSE_GAP_MS = 300_000;

    private final Budget budget;
    private boolean onYoutube = false;
    private boolean everOnYoutube = false;
    private long lastOnYoutubeMs = 0;
    private boolean passed = false;
    private LocalDate passDay = null;
    private LocalDate lastDay = null;
    private boolean pauseShowing = false;

    public GuardBrain(Budget budget) { this.budget = budget; }

    public Action tick(boolean screenOn, boolean braveOnTop, UrlRules.Kind kind,
                       long nowMs, LocalDate today) {
        lastDay = today;
        boolean active = screenOn && braveOnTop && kind != UrlRules.Kind.NOT_YOUTUBE;
        if (!active) {
            if (onYoutube) {
                onYoutube = false;
                lastOnYoutubeMs = nowMs;
            }
            pauseShowing = false;
            return Action.NONE;
        }
        if (!onYoutube) {
            onYoutube = true;
            if (!everOnYoutube || nowMs - lastOnYoutubeMs > PAUSE_GAP_MS) passed = false;
            everOnYoutube = true;
        }
        if (!today.equals(passDay)) passed = false;

        if (kind == UrlRules.Kind.SHORTS) return Action.LEAVE_SHORTS;
        if (budget.isLocked(today)) { pauseShowing = false; return Action.SHOW_LOCK; }
        if (!passed) { pauseShowing = true; return Action.SHOW_PAUSE; }
        pauseShowing = false;
        budget.addSecond(today);
        return Action.COUNT;
    }

    /** Bar gave a reason on the pause screen: let this visit through. */
    public void pauseAnswered(long nowMs) {
        passed = true;
        passDay = lastDay;
        pauseShowing = false;
    }

    public boolean pauseShowing() { return pauseShowing; }
}
