package com.ministry.api.modules.devotions.service;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

@Component
public class RichTextSanitizer {

    private static final Safelist ALLOWED_CONTENT = Safelist.none()
            .addTags("p", "h2", "h3", "h4", "strong", "b", "em", "i", "blockquote", "br",
                    "a", "ul", "ol", "li")
            .addAttributes("a", "href")
            .addProtocols("a", "href", "http", "https")
            .addEnforcedAttribute("a", "rel", "nofollow noopener noreferrer");

    public String sanitize(String html) {
        return Jsoup.clean(html, ALLOWED_CONTENT).trim();
    }
}
