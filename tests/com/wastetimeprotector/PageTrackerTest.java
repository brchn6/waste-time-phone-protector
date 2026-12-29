package com.wastetimeprotector;

import static com.wastetimeprotector.UrlRules.Kind.*;

final class PageTrackerTest {
    static void run() {
        PageTracker p = new PageTracker();
        T.eq("starts off every guarded site", OTHER, p.kind());

        // Brave shows the full address for a moment, then only the host.
        T.eq("marketplace seen", MARKETPLACE, p.read("m.facebook.com/marketplace/"));
        T.eq("bare host after it: still marketplace", MARKETPLACE, p.read("m.facebook.com"));
        T.eq("kind() is the last answer", MARKETPLACE, p.kind());
        T.eq("an item", MARKETPLACE, p.read("m.facebook.com/marketplace/item/1"));
        T.eq("bare host again", MARKETPLACE, p.read("m.facebook.com/"));
        T.eq("another facebook host, bare: same site", MARKETPLACE, p.read("www.facebook.com"));
        T.eq("a feed address ends marketplace", FACEBOOK, p.read("m.facebook.com/groups/1"));
        T.eq("bare host after the feed: facebook", FACEBOOK, p.read("m.facebook.com"));

        // Another site in between drops the memory: a bare Facebook host is the strict zone again.
        p.read("m.facebook.com/marketplace");
        T.eq("left for another site", OTHER, p.read("news.example.com"));
        T.eq("back on a bare facebook host", FACEBOOK, p.read("m.facebook.com"));
        p.read("m.facebook.com/marketplace");
        T.eq("marketplace then youtube", YOUTUBE, p.read("m.youtube.com"));
        T.eq("then a bare facebook host", FACEBOOK, p.read("m.facebook.com"));

        // Pages that are left at once are never remembered: a bare host means the bounce worked.
        T.eq("shorts seen", SHORTS, p.read("m.youtube.com/shorts/x"));
        T.eq("bare host after shorts", YOUTUBE, p.read("m.youtube.com"));
        T.eq("reel seen", REELS, p.read("m.facebook.com/reel/1"));
        T.eq("bare host after a reel", FACEBOOK, p.read("m.facebook.com"));
        p.read("m.facebook.com/marketplace");
        T.eq("a reel opened from marketplace", REELS, p.read("m.facebook.com/reel/2"));
        T.eq("bare host after it: strict", FACEBOOK, p.read("m.facebook.com"));

        T.eq("no reading yet in a new tracker", OTHER, new PageTracker().read(null));
    }
}
