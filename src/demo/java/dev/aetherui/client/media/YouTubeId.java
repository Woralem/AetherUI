package dev.aetherui.client.media;

import java.net.URI;
import java.util.Set;
import java.util.regex.Pattern;

/** Parse only a video ID. Original URLs, query strings and clipboard contents never reach the process. */
public final class YouTubeId {
    private static final Pattern ID = Pattern.compile("[a-zA-Z0-9_-]{11}");
    private static final Set<String> SITES = Set.of("youtube.com", "www.youtube.com",
        "m.youtube.com", "music.youtube.com", "youtube-nocookie.com", "www.youtube-nocookie.com");

    public static String parse(String source) {
        if (source == null || source.length() > 2048) return null;
        String value = source.strip();
        if (ID.matcher(value).matches()) return value;
        try {
            URI uri = URI.create(value.startsWith("https://") ? value : "https://" + value);
            if (!"https".equals(uri.getScheme()) || uri.getUserInfo() != null || uri.getPort() != -1
                || uri.getHost() == null) return null;
            String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
            String path = uri.getRawPath();
            if ("youtu.be".equals(host)) return valid(path.isEmpty() ? "" : path.substring(1));
            if (!SITES.contains(host)) return null;
            if ("/watch".equals(path) && uri.getRawQuery() != null) {
                for (String pair : uri.getRawQuery().split("&"))
                    if (pair.startsWith("v=")) return valid(pair.substring(2));
            }
            for (String prefix : new String[]{"/embed/", "/shorts/", "/live/"})
                if (path.startsWith(prefix)) return valid(path.substring(prefix.length()));
        } catch (IllegalArgumentException ignored) {}
        return null;
    }

    private static String valid(String text) { return ID.matcher(text).matches() ? text : null; }
    private YouTubeId() {}
}
