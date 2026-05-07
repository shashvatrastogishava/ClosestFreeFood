package com.example.upennfreefood;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.*;
import javafx.scene.text.Text;

import java.io.InputStream;
import java.net.URL;
import java.nio.file.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * HelloController
 *
 * Wires the JavaFX UI to the backend (CampusGraph / RankingEngine / etc.)
 * WITHOUT changing any backend logic. All algorithm code stays in package *
 * This controller lives in com.example.upennfreefood and calls into * classes.
 *
 * NOTE: because the backend lives in a different package you need to ensure both
 * packages are on the module path (or, simplest: merge everything into one package).
 * See the README section at the bottom of this file.
 */
public class HelloController implements Initializable {

    // ── FXML injections ──────────────────────────────────────────────────────
    @FXML private ComboBox<String>  locationCombo;
    @FXML private Label             bestScoreLabel;
    @FXML private Label             bestFoodLabel;
    @FXML private Label             bestLocationLabel;
    @FXML private Label             bestBuildingChip;
    @FXML private Label             bestWalkChip;
    @FXML private Label             bestPostedChip;
    @FXML private VBox              otherList;
    @FXML private Pane              mapCanvas;
    @FXML private Label             statusLabel;
    @FXML private Label             footerCount;

    // ── Backend objects ──────────────────────────────────────────────────────
    private CampusGraph        graph;
    private RankingEngine      engine;
    private List<FoodEvent>    allEvents;
    private List<FoodEvent>    rankedEvents;

    // ── State ────────────────────────────────────────────────────────────────
    private String                  currentNodeId = "locust";
    private int                     selectedIndex = 0;   // which event is highlighted

    // Node id → approximate pixel position on our schematic map (800×520 canvas)
    private static final Map<String, double[]> NODE_RATIO = new LinkedHashMap<>();
    static {
        // Ratios are {x / imageWidth, y / imageHeight}
        // Image size: 2048 x 1425

        NODE_RATIO.put("gutmann",       new double[]{0.1066, 0.3910}); // Gutmann CH
        NODE_RATIO.put("lgbt_center",   new double[]{0.1127, 0.5044}); // 3907 / Van Pelt CH area
        NODE_RATIO.put("houston",       new double[]{0.5598, 0.5507}); // Houston Hall (Exec Ed McNeil area)
        NODE_RATIO.put("lauder",        new double[]{0.6626, 0.3634}); // Lauder (west campus)
        NODE_RATIO.put("van_pelt",      new double[]{0.5750, 0.4328}); // Van Pelt Library
        NODE_RATIO.put("steinberg",     new double[]{0.4174, 0.5198}); // Steinberg-Dietrich
        NODE_RATIO.put("arch",          new double[]{0.4783, 0.4780}); // ARCH
        NODE_RATIO.put("skirkanich",    new double[]{0.7502, 0.5011}); // Skirkanich Hall

        // ── CORRECTED: south of Pottruck, west of Solomon, east of Perry World ──
        NODE_RATIO.put("huntsman",      new double[]{0.3275, 0.3833}); // Huntsman Hall ✓

        NODE_RATIO.put("dubois",        new double[]{0.1775, 0.3381}); // DuBois
        NODE_RATIO.put("harrison",      new double[]{0.1676, 0.5176}); // Harrison
        NODE_RATIO.put("gregory",       new double[]{0.2003, 0.2874}); // 3901 area
        NODE_RATIO.put("wilcaf",        new double[]{0.2955, 0.3667}); // Wilcaf (Guest House area)

        NODE_RATIO.put("inn_at_penn",   new double[]{0.4471, 0.3381}); // Inn at Penn
        NODE_RATIO.put("cohen",         new double[]{0.4905, 0.5716}); // Cohen Hall
        NODE_RATIO.put("franklin_bldg", new double[]{0.5743, 0.3800}); // Franklin 3401
        NODE_RATIO.put("locust",        new double[]{0.3899, 0.4813}); // Locust House

        NODE_RATIO.put("walnut_40th",   new double[]{0.0632, 0.3304}); // Walnut @ 40th
        NODE_RATIO.put("walnut_38th",   new double[]{0.3275, 0.3117}); // Walnut @ 38th
        NODE_RATIO.put("walnut_3809",   new double[]{0.2727, 0.2896}); // 3809 Walnut
        NODE_RATIO.put("palestra",      new double[]{0.8172, 0.5705}); // Palestra
    }

