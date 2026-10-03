package algorithms;

import java.util.*;

public class Graph {
    public static class Edge {
        public int destination;
        public double weight;

        public Edge(int destination, double weight) {
            this.destination = destination;
            this.weight = weight;
        }
    }

    private Map<Integer, List<Edge>> adjacencyList;
    private Map<Integer, String> labels;
    private int edgeCount;

    public Graph() {
        adjacencyList = new HashMap<>();
        labels = new HashMap<>();
        edgeCount = 0;
    }

    public void addNode(int nodeId, String label) {
        adjacencyList.putIfAbsent(nodeId, new ArrayList<>());
        labels.put(nodeId, label);
    }

    public void addEdge(int from, int to, double weight) {
        addNode(from, labels.getOrDefault(from, "Node " + from));
        addNode(to, labels.getOrDefault(to, "Node " + to));
        adjacencyList.get(from).add(new Edge(to, weight));
        adjacencyList.get(to).add(new Edge(from, weight));
        edgeCount++;
    }

    public List<Edge> getNeighbors(int nodeId) {
        return adjacencyList.getOrDefault(nodeId, new ArrayList<>());
    }

    public String getLabel(int nodeId) {
        return labels.getOrDefault(nodeId, "Unknown");
    }

    public Set<Integer> getAllNodes() {
        return adjacencyList.keySet();
    }

    public void displayGraph() {
        for (int node : adjacencyList.keySet()) {
            System.out.print(getLabel(node) + " (" + node + ") -> ");
            for (Edge edge : adjacencyList.get(node)) {
                System.out.print(getLabel(edge.destination) + " [" + edge.weight + "], ");
            }
            System.out.println();
        }
    }

    public int getNodeCount() {
        return adjacencyList.size();
    }

    public int getEdgeCount() {
        return edgeCount;
    }
}
