package com.example.upennfreefood;

import java.util.stream.Collectors; // Required import
import java.util.List;
import java.io.IOException;
import java.util.*;

/**
 * ClosestFreeFood – Team Member 3 deliverable
 * ============================================
 * Entry point for the routing and ranking subsystem.
 *
 * Usage:
 *   java Main <path-to-csv> [start-location] [top-n]
 *
 * Examples:
 *   java Main data/karthik_ai_parsed_free_food_events_routable.csv huntsman 5
 *   java Main data/karthik_ai_parsed_free_food_events_routable.csv locust
 *   java Main data/karthik_ai_parsed_free_food_events_routable.csv
 *
 * If start-location is omitted, the program will prompt interactively.
 * If top-n is omitted, defaults to 5.
 */
public class Main {

    public static void main(String[] args) throws IOException {

        // ------------------------------------------------------------------
        // 1.  Parse CLI arguments
        // ------------------------------------------------------------------
        Scanner scanner = new Scanner(System.in);

        String csvPath;
        String startNodeId = null;
        int topN = 5;

        if (args.length >= 1) {
            csvPath = args[0];
        } else {
            System.out.print("Enter path to CSV file: ");
            csvPath = scanner.nextLine().trim();
        }

        if (args.length >= 2) {
            startNodeId = args[1].trim().toLowerCase();
        }

        if (args.length >= 3) {
            try { topN = Integer.parseInt(args[2]); }
            catch (NumberFormatException e) { System.err.println("Invalid top-n; defaulting to 5."); }
        }

        // ------------------------------------------------------------------
        // 2.  Build campus graph
        // ------------------------------------------------------------------
        CampusGraph graph = CampusGraph.buildPennCampusGraph();
        graph.printSummary();

        // ------------------------------------------------------------------
        // 3.  Load and match food events
        // ------------------------------------------------------------------
        List<FoodEvent> events = CsvParser.parse(csvPath);

        LocationMatcher matcher = new LocationMatcher(graph);
        matcher.matchAll(events);

        // ------------------------------------------------------------------
        // 4.  Choose starting location interactively if not given via CLI
        // ------------------------------------------------------------------
        if (startNodeId == null || graph.getNode(startNodeId) == null) {
            System.out.println("\nAvailable campus locations:");
            int i = 1;
            List<CampusNode> nodeList = new ArrayList<>(graph.getAllNodes());
            for (CampusNode n : nodeList) {
                System.out.printf("  [%2d] %-12s  %s%n", i++, n.getId(), n.getDisplayName());
            }
            System.out.print("\nEnter your current location ID (e.g. huntsman): ");
            startNodeId = scanner.nextLine().trim().toLowerCase();

            if (graph.getNode(startNodeId) == null) {
                System.err.println("Unknown location '" + startNodeId + "'. Defaulting to 'locust'.");
                startNodeId = "locust";
            }
        }

        // ------------------------------------------------------------------
        // 5.  Rank events
        // ------------------------------------------------------------------
        long nowUnix = System.currentTimeMillis() / 1000L;
        RankingEngine engine = new RankingEngine(graph);
        List<FoodEvent> ranked = engine.rank(events, startNodeId, nowUnix);

        // ------------------------------------------------------------------
        // 6.  Print results
        // ------------------------------------------------------------------
        engine.printRanking(ranked, startNodeId, nowUnix, topN);

        // ------------------------------------------------------------------
        // 7.  Interactive mode: show specific route on demand
        // ------------------------------------------------------------------
        System.out.println("─────────────────────────────────────────────────────");
        System.out.println("Interactive route query (type 'quit' to exit):");
        System.out.println("Enter destination node ID to see the walking route.");

        while (true) {
            System.out.print("\nDestination> ");
            String dest = scanner.nextLine().trim().toLowerCase();
            if (dest.equals("quit") || dest.equals("exit") || dest.equals("q")) break;

            CampusGraph.ShortestPathResult result = graph.shortestPath(startNodeId, dest);
            if (result == null) {
                System.out.println("No route found (or unknown node). Try: " +
                        graph.getAllNodes().stream().map(CampusNode::getId).collect(Collectors.toList()));
            } else {
                System.out.println("Route: " + result);
            }
        }

        System.out.println("Goodbye!");
    }
}