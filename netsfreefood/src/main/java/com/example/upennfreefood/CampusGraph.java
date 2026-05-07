package com.example.upennfreefood;

import java.util.stream.Collectors;
import java.util.*;

/**
 * Weighted undirected graph of Penn campus locations.
 *
 * <p>Nodes are pre-seeded with real approximate coordinates for the locations
 * that appear in the GroupMe CSV. Edges connect nodes that are physically
 * adjacent / walkable. Dijkstra's algorithm provides shortest walking paths.
 */
public class CampusGraph {

    // adjacency list: nodeId -> list of edges
    private final Map<String, CampusNode> nodes = new LinkedHashMap<>();
    private final Map<String, List<Edge>> adj   = new HashMap<>();

    // -----------------------------------------------------------------------
    // Graph construction helpers
    // -----------------------------------------------------------------------

    public void addNode(CampusNode node) {
        nodes.put(node.getId(), node);
        adj.putIfAbsent(node.getId(), new ArrayList<>());
    }

    public void addEdge(String fromId, String toId) {
        CampusNode f = nodes.get(fromId);
        CampusNode t = nodes.get(toId);
        if (f == null) throw new IllegalArgumentException("Unknown node: " + fromId);
        if (t == null) throw new IllegalArgumentException("Unknown node: " + toId);
        Edge e = new Edge(f, t);
        adj.get(fromId).add(e);
        adj.get(toId).add(e);   // undirected
    }

    /** Add an edge with a manually specified walking distance (metres). */
    public void addEdge(String fromId, String toId, double metres) {
        CampusNode f = nodes.get(fromId);
        CampusNode t = nodes.get(toId);
        if (f == null) throw new IllegalArgumentException("Unknown node: " + fromId);
        if (t == null) throw new IllegalArgumentException("Unknown node: " + toId);
        Edge e = new Edge(f, t, metres);
        adj.get(fromId).add(e);
        adj.get(toId).add(e);
    }

    public CampusNode getNode(String id) { return nodes.get(id); }

    public Collection<CampusNode> getAllNodes() { return nodes.values(); }

    public List<Edge> getEdges(String nodeId) {
        return adj.getOrDefault(nodeId, Collections.emptyList());
    }

    // -----------------------------------------------------------------------
    // Dijkstra's shortest-path algorithm
    // -----------------------------------------------------------------------

    /**
     * Result of a Dijkstra query: shortest distance (metres) and the ordered
     * list of nodes forming the path (start → … → end).
     */
    public static class ShortestPathResult {
        public final double distanceMetres;
        public final List<CampusNode> path;

        ShortestPathResult(double distanceMetres, List<CampusNode> path) {
            this.distanceMetres = distanceMetres;
            this.path = Collections.unmodifiableList(path);
        }

        /** Estimated walking time assuming 1.4 m/s average pedestrian speed. */
        public double walkingTimeSeconds() { return distanceMetres / 1.4; }

