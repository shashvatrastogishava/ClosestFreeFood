package com.example.upennfreefood;

import java.util.*;

/**
 * Fuzzy-matches the raw location string from a FoodEvent to the nearest
 * CampusNode in the graph using keyword rules.
 *
 * Strategy:
 *   1. Normalize both strings (lower-case, collapse whitespace).
 *   2. Check hard-coded alias table first (handles common abbreviations/misspellings).
 *   3. Fall back to substring containment scan over all node display names and IDs.
 *   4. As a last resort, search the raw_text of the message.
 *
 * Returns the best-matching node ID, or null if no match is found.
 */
public class LocationMatcher {

    /** Alias table: normalized location fragment → canonical node ID. */
    private static final Map<String, String> ALIASES;

    static {
        ALIASES = new LinkedHashMap<>();
        // Huntsman
        ALIASES.put("huntsman",          "huntsman");
        ALIASES.put("wawa 38",           "walnut_38th");
        ALIASES.put("38th and spruce",   "walnut_38th");
        ALIASES.put("38th & spruce",     "walnut_38th");
        // Houston
        ALIASES.put("houston",           "houston");
        ALIASES.put("hall of flags",     "houston");
        // Palestra
        ALIASES.put("palestra",          "palestra");
        // Skirkanich / Berger
        ALIASES.put("skirkanich",        "skirkanich");
        ALIASES.put("berger auditorium", "skirkanich");
        ALIASES.put("berger",            "skirkanich");
        // Gutmann
        ALIASES.put("gutmann",           "gutmann");
        ALIASES.put("guttman",           "gutmann");   // common typo
        ALIASES.put("communal kitchen gutmann", "gutmann");
        // LGBT Center
        ALIASES.put("lgbt center",       "lgbt_center");
        ALIASES.put("lgbtq",             "lgbt_center");
        // Steinberg
        ALIASES.put("steinberg",         "steinberg");
        // Du Bois
        ALIASES.put("dubois",            "dubois");
        ALIASES.put("du bois",           "dubois");
        // Van Pelt / Gregory kitchen
        ALIASES.put("van pelt",          "van_pelt");
        ALIASES.put("gregory",           "gregory");
        // Wilcaf / Williams
        ALIASES.put("wilcaf",            "wilcaf");
        ALIASES.put("williams",          "wilcaf");
        // Inn at Penn
        ALIASES.put("inn at penn",       "inn_at_penn");
        ALIASES.put("inn@penn",          "inn_at_penn");
        // Lauder
        ALIASES.put("lauder",            "lauder");
        // Harrison
        ALIASES.put("harrison",          "harrison");
        // Cohen
        ALIASES.put("cohen",             "cohen");
        // Locust
        ALIASES.put("locust",            "locust");
        // Arch
        ALIASES.put("arch",              "arch");
        // Walnut / street addresses
        ALIASES.put("40th",              "walnut_40th");
        ALIASES.put("walnut and 40",     "walnut_40th");
        ALIASES.put("3809 walnut",       "walnut_3809");
        ALIASES.put("3809",              "walnut_3809");
        // Franklin Building / SSC
        ALIASES.put("franklin",          "franklin_bldg");
        ALIASES.put("student service",   "franklin_bldg");
        ALIASES.put("ssc",               "franklin_bldg");
    }

    private final CampusGraph graph;

    public LocationMatcher(CampusGraph graph) {
        this.graph = graph;
    }

    /**
     * Attempt to match a FoodEvent to a graph node.
     * Sets {@code event.matchedNodeId} and returns the node ID, or null.
     */
    public String match(FoodEvent event) {
        String nodeId = findMatch(event.getLocationRaw(), event.getRawText());
        event.setMatchedNodeId(nodeId);
        return nodeId;
    }

    /**
     * Match all events in the list; prints a summary of hits/misses.
     */
    public void matchAll(List<FoodEvent> events) {
        int matched = 0;
        for (FoodEvent ev : events) {
            if (match(ev) != null) matched++;
        }
        System.out.printf("[LocationMatcher] Matched %d / %d events to graph nodes.%n",
                matched, events.size());
    }

    // -----------------------------------------------------------------------
    // Internal matching logic
    // -----------------------------------------------------------------------

    private String findMatch(String locationRaw, String rawText) {
        // 1. Try alias table on locationRaw
        String norm = normalize(locationRaw);
        String fromAlias = lookupAliases(norm);
        if (fromAlias != null) return fromAlias;

        // 2. Try substring match of locationRaw against node IDs and display names
        String fromNodes = substringMatchNodes(norm);
        if (fromNodes != null) return fromNodes;

        // 3. Try alias table on rawText (full message)
        if (rawText != null && !rawText.trim().isEmpty()) {
            String normText = normalize(rawText);
            String fromTextAlias = lookupAliases(normText);
            if (fromTextAlias != null) return fromTextAlias;

            // 4. Substring match rawText against node display names
            String fromTextNodes = substringMatchNodes(normText);
            if (fromTextNodes != null) return fromTextNodes;
        }

        return null; // unmatched
    }

    /** Check every alias entry to see if the normalized input contains it. */
    private String lookupAliases(String normInput) {
        for (Map.Entry<String, String> entry : ALIASES.entrySet()) {
            if (normInput.contains(entry.getKey())) return entry.getValue();
        }
        return null;
    }

    /** Check if the normalized input contains any node ID or display-name fragment. */
    private String substringMatchNodes(String normInput) {
        for (CampusNode node : graph.getAllNodes()) {
            if (normInput.contains(normalize(node.getId())) ||
                    normInput.contains(normalize(node.getDisplayName()))) {
                return node.getId();
            }
        }
        return null;
    }

    private static String normalize(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}