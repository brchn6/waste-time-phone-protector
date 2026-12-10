package com.wastetimeprotector;

import java.util.Locale;
import java.util.Set;

/** Classifies Brave's address-bar text. Pure Java: unit-tested on the desktop. */
public final class UrlRules {
    public enum Kind { NOT_YOUTUBE, YOUTUBE, SHORTS }

    private static final Set<String> HOSTS =
            Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "youtu.be");

    private UrlRules() { }

    public static Kind classify(String addressBarText) {
        if (addressBarText == null) return Kind.NOT_YOUTUBE;
        String s = addressBarText.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return Kind.NOT_YOUTUBE;
        // While typing, the bar holds search words, not an address.
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) return Kind.NOT_YOUTUBE;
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
        if (!HOSTS.contains(host)) return Kind.NOT_YOUTUBE;

        String path = s.substring(end);
        if (path.equals("/shorts") || path.startsWith("/shorts/")
                || path.startsWith("/shorts?") || path.startsWith("/shorts#")) {
            return Kind.SHORTS;
        }
        return Kind.YOUTUBE;
    }
}
