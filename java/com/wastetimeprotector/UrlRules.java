package com.wastetimeprotector;

import java.util.Locale;
import java.util.Set;

/** Classifies Brave's address-bar text. Pure Java: unit-tested on the desktop. */
public final class UrlRules {
    public enum Kind {
        OTHER(null, false),
        YOUTUBE(Zone.YOUTUBE, false),
        SHORTS(Zone.YOUTUBE, true),
        FACEBOOK(Zone.FACEBOOK, false),
        REELS(Zone.FACEBOOK, true),
        MARKETPLACE(Zone.MARKETPLACE, false);

        /** The clock this page runs on; null when the page is not guarded. */
        public final Zone zone;
        /** Left at once, budget or not. */
        public final boolean bounce;

        Kind(Zone zone, boolean bounce) {
            this.zone = zone;
            this.bounce = bounce;
        }
    }

    private static final Set<String> YOUTUBE_HOSTS =
            Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be");
    /** Exact hosts only: developers.facebook.com and the like are work, not the feed. */
    private static final Set<String> FACEBOOK_HOSTS =
            Set.of("facebook.com", "www.facebook.com", "m.facebook.com", "mbasic.facebook.com",
                    "touch.facebook.com", "web.facebook.com", "fb.com", "www.fb.com", "fb.watch");

    private UrlRules() { }

    public static Kind classify(String addressBarText) {
        String[] hp = hostAndPath(addressBarText);
        if (hp == null) return Kind.OTHER;
        String host = hp[0], path = hp[1];
        if (YOUTUBE_HOSTS.contains(host)) {
            return under(path, "/shorts") ? Kind.SHORTS : Kind.YOUTUBE;
        }
        if (FACEBOOK_HOSTS.contains(host)) {
            if (under(path, "/reel") || under(path, "/reels")) return Kind.REELS;
            if (under(path, "/marketplace")) return Kind.MARKETPLACE;
            return Kind.FACEBOOK;
        }
        return Kind.OTHER;
    }

    /**
     * True when the text is a host and nothing more. That is what Brave's bar
     * shows most of the time, whatever page of the site is open, so a bare
     * host never proves the site's front page.
     */
    public static boolean hostOnly(String addressBarText) {
        String[] hp = hostAndPath(addressBarText);
        return hp != null && (hp[1].isEmpty() || hp[1].equals("/"));
    }

    /** {host, rest}, lower case, or null when the text is not an address. */
    private static String[] hostAndPath(String addressBarText) {
        if (addressBarText == null) return null;
        String s = addressBarText.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return null;
        // While typing, the bar holds search words, not an address.
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) return null;
        }
        int scheme = s.indexOf("://");
        if (scheme >= 0) s = s.substring(scheme + 3);

        int end = s.length();
        for (char c : new char[] {'/', '?', '#'}) {
            int i = s.indexOf(c);
            if (i >= 0 && i < end) end = i;
        }
        String host = s.substring(0, end);
        int colon = host.indexOf(':');
        if (colon >= 0) host = host.substring(0, colon);
        return new String[] {host, s.substring(end)};
    }

    /** The path is this section or something inside it. */
    private static boolean under(String path, String section) {
        return path.equals(section) || path.startsWith(section + "/")
                || path.startsWith(section + "?") || path.startsWith(section + "#");
    }
}
