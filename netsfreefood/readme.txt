================================================================================
  FREE FOOD @ PENN
  NETS 1500 — Final Project
  Isabela Delgado, Julia Guo, Karthik Palakodeti, Shashvat Rastogi
================================================================================

PROJECT DESCRIPTION
-------------------
Free Food @ Penn is a Java desktop application that helps University of
Pennsylvania students find the nearest free-food opportunity on campus in real
time. It ingests and parses posts from the Penn Free Food GroupMe, structures
them into food events with location, food type, timestamp, and availability
data, and displays them on an interactive campus map. Users select their current
building from a dropdown; the app runs Dijkstra's shortest-path algorithm on a
graph of 21 campus nodes to compute walking distances, then ranks all food
events using a composite score combining proximity, freshness, availability
status, social engagement, and image presence. The result is a ranked list and
map overlay showing exactly where to go and how to get there.

NETS 1500 CONCEPTS USED
------------------------
1. Graph and Graph Algorithms
   - Penn campus modelled as a weighted undirected graph (CampusGraph.java).
   - 21 nodes (buildings / intersections) with real lat/lon coordinates.
   - Edge weights = Haversine walking distance in metres (Edge.java, CampusNode.java).
   - Dijkstra's algorithm (CampusGraph.dijkstraAll) finds shortest walking
     paths from the user's location to all food sites simultaneously.
   - Walking route is displayed as an orange dashed line on the campus map.

2. Document Search / Information Retrieval
   - Raw GroupMe messages are unstructured natural language.
   - CsvParser.java reads and cleans the export data.
   - LocationMatcher.java performs fuzzy keyword matching (alias table +
     substring scan) to map free-text location strings onto graph nodes.
   - 41 of 48 events (85%) are successfully matched to a campus node.

3. Advanced Topics — Recommendations
   - RankingEngine.java computes a weighted composite score for each event:
       score = 0.35*distance + 0.35*freshness + 0.15*availability
             + 0.10*favorites + 0.05*hasImage
   - Freshness uses exponential decay (half-score at 30 min, zero at 2 hrs).
   - Distance uses linear decay (zero score beyond 800 m / ~10 min walk).
   - The top-ranked event is surfaced as the "Best Option" in the UI.

HOW TO RUN
----------
  1. Place karthik_ai_parsed_free_food_events_routable.csv in the project root.
  2. Place penn_map.png in src/main/resources/com/example/upennfreefood/
  3. From the project root, run:
       ./gradlew run          (macOS / Linux)
       gradlew.bat run        (Windows)
  See user_manual.docx for full setup instructions and screenshots.

WORK BREAKDOWN
--------------
  Isabela Delgado   — Data ingestion and cleaning. Imported GroupMe export,
                      removed irrelevant/non-food messages, handled missing
                      values, produced the final structured CSV dataset.

  Karthik Palakodeti— Message parsing and information extraction. Built the
                      LocationMatcher alias table, food-type and availability
                      classifiers, and the CsvParser pipeline that converts
                      raw GroupMe text into structured FoodEvent records.

  Shashvat Rastogi  — Routing and ranking algorithms. Designed CampusGraph
                      (nodes, edges, Haversine weights), implemented Dijkstra's
                      algorithm, and built the RankingEngine scoring formula
                      with all five weighted components.

  Julia Guo         — Frontend and visualization. Built the JavaFX application
                      interface (HelloController.java, MainView.fxml, style.css),
                      campus map overlay with ratio-based node positioning,
                      route rendering, and full UI-to-backend integration.

  All members       — Integration testing, evaluation, and final write-up.

AI / LLM USAGE
--------------
AI was used for the following specific tasks:

1. GroupMe message parsing (data pipeline):
   An LLM was prompted to extract food_type, location, and availability_status
   from each raw GroupMe message and produce the structured CSV. This was used
   because messages are written informally and inconsistently, making rule-based
   parsing fragile. The prompt and outputs were reviewed by the team.

2. Debugging assistance:
   AI was consulted for diagnosing Gradle module configuration errors and for
   calibrating campus map node coordinates.

The core design decisions — graph topology, Dijkstra implementation, scoring
formula and weights, location matching strategy, data schema, and system
architecture — were made entirely by the team without AI assistance.

================================================================================