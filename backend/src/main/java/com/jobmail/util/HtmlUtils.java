package com.jobmail.util;

import java.util.regex.Pattern;

public final class HtmlUtils {

    private static final Pattern BLOCK_END = Pattern.compile("(?i)</(p|div|ul|ol|h[1-6])>|<br\\s*/?>");
    private static final Pattern LIST_ITEM = Pattern.compile("(?i)<li[^>]*>");
    private static final Pattern LIST_ITEM_END = Pattern.compile("(?i)</li>");
    private static final Pattern STYLE_BLOCK = Pattern.compile("(?is)<(style|head)[^>]*>.*?</\\1>");
    private static final Pattern TAG = Pattern.compile("<[^>]+>");
    private static final Pattern SPACES = Pattern.compile("[ \\t]+");
    private static final Pattern BLANK_LINES = Pattern.compile("(\\s*\\n){3,}");

    private HtmlUtils() {
    }

    /** Escapes values that are inserted into HTML so a stray '&lt;' or '&amp;' cannot break the markup. */
    public static String escape(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /** Rough plain-text rendering, used for the text/plain alternative part and the dry-run preview. */
    public static String toPlainText(String html) {
        String text = STYLE_BLOCK.matcher(html).replaceAll("");
        text = LIST_ITEM.matcher(text).replaceAll("• ");
        text = LIST_ITEM_END.matcher(text).replaceAll("\n");
        text = BLOCK_END.matcher(text).replaceAll("\n\n");
        text = TAG.matcher(text).replaceAll("");
        text = text.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
        text = SPACES.matcher(text).replaceAll(" ");
        text = text.replaceAll("(?m)^ +| +$", "");
        text = BLANK_LINES.matcher(text).replaceAll("\n\n");
        return text.strip();
    }
}
