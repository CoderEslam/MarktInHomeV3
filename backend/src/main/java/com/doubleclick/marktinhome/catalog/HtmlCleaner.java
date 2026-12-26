package com.doubleclick.marktinhome.catalog;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/** Cleans product description HTML: only simple text tags survive, without attributes. */
public final class HtmlCleaner {

    private static final Safelist ALLOWED = Safelist.none()
            .addTags("p", "br", "b", "strong", "i", "em", "u", "s", "ul", "ol", "li");

    private HtmlCleaner() {
    }

    /** Null or blank input gives null. */
    public static String clean(String html) {
        if (html == null || html.isBlank()) {
            return null;
        }
        String cleaned = Jsoup.clean(html, "", ALLOWED, new Document.OutputSettings().prettyPrint(false)).trim();
        return cleaned.isEmpty() ? null : cleaned;
    }
}
