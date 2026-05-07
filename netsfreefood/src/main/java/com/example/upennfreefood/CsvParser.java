package com.example.upennfreefood;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Reads the GroupMe CSV export and returns a list of FoodEvent objects.
 *
 * Expected CSV columns (from the karthik_ai_parsed_free_food_events_routable.csv):
 *   message_id, created_at_unix, created_at_readable, raw_text, food_type,
 *   location, availability_status, sender_hash, has_image, image_count, favorites_count
 */
public class CsvParser {

    /**
     * Parse the CSV file at the given path and return all valid FoodEvent rows.
     *
     * @param csvPath absolute or relative path to the CSV file
     * @return list of FoodEvent objects, one per data row
     * @throws IOException if the file cannot be read
     */
    public static List<FoodEvent> parse(String csvPath) throws IOException {
        List<FoodEvent> events = new ArrayList<>();

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(new FileInputStream(csvPath), StandardCharsets.UTF_8))) {

            String headerLine = br.readLine();
            if (headerLine == null) throw new IOException("CSV file is empty: " + csvPath);

            // Build column-index map from the actual header so order doesn't matter.
            String[] headers = splitCsvLine(headerLine);
            Map<String, Integer> colIdx = new HashMap<>();
            for (int i = 0; i < headers.length; i++) {
                colIdx.put(headers[i].trim().toLowerCase(), i);
            }
            validateRequiredColumns(colIdx, csvPath);

            String line;
            int lineNum = 1;
            while ((line = br.readLine()) != null) {
                lineNum++;
                if (line == null || line.trim().isEmpty()) continue;

                String[] cols = splitCsvLine(line);
                try {
                    FoodEvent ev = buildEvent(cols, colIdx);
                    if (ev != null) events.add(ev);
                } catch (Exception ex) {
                    System.err.printf("[CsvParser] Skipping line %d due to parse error: %s%n", lineNum, ex.getMessage());
                }
            }
        }

        System.out.printf("[CsvParser] Loaded %d food events from %s%n", events.size(), csvPath);
        return events;
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    private static FoodEvent buildEvent(String[] cols, Map<String, Integer> idx) {
        String messageId     = get(cols, idx, "message_id");
        long   createdUnix   = parseLong(get(cols, idx, "created_at_unix"), 0L);
        String createdRead   = get(cols, idx, "created_at_readable");
        String rawText       = get(cols, idx, "raw_text");
        String foodType      = get(cols, idx, "food_type");
        String location      = get(cols, idx, "location");
        String availability  = get(cols, idx, "availability_status");
        boolean hasImage     = "true".equalsIgnoreCase(get(cols, idx, "has_image"));
        int favorites        = parseInt(get(cols, idx, "favorites_count"), 0);

        // Skip rows with no useful location data
        if (location == null || location.trim().isEmpty() || location.equalsIgnoreCase("unknown")) {
            // still include them; location-matching will try raw_text fallback
        }

        return new FoodEvent(messageId, createdUnix, createdRead,
                rawText, foodType, location, availability,
                hasImage, favorites);
    }

    private static void validateRequiredColumns(Map<String, Integer> colIdx, String path) throws IOException {
        String[] required = {"message_id", "created_at_unix", "location", "availability_status"};
        for (String col : required) {
            if (!colIdx.containsKey(col)) {
                throw new IOException("Missing required column '" + col + "' in " + path);
            }
        }
    }

    private static String get(String[] cols, Map<String, Integer> idx, String colName) {
        Integer i = idx.get(colName);
        if (i == null || i >= cols.length) return "";
        return cols[i].trim();
    }

    private static long parseLong(String s, long def) {
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return def; }
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    /**
     * RFC-4180-compliant CSV line splitter that handles quoted fields (which
     * may contain commas and newlines).
     */
    public static String[] splitCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (inQuotes) {
                if (c == '"') {
                    // peek ahead: escaped quote?
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        sb.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    sb.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    fields.add(sb.toString());
                    sb.setLength(0);
                } else {
                    sb.append(c);
                }
            }
        }
        fields.add(sb.toString());  // last field
        return fields.toArray(new String[0]);
    }
}