package com.wastetimeprotector;

/**
 * Remembers which page Brave is on, from its address-bar readings. Pure Java.
 *
 * Brave shows the full address only for a moment on each navigation; after
 * that the bar holds just the host. A bare host therefore says "still on this
 * site", not "on its front page". So Marketplace, which has its own clock, is
 * remembered across bare-host readings until an address with a path, or
 * another site, says otherwise. Pages that are left at once (Shorts, Reels)
 * are never remembered: a bare host after them means the bounce worked.
 *
 * Known gap: leaving Marketplace for a page whose address is the bare host
 * itself (Facebook's front page) looks the same as staying, so that page
 * keeps running on the Marketplace clock until the next address with a path.
 */
public final class PageTracker {
    private UrlRules.Kind kind = UrlRules.Kind.OTHER;

    /** Take one address-bar reading; returns the page Brave is on now. */
    public UrlRules.Kind read(String addressBarText) {
        UrlRules.Kind seen = UrlRules.classify(addressBarText);
        boolean stillMarketplace = kind == UrlRules.Kind.MARKETPLACE
                && seen == UrlRules.Kind.FACEBOOK
                && UrlRules.hostOnly(addressBarText);
        if (!stillMarketplace) kind = seen;
        return kind;
    }

    public UrlRules.Kind kind() { return kind; }
}
