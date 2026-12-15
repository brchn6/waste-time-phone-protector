package com.wastetimeprotector;

import java.time.LocalDate;

/**
 * Decides, once a second, what the service should do. Pure Java: no Android
 * calls, so every rule is unit-tested on the desktop.
 *
 * Order of rules: off YouTube, or typing in the address bar -> NONE; Shorts ->
 * LEAVE_SHORTS; a lock or pause is due but this stay is younger than the
 * grace -> GRACE; locked -> SHOW_LOCK; no pass for this visit -> SHOW_PAUSE;
 * otherwise count a second.
 */
public final class GuardBrain {
    public enum Action { NONE, COUNT, GRACE, SHOW_PAUSE, SHOW_LOCK, LEAVE_SHORTS }

    public static final long PAUSE_GAP_MS = 300_000;
    /**
     * No lock or pause in the first seconds of a stay on YouTube, so a stale
     * YouTube tab can be left when Brave opens on it. Grace is never counted.
     */
    public static final long GRACE_MS = 5_000;

    private final Budget budget;
    private boolean onYoutube = false;
    private boolean everOnYoutube = false;
    private long lastOnYoutubeMs = 0;
    private long arrivedMs = 0;
    private boolean passed = false;
    private LocalDate passDay = null;
    private LocalDate lastDay = null;
    private boolean pauseShowing = false;

    public GuardBrain(Budget budget) { this.budget = budget; }

    /**
     * @param typingAddress the address bar is focused: Bar is on his way to
     *                      another page, so this is not time on YouTube
     */
    public Action tick(boolean screenOn, boolean braveOnTop, boolean typingAddress,
                       UrlRules.Kind kind, long nowMs, LocalDate today) {
        lastDay = today;
        boolean active = screenOn && braveOnTop && !typingAddress
                && kind != UrlRules.Kind.NOT_YOUTUBE;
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
            arrivedMs = nowMs;
            if (!everOnYoutube || nowMs - lastOnYoutubeMs > PAUSE_GAP_MS) passed = false;
            everOnYoutube = true;
        }
        if (!today.equals(passDay)) passed = false;

        if (kind == UrlRules.Kind.SHORTS) return Action.LEAVE_SHORTS;
        boolean locked = budget.isLocked(today);
        if ((locked || !passed) && graceSecondsLeft(nowMs) > 0) {
            pauseShowing = false;
            return Action.GRACE;
        }
        if (locked) { pauseShowing = false; return Action.SHOW_LOCK; }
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

    /** Whole seconds of grace left in this stay on YouTube; 0 once it is over or off YouTube. */
    public int graceSecondsLeft(long nowMs) {
        if (!onYoutube) return 0;
        long left = arrivedMs + GRACE_MS - nowMs;
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }
}
