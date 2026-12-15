package com.wastetimeprotector;

import java.time.LocalDate;
import java.util.EnumMap;

/**
 * Decides, once a second, what the service should do. Pure Java: no Android
 * calls, so every rule is unit-tested on the desktop.
 *
 * Each zone (YouTube, Facebook, Marketplace) has its own clock, its own pass
 * and its own stays; at most one zone is on screen at a time.
 *
 * Order of rules: off every zone, or typing in the address bar -> NONE;
 * Shorts or Reels -> BOUNCE; a lock or pause is due but this stay is younger
 * than the grace -> GRACE; the zone is locked -> SHOW_LOCK; the zone asks why
 * and this visit has no pass -> SHOW_PAUSE; otherwise count a second.
 */
public final class GuardBrain {
    public enum Action { NONE, COUNT, GRACE, SHOW_PAUSE, SHOW_LOCK, BOUNCE }

    public static final long PAUSE_GAP_MS = 300_000;
    /**
     * No lock or pause in the first seconds of a stay in a zone, so a stale
     * tab can be left when Brave opens on it. Grace is never counted.
     */
    public static final long GRACE_MS = 5_000;

    /** What the brain remembers about Bar's stays in one zone. */
    private static final class Stay {
        boolean here = false;
        boolean everHere = false;
        long lastHereMs = 0;
        long arrivedMs = 0;
        boolean passed = false;
        LocalDate passDay = null;
    }

    private final Budgets budgets;
    private final EnumMap<Zone, Stay> stays = new EnumMap<>(Zone.class);
    private Zone zone = null;
    private LocalDate lastDay = null;
    private boolean pauseShowing = false;

    public GuardBrain(Budgets budgets) {
        this.budgets = budgets;
        for (Zone z : Zone.values()) stays.put(z, new Stay());
    }

    /**
     * @param typingAddress the address bar is focused: Bar is on his way to
     *                      another page, so this is not time in any zone
     */
    public Action tick(boolean screenOn, boolean braveOnTop, boolean typingAddress,
                       UrlRules.Kind kind, long nowMs, LocalDate today) {
        lastDay = today;
        zone = screenOn && braveOnTop && !typingAddress ? kind.zone : null;
        for (Zone z : Zone.values()) {
            Stay other = stays.get(z);
            if (z != zone && other.here) {
                other.here = false;
                other.lastHereMs = nowMs;
            }
        }
        if (zone == null) {
            pauseShowing = false;
            return Action.NONE;
        }
        Stay stay = stays.get(zone);
        if (!stay.here) {
            stay.here = true;
            stay.arrivedMs = nowMs;
            if (!stay.everHere || nowMs - stay.lastHereMs > PAUSE_GAP_MS) stay.passed = false;
            stay.everHere = true;
        }
        if (!today.equals(stay.passDay)) stay.passed = false;

        if (kind.bounce) return Action.BOUNCE;
        Budget budget = budgets.get(zone);
        boolean locked = budget.isLocked(today);
        boolean askWhy = zone.pause && !stay.passed;
        if ((locked || askWhy) && graceSecondsLeft(nowMs) > 0) {
            pauseShowing = false;
            return Action.GRACE;
        }
        if (locked) { pauseShowing = false; return Action.SHOW_LOCK; }
        if (askWhy) { pauseShowing = true; return Action.SHOW_PAUSE; }
        pauseShowing = false;
        budget.addSecond(today);
        return Action.COUNT;
    }

    /** Bar gave a reason on the pause screen: let this visit to the zone through. */
    public void pauseAnswered(long nowMs) {
        if (zone == null) return;
        Stay stay = stays.get(zone);
        stay.passed = true;
        stay.passDay = lastDay;
        pauseShowing = false;
    }

    public boolean pauseShowing() { return pauseShowing; }

    /** The zone on screen at the last tick, or null. */
    public Zone zone() { return zone; }

    /** Whole seconds of grace left in this stay; 0 once it is over or off every zone. */
    public int graceSecondsLeft(long nowMs) {
        if (zone == null) return 0;
        long left = stays.get(zone).arrivedMs + GRACE_MS - nowMs;
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }
}
