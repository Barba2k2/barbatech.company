package com.githisotry.barbatech.company.util;

import java.util.HashMap;
import java.util.Map;

public final class LinkHeaderParser {
    private LinkHeaderParser() {}

    public static Map<String, String> parse(String linkHeader) {
        Map<String, String> rels = new HashMap<>()
        if (linkHeader == null || linkHeader.isBlank()) return rels
        String[] parts = linkHeader.split(",\\s*")
        for (String part : parts) {
            int urlStart = part.indexOf('<')
            int urlEnd = part.indexOf('>')
            int relPos = part.indexOf("rel=\"")
            if (urlStart >= 0 && urlEnd > urlStart && relPos >= 0) {
                String url = part.substring(urlStart + 1, urlEnd).trim()
                String rel = part.substring(relPos + 5, part.indexOf('"', relPos + 5)).trim()
                rels.put(rel, url)
            }
        }
        return rels
    }
}
