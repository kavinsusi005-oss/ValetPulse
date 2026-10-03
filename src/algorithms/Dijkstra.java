package algorithms;

import java.util.*;

public class Dijkstra {
    public static class Result {
        public List<Integer> path;
        public double totalDistance;
        public boolean found;

        public Result(List<Integer> path, double totalDistance, boolean found) {
            this.path = path;
            this.totalDistance = totalDistance;
            this.found = found;
        }
    }

    private static class DijkstraNode implements Comparable<DijkstraNode> {
        public int nodeId;
        public double distance;

        public DijkstraNode(int nodeId, double distance) {
            this.nodeId = nodeId;
            this.distance = distance;
        }

        @Override
        public int compareTo(DijkstraNode other) {
            return Double.compare(this.distance, other.distance);
        }
    }

    public static Result findShortestPath(Graph graph, int source, int destination) {
        Map<Integer, Double> distances = new HashMap<>();
        Map<Integer, Integer> previous = new HashMap<>();
        PriorityQueue<DijkstraNode> pq = new PriorityQueue<>();
        Set<Integer> visited = new HashSet<>();

        for (int node : graph.getAllNodes()) {
            distances.put(node, Double.MAX_VALUE);
        }
        distances.put(source, 0.0);
        pq.add(new DijkstraNode(source, 0.0));

        while (!pq.isEmpty()) {
            DijkstraNode current = pq.poll();
            
            if (!visited.add(current.nodeId)) {
                continue;
            }

            if (current.nodeId == destination) {
                break;
            }

            for (Graph.Edge edge : graph.getNeighbors(current.nodeId)) {
                if (visited.contains(edge.destination)) {
                    continue;
                }

                double newDist = distances.get(current.nodeId) + edge.weight;
                if (newDist < distances.get(edge.destination)) {
                    distances.put(edge.destination, newDist);
                    previous.put(edge.destination, current.nodeId);
                    pq.add(new DijkstraNode(edge.destination, newDist));
                }
            }
        }

        if (!distances.containsKey(destination) || distances.get(destination) == Double.MAX_VALUE) {
            return new Result(new ArrayList<>(), -1, false);
        }

        List<Integer> path = new ArrayList<>();
        int curr = destination;
        while (curr != source) {
            path.add(curr);
            curr = previous.get(curr);
        }
        path.add(source);
        Collections.reverse(path);

        return new Result(path, distances.get(destination), true);
    }

    public static void printPath(Graph graph, Result result) {
        if (!result.found) {
            System.out.println("No path found.");
            return;
        }
        System.out.println("Total distance: " + result.totalDistance);
        System.out.print("Path: ");
        for (int i = 0; i < result.path.size(); i++) {
            System.out.print(graph.getLabel(result.path.get(i)));
            if (i < result.path.size() - 1) {
                System.out.print(" -> ");
            }
        }
        System.out.println();
    }
}
