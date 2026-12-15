package com.wastetimeprotector;

import static com.wastetimeprotector.UrlRules.Kind.*;
import static com.wastetimeprotector.UrlRules.classify;

final class UrlRulesTest {
    static void run() {
        T.eq("watch", YOUTUBE, classify("https://m.youtube.com/watch?v=abc"));
        T.eq("no scheme", YOUTUBE, classify("m.youtube.com/@creator"));
        T.eq("home", YOUTUBE, classify("youtube.com"));
        T.eq("www upper", YOUTUBE, classify("HTTPS://WWW.YouTube.com/feed/subscriptions"));
        T.eq("short link", YOUTUBE, classify("youtu.be/abc"));
        T.eq("shorts", SHORTS, classify("https://m.youtube.com/shorts/xyz"));
        T.eq("shorts no scheme", SHORTS, classify("youtube.com/shorts/xyz?feature=share"));
        T.eq("shorts root", SHORTS, classify("m.youtube.com/shorts"));
        T.eq("typing search", OTHER, classify("youtube shorts funny"));
        T.eq("partial host", OTHER, classify("m.youtube.co"));
        T.eq("lookalike suffix", OTHER, classify("youtube.com.evil.net/shorts/x"));
        T.eq("lookalike prefix", OTHER, classify("notyoutube.com"));
        T.eq("music", OTHER, classify("music.youtube.com/watch?v=1"));
        T.eq("path mention", OTHER, classify("google.com/search?q=youtube.com/shorts"));
        T.eq("null", OTHER, classify(null));
        T.eq("blank", OTHER, classify("  "));

        // Facebook: the feed, Marketplace (its own clock) and Reels (left at once).
        T.eq("fb bare host", FACEBOOK, classify("m.facebook.com"));
        T.eq("fb www group", FACEBOOK, classify("https://www.facebook.com/groups/123"));
        T.eq("fb short host", FACEBOOK, classify("fb.com/someone"));
        T.eq("fb video link", FACEBOOK, classify("fb.watch/abc"));
        T.eq("marketplace", MARKETPLACE, classify("facebook.com/marketplace"));
        T.eq("marketplace item", MARKETPLACE, classify("m.facebook.com/marketplace/item/123/?ref=feed"));
        T.eq("marketplace query", MARKETPLACE, classify("https://M.Facebook.com/marketplace?query=bike"));
        T.eq("marketplace lookalike path", FACEBOOK, classify("m.facebook.com/marketplaces"));
        T.eq("reel", REELS, classify("m.facebook.com/reel/123"));
        T.eq("reels feed", REELS, classify("www.facebook.com/reels/"));
        T.eq("reel lookalike path", FACEBOOK, classify("m.facebook.com/reelsmith"));
        T.eq("fb developer docs are work", OTHER, classify("developers.facebook.com/docs"));
        T.eq("messenger", OTHER, classify("www.messenger.com"));
        T.eq("fb lookalike suffix", OTHER, classify("facebook.com.evil.net/marketplace"));
        T.eq("fb lookalike prefix", OTHER, classify("notfacebook.com"));
        T.eq("shorts path on facebook is just facebook", FACEBOOK, classify("m.facebook.com/shorts/x"));
        T.eq("marketplace path on youtube is just youtube", YOUTUBE, classify("m.youtube.com/marketplace"));

        // What each kind means for the guard.
        T.eq("shorts run on the youtube clock", Zone.YOUTUBE, SHORTS.zone);
        T.eq("reels run on the facebook clock", Zone.FACEBOOK, REELS.zone);
        T.eq("marketplace has its own clock", Zone.MARKETPLACE, MARKETPLACE.zone);
        T.eq("other pages have no clock", null, OTHER.zone);
        T.ok("shorts and reels are left at once", SHORTS.bounce && REELS.bounce);
        T.ok("the rest is not", !YOUTUBE.bounce && !FACEBOOK.bounce && !MARKETPLACE.bounce && !OTHER.bounce);

        // A bare host: what Brave's bar shows most of the time.
        T.ok("bare host", UrlRules.hostOnly("m.facebook.com"));
        T.ok("bare host with scheme", UrlRules.hostOnly("https://m.facebook.com"));
        T.ok("root slash is still bare", UrlRules.hostOnly("m.youtube.com/"));
        T.ok("a path is not bare", !UrlRules.hostOnly("m.facebook.com/marketplace"));
        T.ok("a query is not bare", !UrlRules.hostOnly("m.facebook.com/?ref=1"));
        T.ok("search words are not a host", !UrlRules.hostOnly("facebook marketplace"));
        T.ok("null is not a host", !UrlRules.hostOnly(null));
    }
}
