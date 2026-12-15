package com.wastetimeprotector;

/**
 * A guarded place with its own daily clock and limit. Pure Java.
 *
 * YouTube keeps the unprefixed store keys of v0.1, so the minutes and the
 * limit already on a phone survive the update.
 */
public enum Zone {
    YOUTUBE("", "YouTube", "", 25, true, true, "A specific video", "A creator I follow"),
    /** Facebook outside Marketplace: the feed, groups, profiles. */
    FACEBOOK("fb_", "Facebook", "FB ", 25, true, true, "Something specific", "A person or a group"),
    /** Facebook Marketplace: more time, no pause, no puzzle. */
    MARKETPLACE("market_", "Marketplace", "Market ", 60, false, false);

    /** Prefix of this zone's keys in the store. */
    public final String keyPrefix;
    public final String label;
    /** Put before the time left on screen; says which of a site's clocks is running. */
    public final String pillTag;
    public final int defaultLimitMin;
    /** Ask "Why are you here?" before a visit. */
    public final boolean pause;
    /** Raising the limit above the default costs solved problems. */
    public final boolean puzzle;
    /** The reasons offered on the pause screen. */
    public final String[] reasons;

    Zone(String keyPrefix, String label, String pillTag, int defaultLimitMin, boolean pause,
         boolean puzzle, String... reasons) {
        this.keyPrefix = keyPrefix;
        this.label = label;
        this.pillTag = pillTag;
        this.defaultLimitMin = defaultLimitMin;
        this.pause = pause;
        this.puzzle = puzzle;
        this.reasons = reasons;
    }
}
