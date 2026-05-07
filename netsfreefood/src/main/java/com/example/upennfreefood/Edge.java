package com.example.upennfreefood;

/**
 * A weighted, undirected edge between two campus nodes.
 * Weight = walking distance in metres (derived from Haversine).
 */
public class Edge {

    private final CampusNode from;
    private final CampusNode to;
    private final double weightMetres;

    public Edge(CampusNode from, CampusNode to) {
        this.from = from;
        this.to = to;
        this.weightMetres = from.distanceTo(to);
    }

    /** Constructor when you want to set a custom weight (e.g. a path that isn't straight-line). */
    public Edge(CampusNode from, CampusNode to, double weightMetres) {
        this.from = from;
        this.to = to;
        this.weightMetres = weightMetres;
    }

    public CampusNode getFrom()          { return from; }
    public CampusNode getTo()            { return to; }
    public double     getWeightMetres()  { return weightMetres; }

    /** Returns the *other* endpoint given one endpoint. */
    public CampusNode getNeighbour(CampusNode node) {
        if (node.getId().equals(from.getId())) return to;
        if (node.getId().equals(to.getId()))   return from;
        throw new IllegalArgumentException("Node " + node.getId() + " is not an endpoint of this edge.");
    }

    @Override
    public String toString() {
        return String.format("%s <-> %s (%.0f m)", from.getId(), to.getId(), weightMetres);
    }
}