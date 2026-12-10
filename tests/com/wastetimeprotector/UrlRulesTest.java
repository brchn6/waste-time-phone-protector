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
        T.eq("typing search", NOT_YOUTUBE, classify("youtube shorts funny"));
        T.eq("partial host", NOT_YOUTUBE, classify("m.youtube.co"));
        T.eq("lookalike suffix", NOT_YOUTUBE, classify("youtube.com.evil.net/shorts/x"));
        T.eq("lookalike prefix", NOT_YOUTUBE, classify("notyoutube.com"));
        T.eq("music", NOT_YOUTUBE, classify("music.youtube.com/watch?v=1"));
        T.eq("path mention", NOT_YOUTUBE, classify("google.com/search?q=youtube.com/shorts"));
        T.eq("null", NOT_YOUTUBE, classify(null));
        T.eq("blank", NOT_YOUTUBE, classify("  "));
    }
}