    // ── Node display colours ─────────────────────────────────────────────────
    private static final String CLR_NORMAL   = "#5b8dd9";
    private static final String CLR_EVENT    = "#e74c3c";
    private static final String CLR_BEST     = "#27ae60";
    private static final String CLR_SELECTED = "#f39c12";
    private static final String CLR_USER     = "#8e24aa";

    // ────────────────────────────────────────────────────────────────────────
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        buildBackend();
        populateLocationCombo();
        runPipeline();
        // ── FIX: redraw map whenever the canvas resizes (handles fullscreen) ──
        mapCanvas.widthProperty().addListener((obs, oldVal, newVal) -> drawMap());
        mapCanvas.heightProperty().addListener((obs, oldVal, newVal) -> drawMap());
    }

    // ── Backend setup ────────────────────────────────────────────────────────

    private void buildBackend() {
        graph  = CampusGraph.buildPennCampusGraph();
        engine = new RankingEngine(graph);

        String csvPath = resolveCsvPath();
        try {
            allEvents = CsvParser.parse(csvPath);
        } catch (Exception e) {
            allEvents = new ArrayList<>();
            System.err.println("[Controller] Could not load CSV: " + e.getMessage());
        }

        LocationMatcher matcher = new LocationMatcher(graph);
        matcher.matchAll(allEvents);
    }

    /**
     * Looks for the CSV next to the JAR, then on the classpath, then in a
     * hard-coded relative path (for running via Gradle run).
     */
    private String resolveCsvPath() {
        // 1. Same directory as the running JAR / working directory
        String[] candidates = {
                "karthik_ai_parsed_free_food_events_routable.csv",
                "data/karthik_ai_parsed_free_food_events_routable.csv",
                "src/main/resources/karthik_ai_parsed_free_food_events_routable.csv"
        };
        for (String p : candidates) {
            if (Files.exists(Paths.get(p))) return p;
        }
        // 2. Fallback – caller will get an empty list and the UI stays graceful
        return candidates[0];
    }

    private void populateLocationCombo() {
        List<String> names = new ArrayList<>();
        for (CampusNode n : graph.getAllNodes()) {
            names.add(n.getDisplayName() + "  [" + n.getId() + "]");
        }
        locationCombo.getItems().setAll(names);

        // Select "Locust Walk" by default
        for (String item : locationCombo.getItems()) {
            if (item.contains("[locust]")) {
                locationCombo.setValue(item);
                break;
            }
        }
    }

    // ── Pipeline: rank → display ─────────────────────────────────────────────

    private void runPipeline() {
        long now = System.currentTimeMillis() / 1000L;
        rankedEvents = engine.rank(allEvents, currentNodeId, now);
        selectedIndex = 0;
        refreshUI();
    }

    private void refreshUI() {
        drawMap();
        populateBestCard();
        populateOtherList();
        int matched = (int) rankedEvents.stream()
                .filter(e -> e.getMatchedNodeId() != null).count();
        footerCount.setText(matched + " events matched  •  " + rankedEvents.size() + " total");
        statusLabel.setText("Showing results from " +
                graph.getNode(currentNodeId).getDisplayName());
    }

    // ── Best card ────────────────────────────────────────────────────────────

    private void populateBestCard() {
        if (rankedEvents.isEmpty() || rankedEvents.get(0).getMatchedNodeId() == null) {
            bestFoodLabel.setText("No events found");
            bestLocationLabel.setText("—");
            bestScoreLabel.setText("—");
            bestBuildingChip.setText("—");
            bestWalkChip.setText("—");
            bestPostedChip.setText("—");
            return;
        }

        FoodEvent best = rankedEvents.get(0);
        int scorePct = (int) Math.round(best.getScore() * 100);

        bestScoreLabel.setText("Score: " + scorePct);
        bestFoodLabel.setText(prettyFood(best.getFoodType()));
        bestLocationLabel.setText(best.getRawText().length() > 70
                ? best.getRawText().substring(0, 70) + "…"
                : best.getRawText());

        String nodeId = best.getMatchedNodeId();
        bestBuildingChip.setText(graph.getNode(nodeId) != null
                ? graph.getNode(nodeId).getDisplayName() : nodeId);

        Map<String, CampusGraph.ShortestPathResult> dijk = graph.dijkstraAll(currentNodeId);
        CampusGraph.ShortestPathResult spr = dijk.get(nodeId);
        bestWalkChip.setText(spr != null ? spr.walkingTimeFormatted() : "—");

        bestPostedChip.setText(relativeTime(best.getCreatedAtUnix()));
    }

    // ── Other options list ────────────────────────────────────────────────────

    private void populateOtherList() {
        otherList.getChildren().clear();
        Map<String, CampusGraph.ShortestPathResult> dijk = graph.dijkstraAll(currentNodeId);

        int rank = 2; // 1 is the best card
        for (int i = 1; i < rankedEvents.size() && rank <= 12; i++) {
            FoodEvent ev = rankedEvents.get(i);
            if (ev.getMatchedNodeId() == null) continue;

            final int idx = i;
            int scorePct = (int) Math.round(ev.getScore() * 100);
            CampusGraph.ShortestPathResult spr = dijk.get(ev.getMatchedNodeId());
            String walk = spr != null ? spr.walkingTimeFormatted() : "?";

            // Row layout
            HBox row = new HBox(10);
            row.getStyleClass().add("other-row");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setPadding(new Insets(8, 14, 8, 14));

            // Rank badge
            Label rankLabel = new Label(String.valueOf(rank));
            rankLabel.getStyleClass().add("other-rank");

            // Food + location text
            VBox texts = new VBox(2);
            Label foodLbl = new Label(prettyFood(ev.getFoodType()));
            foodLbl.getStyleClass().add("other-food");
            Label locLbl = new Label(ev.getLocationRaw() + "  ·  " + walk);
            locLbl.getStyleClass().add("other-loc");
            texts.getChildren().addAll(foodLbl, locLbl);
            HBox.setHgrow(texts, Priority.ALWAYS);

            // Score pill
            Label scoreLbl = new Label(String.valueOf(scorePct));
            scoreLbl.getStyleClass().add("other-score-pill");

            row.getChildren().addAll(rankLabel, texts, scoreLbl);

            // Click → highlight on map
            row.setOnMouseClicked(e -> {
                selectedIndex = idx;
                drawMap();
                showDetailTooltip(rankedEvents.get(idx), dijk);
            });

            otherList.getChildren().add(row);
            rank++;
        }
    }

    // ── Map drawing ───────────────────────────────────────────────────────────

    private double[] getNodePx(String nodeId) {
        double[] ratio = NODE_RATIO.get(nodeId);
        if (ratio == null) return null;
        double w = mapCanvas.getWidth()  > 10 ? mapCanvas.getWidth()  : 700;
        double h = mapCanvas.getHeight() > 10 ? mapCanvas.getHeight() : 520;
        return new double[]{ ratio[0] * w, ratio[1] * h };
    }

    private void drawMap() {
        mapCanvas.getChildren().clear();

        // Background grid lines (street feel)
        drawStreetGrid();

        // Edges
        for (CampusNode node : graph.getAllNodes()) {
            double[] fromPx = getNodePx(node.getId());
            if (fromPx == null) continue;
            for (Edge edge : graph.getEdges(node.getId())) {
                CampusNode neighbour = edge.getNeighbour(node);
                double[] toPx = getNodePx(neighbour.getId());
                if (toPx == null) continue;
                // avoid drawing each edge twice
                if (node.getId().compareTo(neighbour.getId()) > 0) continue;

                Line line = new Line(fromPx[0], fromPx[1], toPx[0], toPx[1]);
                line.setStroke(Color.web("#808080"));
                line.setStrokeWidth(0.5);
                mapCanvas.getChildren().add(line);
            }
        }

        // Highlight shortest path to selected event
        FoodEvent selEv = selectedIndex < rankedEvents.size()
                ? rankedEvents.get(selectedIndex) : null;
        if (selEv != null && selEv.getMatchedNodeId() != null) {
            CampusGraph.ShortestPathResult spr =
                    graph.shortestPath(currentNodeId, selEv.getMatchedNodeId());
            if (spr != null && spr.path.size() > 1) {
                for (int i = 0; i < spr.path.size() - 1; i++) {
                    double[] a = getNodePx(spr.path.get(i).getId());
                    double[] b = getNodePx(spr.path.get(i + 1).getId());
                    if (a == null || b == null) continue;
                    Line hl = new Line(a[0], a[1], b[0], b[1]);
                    hl.setStroke(Color.web("#f39c12"));
                    hl.setStrokeWidth(4);
                    hl.getStrokeDashArray().addAll(8.0, 5.0);
                    mapCanvas.getChildren().add(hl);
                }
            }
        }

        // Collect active event node IDs with their best score
        Map<String, FoodEvent> bestAtNode = new LinkedHashMap<>();
        for (FoodEvent ev : rankedEvents) {
            if (ev.getMatchedNodeId() == null) continue;
            bestAtNode.putIfAbsent(ev.getMatchedNodeId(), ev);
        }

        // Determine best overall node (rank 0)
        String bestNodeId = rankedEvents.isEmpty() ? null
                : rankedEvents.get(0).getMatchedNodeId();

        // Selected event's node
        String selNodeId = (selEv != null) ? selEv.getMatchedNodeId() : null;

        // Draw nodes
        for (CampusNode node : graph.getAllNodes()) {
            double[] px = getNodePx(node.getId());
            if (px == null) continue;

            boolean isUser  = node.getId().equals(currentNodeId);
            boolean isBest  = node.getId().equals(bestNodeId);
            boolean isSel   = node.getId().equals(selNodeId);
            boolean hasFood = bestAtNode.containsKey(node.getId());

            String color = isUser  ? CLR_USER  :
                    isBest  ? CLR_BEST  :
                            isSel   ? CLR_SELECTED :
                                    hasFood ? CLR_EVENT :
                                            CLR_NORMAL;

            double r = isUser ? 10 : (isBest || isSel ? 10 : hasFood ? 8 : 6);

            Circle circle = new Circle(px[0], px[1], r);
            circle.setFill(Color.web(color));
            circle.setStroke(Color.WHITE);
            circle.setStrokeWidth(2);
            mapCanvas.getChildren().add(circle);

            // Walk-time badge above food nodes
            if (hasFood && !isUser) {
                CampusGraph.ShortestPathResult spr = graph.shortestPath(currentNodeId, node.getId());
                if (spr != null) {
                    int mins = (int)(spr.walkingTimeSeconds() / 60);
                    Label badge = new Label(mins + " min");
                    badge.setStyle(
                            "-fx-background-color: white;" +
                                    "-fx-background-radius: 10;" +
                                    "-fx-border-color: #ccc; -fx-border-width: 0.5; -fx-border-radius: 10;" +
                                    "-fx-font-size: 10px; -fx-padding: 1 5 1 5; -fx-text-fill: #333;");
                    badge.setLayoutX(px[0] - 20);
                    badge.setLayoutY(px[1] - 26);
                    mapCanvas.getChildren().add(badge);
                }
            }

            // "BEST" badge
            if (isBest && !isUser) {
                Label bestBadge = new Label("BEST");
                bestBadge.setStyle(
                        "-fx-background-color: #27ae60;" +
                                "-fx-background-radius: 6;" +
                                "-fx-font-size: 9px; -fx-font-weight: bold;" +
                                "-fx-padding: 1 4 1 4; -fx-text-fill: white;");
                bestBadge.setLayoutX(px[0] + 6);
                bestBadge.setLayoutY(px[1] - 8);
                mapCanvas.getChildren().add(bestBadge);
            }

            // Node name label
            Label nameLabel = new Label(node.getDisplayName());
            nameLabel.setStyle(
                    "-fx-font-size: 9px; -fx-text-fill: #444;" +
                            (hasFood ? "-fx-font-weight: bold;" : ""));
            nameLabel.setLayoutX(px[0] + r + 3);
            nameLabel.setLayoutY(px[1] - 7);
            mapCanvas.getChildren().add(nameLabel);
        }

        // Legend
        drawLegend();
    }

    private void drawStreetGrid() {
        try {
            javafx.scene.image.Image mapImg = new javafx.scene.image.Image(
                    getClass().getResourceAsStream("penn_map.png")
            );
            javafx.scene.image.ImageView mapView = new javafx.scene.image.ImageView(mapImg);
            // Bind to parent pane size so it fills properly
            mapView.fitWidthProperty().bind(mapCanvas.widthProperty());
            mapView.fitHeightProperty().bind(mapCanvas.heightProperty());
            mapView.setPreserveRatio(false);
            mapView.setOpacity(0.3);
            mapCanvas.getChildren().add(mapView);
        } catch (Exception e) {
            System.err.println("Could not load map image: " + e.getMessage());
        }
    }

    private void drawLegend() {
        double w = mapCanvas.getWidth()  > 10 ? mapCanvas.getWidth()  : 700;
        double h = mapCanvas.getHeight() > 10 ? mapCanvas.getHeight() : 520;

        VBox legend = new VBox(4);
        legend.setStyle("-fx-background-color: rgba(255,255,255,0.88);" +
                "-fx-background-radius: 8; -fx-padding: 8 10 8 10;" +
                "-fx-border-color: #ddd; -fx-border-width: 0.5; -fx-border-radius: 8;");
        legend.getChildren().addAll(
                legendRow(CLR_USER,     "Your location"),
                legendRow(CLR_BEST,     "Best option"),
                legendRow(CLR_SELECTED, "Selected"),
                legendRow(CLR_EVENT,    "Has food"),
                legendRow(CLR_NORMAL,   "Campus node")
        );

        // Position bottom-left, with a small margin
        legend.setLayoutX(12);
        legend.setLayoutY(h - 130);   // ~130px tall for 5 rows
        mapCanvas.getChildren().add(legend);
    }

    private HBox legendRow(String color, String label) {
        Circle dot = new Circle(6);
        dot.setFill(Color.web(color));
        dot.setStroke(Color.WHITE);
        dot.setStrokeWidth(1.5);
        Label lbl = new Label(label);
        lbl.setStyle("-fx-font-size: 10px; -fx-text-fill: #444;");
        HBox row = new HBox(6, dot, lbl);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ── Detail tooltip / alert ────────────────────────────────────────────────

    private void showDetailTooltip(FoodEvent ev,
                                   Map<String, CampusGraph.ShortestPathResult> dijk) {
        CampusGraph.ShortestPathResult spr =
                ev.getMatchedNodeId() != null ? dijk.get(ev.getMatchedNodeId()) : null;

        String route = (spr != null) ? spr.toString() : "No route";
        int scorePct = (int) Math.round(ev.getScore() * 100);

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Food Event Details");
        alert.setHeaderText(prettyFood(ev.getFoodType()) + "  —  Score: " + scorePct);
        alert.setContentText(
                "Location : " + ev.getLocationRaw() + "\n" +
                        "Posted   : " + ev.getCreatedAtReadable() + "\n" +
                        "Status   : " + ev.getAvailabilityStatus() + "\n" +
                        "Walk     : " + (spr != null ? spr.walkingTimeFormatted() : "—") + "\n\n" +
                        "Route    : " + route + "\n\n" +
                        "Message  :\n" + ev.getRawText()
        );
        alert.showAndWait();
    }

    // ── FXML event handlers ───────────────────────────────────────────────────

    @FXML
    private void onLocationChanged() {
        String selected = locationCombo.getValue();
        if (selected == null) return;
        // Extract node id from "Display Name  [nodeId]"
        int lb = selected.lastIndexOf('[');
        int rb = selected.lastIndexOf(']');
        if (lb >= 0 && rb > lb) {
            currentNodeId = selected.substring(lb + 1, rb).trim();
        }
        selectedIndex = 0;
        runPipeline();
    }

    @FXML
    private void onRefresh() {
        selectedIndex = 0;
        runPipeline();
    }

    @FXML
    private void onGoNow() {
        if (rankedEvents.isEmpty()) return;
        FoodEvent best = rankedEvents.get(0);
        Map<String, CampusGraph.ShortestPathResult> dijk = graph.dijkstraAll(currentNodeId);
        showDetailTooltip(best, dijk);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private static String prettyFood(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("unknown")) return "Free food";
        String s = raw.trim();
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String relativeTime(long unixSec) {
        long now  = System.currentTimeMillis() / 1000L;
        long diff = now - unixSec;
        if (diff < 0)   return "just now";
        if (diff < 60)  return diff + "s ago";
        if (diff < 3600) return (diff / 60) + " min ago";
        if (diff < 86400) return (diff / 3600) + " hr ago";
        long days = diff / 86400;
        if (days == 1)  return "yesterday";
        if (days < 30)  return days + " days ago";
        // Fall back to readable date
        return DateTimeFormatter.ofPattern("MMM d")
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochSecond(unixSec));
    }
}