        /** Walking time formatted as "X min Y sec". */
        public String walkingTimeFormatted() {
            int total = (int) Math.round(walkingTimeSeconds());
            return (total / 60) + " min " + (total % 60) + " sec";
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < path.size(); i++) {
                if (i > 0) sb.append(" → ");
                sb.append(path.get(i).getDisplayName());
            }
            sb.append(String.format(" [%.0f m, ~%s]", distanceMetres, walkingTimeFormatted()));
            return sb.toString();
        }
    }

    /**
     * Run Dijkstra from {@code startId} and return a map of
     * nodeId → ShortestPathResult for every reachable node.
     */
    public Map<String, ShortestPathResult> dijkstraAll(String startId) {
        Map<String, Double>       dist    = new HashMap<>();
        Map<String, String>       prev    = new HashMap<>();   // nodeId -> predecessor nodeId
        PriorityQueue<String>     pq      = new PriorityQueue<>(Comparator.comparingDouble(id -> dist.getOrDefault(id, Double.MAX_VALUE)));

        for (String id : nodes.keySet()) dist.put(id, Double.MAX_VALUE);
        dist.put(startId, 0.0);
        pq.add(startId);

        while (!pq.isEmpty()) {
            String u = pq.poll();
            double du = dist.get(u);

            for (Edge e : adj.getOrDefault(u, Collections.emptyList())) {
                CampusNode neighbour = e.getNeighbour(nodes.get(u));
                String v = neighbour.getId();
                double alt = du + e.getWeightMetres();
                if (alt < dist.get(v)) {
                    dist.put(v, alt);
                    prev.put(v, u);
                    pq.remove(v);   // re-insert with updated priority
                    pq.add(v);
                }
            }
        }

        // Reconstruct paths
        Map<String, ShortestPathResult> results = new HashMap<>();
        for (String targetId : nodes.keySet()) {
            if (dist.get(targetId) == Double.MAX_VALUE) continue;  // unreachable
            List<CampusNode> path = new ArrayList<>();
            String cur = targetId;
            while (cur != null) {
                path.add(0, nodes.get(cur));
                cur = prev.get(cur);
            }
            results.put(targetId, new ShortestPathResult(dist.get(targetId), path));
        }
        return results;
    }

    /**
     * Shortest path between two specific nodes. Returns null if unreachable.
     */
    public ShortestPathResult shortestPath(String startId, String endId) {
        Map<String, ShortestPathResult> all = dijkstraAll(startId);
        return all.get(endId);
    }

    // -----------------------------------------------------------------------
    // Factory: build the Penn campus graph
    // -----------------------------------------------------------------------

    /**
     * Constructs and returns the pre-built Penn campus graph with nodes
     * derived from locations appearing in the GroupMe CSV dataset.
     */
    public static CampusGraph buildPennCampusGraph() {
        CampusGraph g = new CampusGraph();

        // --- Nodes (id, displayName, lat, lon) ---
        // Coordinates are real approximate Penn campus values.
        g.addNode(new CampusNode("huntsman",      "Huntsman Hall",             39.9524, -75.1980));
        g.addNode(new CampusNode("houston",        "Houston Hall",              39.9511, -75.1940));
        g.addNode(new CampusNode("palestra",       "Palestra",                  39.9505, -75.1963));
        g.addNode(new CampusNode("skirkanich",     "Skirkanich Hall",           39.9519, -75.1905));
        g.addNode(new CampusNode("gutmann",        "Gutmann College House",     39.9533, -75.1957));
        g.addNode(new CampusNode("lgbt_center",    "LGBT Center",               39.9520, -75.1946));
        g.addNode(new CampusNode("steinberg",      "Steinberg-Dietrich Hall",   39.9522, -75.1978));
        g.addNode(new CampusNode("dubois",         "Du Bois College House",     39.9538, -75.1944));
        g.addNode(new CampusNode("van_pelt",       "Van Pelt Library",          39.9523, -75.1932));
        g.addNode(new CampusNode("locust",         "Locust Walk",               39.9519, -75.1949));
        g.addNode(new CampusNode("wilcaf",         "Williams Cafeteria (WilCaf)",39.9534,-75.1910));
        g.addNode(new CampusNode("inn_at_penn",    "Inn at Penn",               39.9528, -75.1975));
        g.addNode(new CampusNode("lauder",         "Lauder College House",      39.9540, -75.1975));
        g.addNode(new CampusNode("harrison",       "Harrison College House",    39.9541, -75.1931));
        g.addNode(new CampusNode("cohen",          "Cohen Hall",                39.9530, -75.1920));
        g.addNode(new CampusNode("gregory",        "Gregory College House",     39.9541, -75.1920));
        g.addNode(new CampusNode("arch",           "The Arch (34th & Walnut)", 39.9527, -75.1958));
        g.addNode(new CampusNode("walnut_40th",    "40th & Walnut",             39.9518, -75.2001));
        g.addNode(new CampusNode("walnut_38th",    "38th & Spruce / Wawa",      39.9499, -75.1975));
        g.addNode(new CampusNode("walnut_3809",    "3809 Walnut St",            39.9520, -75.1990));
        g.addNode(new CampusNode("franklin_bldg",  "Franklin Building (SSC)",   39.9514, -75.1944));

        // --- Edges (walking connections) ---
        // Locust Walk is the main spine; most buildings connect through it.
        g.addEdge("locust",       "huntsman");
        g.addEdge("locust",       "houston");
        g.addEdge("locust",       "steinberg");
        g.addEdge("locust",       "van_pelt");
        g.addEdge("locust",       "franklin_bldg");
        g.addEdge("locust",       "palestra");
        g.addEdge("locust",       "arch");
        g.addEdge("locust",       "gutmann");
        g.addEdge("locust",       "lgbt_center");
        g.addEdge("locust",       "cohen");

        g.addEdge("huntsman",     "steinberg");
        g.addEdge("huntsman",     "inn_at_penn");
        g.addEdge("huntsman",     "walnut_3809");

        g.addEdge("houston",      "palestra");
        g.addEdge("houston",      "franklin_bldg");

        g.addEdge("skirkanich",   "van_pelt");
        g.addEdge("skirkanich",   "cohen");
        g.addEdge("skirkanich",   "wilcaf");

        g.addEdge("gutmann",      "dubois");
        g.addEdge("gutmann",      "lgbt_center");

        g.addEdge("dubois",       "harrison");
        g.addEdge("harrison",     "gregory");
        g.addEdge("gregory",      "wilcaf");
        g.addEdge("gregory",      "cohen");

        g.addEdge("lauder",       "gutmann");
        g.addEdge("lauder",       "inn_at_penn");

        g.addEdge("walnut_40th",  "huntsman");
        g.addEdge("walnut_40th",  "inn_at_penn");
        g.addEdge("walnut_3809",  "locust");
        g.addEdge("walnut_38th",  "palestra");
        g.addEdge("walnut_38th",  "houston");

        return g;
    }

    /** Print a summary of the graph (for debugging). */
    public void printSummary() {
        System.out.println("=== Campus Graph ===");
        System.out.println("Nodes: " + nodes.size());
        int edgeCount = adj.values().stream().mapToInt(List::size).sum() / 2;
        System.out.println("Edges: " + edgeCount);
        for (CampusNode n : nodes.values()) {
            System.out.printf("  %-20s -> %s%n", n.getId(),
                    adj.get(n.getId()).stream().map(e -> e.getNeighbour(n).getId()).collect(Collectors.toList()));        }
    }
}