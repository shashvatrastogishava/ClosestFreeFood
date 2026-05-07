package com.example.upennfreefood;

/**
 * A node in the campus graph representing a named location on / near Penn's campus.
 * Coordinates are approximate real-world lat/lon values used to compute
 * Euclidean (walking-proxy) distances between nodes.
 */
public class CampusNode {

    private final String id;         // unique short identifier, e.g. "huntsman"
    private final String displayName; // human-readable label shown in UI
    private final double lat;
    private final double lon;

    public CampusNode(String id, String displayName, double lat, double lon) {
        this.id = id;
        this.displayName = displayName;
        this.lat = lat;
        this.lon = lon;
    }

    public String getId()          { return id; }
    public String getDisplayName() { return displayName; }
    public double getLat()         { return lat; }
    public double getLon()         { return lon; }

    /**
     * Haversine distance in metres to another node.
     */
    public double distanceTo(CampusNode other) {
        final double R = 6_371_000; // Earth radius in metres
        double dLat = Math.toRadians(other.lat - this.lat);
        double dLon = Math.toRadians(other.lon - this.lon);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(this.lat)) * Math.cos(Math.toRadians(other.lat))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    @Override
    public String toString() {
        return displayName + " (" + id + ")";
    }
}