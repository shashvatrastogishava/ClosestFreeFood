package com.example.upennfreefood;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Computes a composite score for each FoodEvent and ranks them.
 *
 * <h2>Scoring formula</h2>
 * <pre>
 *   score = w_dist   * distanceScore(walkingMetres)
 *         + w_fresh  * freshnessScore(ageSeconds)
 *         + w_avail  * availabilityScore(status)
 *         + w_image  * imageBonus(hasImage)
 *         + w_fav    * favoritesScore(favoritesCount)
 * </pre>
 *
 * Each sub-score is normalised to [0, 1]; weights sum to 1.
 * Higher score = better recommendation.
 */
public class RankingEngine {

    // ----- Weights (must sum to 1.0) -----
    private static final double W_DIST   = 0.35;
    private static final double W_FRESH  = 0.35;
    private static final double W_AVAIL  = 0.15;
    private static final double W_IMAGE  = 0.05;
    private static final double W_FAV    = 0.10;

    // Distance ceiling: anything ≥ this is scored 0.
    private static final double MAX_WALK_METRES = 800.0;  // ~10-min walk

    // Freshness: events older than this are scored 0.
    private static final long MAX_AGE_SECONDS = 2 * 60 * 60; // 2 hours

    private final CampusGraph graph;

    public RankingEngine(CampusGraph graph) {
        this.graph = graph;
    }

    /**
     * Score and rank all events relative to a user's starting node.
     *
     * @param events     list of FoodEvent objects (must already have matchedNodeId set)
     * @param startNodeId the node the user is currently at
     * @param nowUnix    current Unix timestamp (seconds) – used for freshness
     * @return events sorted descending by score (best first);
     *         events with no matched node are appended at the end
     */
    public List<FoodEvent> rank(List<FoodEvent> events, String startNodeId, long nowUnix) {
        // Pre-compute Dijkstra distances from start to all nodes once.
        Map<String, CampusGraph.ShortestPathResult> dijkstra = graph.dijkstraAll(startNodeId);

        List<FoodEvent> matched   = new ArrayList<>();
        List<FoodEvent> unmatched = new ArrayList<>();

        for (FoodEvent ev : events) {
            if (ev.getMatchedNodeId() == null) {
                ev.setScore(0.0);
                unmatched.add(ev);
                continue;
            }

            CampusGraph.ShortestPathResult spr = dijkstra.get(ev.getMatchedNodeId());
            double walkMetres = (spr != null) ? spr.distanceMetres : Double.MAX_VALUE;

            double score = W_DIST  * distanceScore(walkMetres)
                    + W_FRESH * freshnessScore(ev.getCreatedAtUnix(), nowUnix)
                    + W_AVAIL * availabilityScore(ev.getAvailabilityStatus())
                    + W_IMAGE * (ev.hasImage() ? 1.0 : 0.0)
                    + W_FAV   * favoritesScore(ev.getFavoritesCount());

            ev.setScore(score);
            matched.add(ev);
        }

        matched.sort(Comparator.comparingDouble(FoodEvent::getScore).reversed());
        matched.addAll(unmatched);
        return matched;
    }

    /**
     * Convenience: return only the top-N ranked events.
     */
    public List<FoodEvent> topN(List<FoodEvent> events, String startNodeId, long nowUnix, int n) {
        List<FoodEvent> ranked = rank(events, startNodeId, nowUnix);
        return ranked.stream().limit(n).collect(Collectors.toList());
    }

    // -----------------------------------------------------------------------
    // Sub-score functions – all return a value in [0, 1]
    // -----------------------------------------------------------------------

    /** Closer = higher score. Linear decay to 0 at MAX_WALK_METRES. */
    public static double distanceScore(double metres) {
        if (metres >= MAX_WALK_METRES || metres < 0) return 0.0;
        return 1.0 - (metres / MAX_WALK_METRES);
    }

    /**
     * More recent = higher score.
     * Uses an exponential decay: score = e^(-k * ageSeconds)
     * where k is chosen so that score = 0.5 at 30 minutes.
     */
    public static double freshnessScore(long postUnix, long nowUnix) {
        long ageSeconds = nowUnix - postUnix;
        if (ageSeconds < 0) ageSeconds = 0;   // future post – treat as brand new
        if (ageSeconds > MAX_AGE_SECONDS) return 0.0;
        // k such that e^(-k * 1800) = 0.5  =>  k = ln(2)/1800
        double k = Math.log(2) / 1800.0;
        return Math.exp(-k * ageSeconds);
    }

    /**
     * Available → 1.0, unknown → 0.5, anything else → 0.0.
     */
    public static double availabilityScore(String status) {
        if (status == null) return 0.5;
        switch (status.toLowerCase(Locale.ROOT)) {
            case "available": return 1.0;
            case "unknown":   return 0.5;
            default:          return 0.0;
        }
    }

    /**
     * Sigmoid-like scaling: max benefit capped at 10 favorites.
     */
    public static double favoritesScore(int count) {
        if (count <= 0) return 0.0;
        return Math.min(1.0, count / 10.0);
    }

    // -----------------------------------------------------------------------
    // Pretty-print helpers
    // -----------------------------------------------------------------------

    /**
     * Print a ranked table of events to stdout, showing routing info.
     *
     * @param ranked      pre-ranked event list (output of {@link #rank})
     * @param startNodeId origin node for route display
     * @param nowUnix     current time (seconds)
     * @param limit       max rows to print
     */
    public void printRanking(List<FoodEvent> ranked, String startNodeId, long nowUnix, int limit) {
        Map<String, CampusGraph.ShortestPathResult> dijkstra = graph.dijkstraAll(startNodeId);

        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.printf( "║  Top %d Free-Food Opportunities from: %-30s║%n", limit,
                graph.getNode(startNodeId) != null
                        ? graph.getNode(startNodeId).getDisplayName()
                        : startNodeId);
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");

        int rank = 1;
        for (FoodEvent ev : ranked) {
            if (rank > limit) break;

            String nodeId = ev.getMatchedNodeId();
            CampusGraph.ShortestPathResult spr = (nodeId != null) ? dijkstra.get(nodeId) : null;

            System.out.printf("%n#%d  Score: %.3f%n", rank, ev.getScore());
            System.out.printf("    Food   : %s%n", (ev.getFoodType()==null || ev.getFoodType().trim().isEmpty()) ? "unknown" : ev.getFoodType());
            System.out.printf("    Where  : %s%n", ev.getLocationRaw());
            System.out.printf("    Posted : %s%n", ev.getCreatedAtReadable());
            System.out.printf("    Status : %s%n", ev.getAvailabilityStatus());

            if (spr != null) {
                System.out.printf("    Walk   : %.0f m (~%s)%n",
                        spr.distanceMetres, spr.walkingTimeFormatted());
                System.out.printf("    Route  : %s%n", spr);
            } else {
                System.out.println("    Walk   : (no route found)");
            }

            System.out.printf("    Message: %.80s%s%n",
                    ev.getRawText(),
                    ev.getRawText().length() > 80 ? "…" : "");
            rank++;
        }
        System.out.println();
    }
}