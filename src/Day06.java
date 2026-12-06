import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class Day06 {
    private static final Map<Integer, Point> KNOWN_LIGHTS = new HashMap<>();

    static {
        KNOWN_LIGHTS.put(1, new Point(47, 30));
        KNOWN_LIGHTS.put(2, new Point(29, 59));
        KNOWN_LIGHTS.put(3, new Point(56, 35));
    }

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input06.txt");
        var grid = Grid.from(path);
        terminal.printf("Part 1: %d%n", grid.solvePart1());
        var point = grid.solvePart2(2026);
        terminal.printf("Part 2: %d,%d%n", point.row(), point.col());
    }

    private static class Grid {
        private final Map<Integer, Set<Integer>> adjacentsById;

        private final Map<Integer, Point> lights = new HashMap<>(KNOWN_LIGHTS);

        private Grid(Map<Integer, Set<Integer>> adjacentsById) {
            this.adjacentsById = adjacentsById;
        }

        public static Grid from(Path path) throws IOException {
            var connections = Lines.asUnsignedIntArrays(path);
            var adjacentsById = new HashMap<Integer, Set<Integer>>();

            for (var ids : connections) {
                var adjacents = adjacentsById.computeIfAbsent(ids[0], _ -> new HashSet<>());
                for (int i = 1; i < ids.length; i++) {
                    adjacentsById.computeIfAbsent(ids[i], _ -> new HashSet<>()).add(ids[0]);
                    adjacents.add(ids[i]);
                }
            }
            return new Grid(adjacentsById);
        }

        public int solvePart1() {
            var cornerIds = new ArrayList<Integer>();
            for (var entry : adjacentsById.entrySet()) {
                if (entry.getValue().size() == 2) {
                    cornerIds.add(entry.getKey());
                }
            }
            return distancesFrom(cornerIds).sequencedKeySet().getLast();
        }

        public Point solvePart2(int requestedId) {
            while (true) {
                var candidates = candidates(requestedId);
                if (candidates.size() == 1) {
                    return candidates.iterator().next();
                }
                var locatedAny = false;
                for (var otherId : adjacentsById.keySet()) {
                    if (lights.containsKey(otherId)) {
                        continue;
                    }
                    var otherCandidates = candidates(otherId);
                    if (otherCandidates.size() == 1) {
                        lights.put(otherId, otherCandidates.iterator().next());
                        locatedAny = true;
                        break;
                    }
                }
                if (!locatedAny) {
                    throw new IllegalStateException("Unable to determine the remaining light coordinates");
                }
            }
        }

        private Collection<Point> candidates(int requestedId) {
            var candidatesPoints = new ArrayList<Collection<Point>>();
            for (var light : lights.entrySet()) {
                var id = light.getKey();
                var point = light.getValue();
                var from = distancesFrom(id);
                var distance = from.get(requestedId);
                var pointsAtDistance = point.at(offsetsAt(distance));
                candidatesPoints.add(pointsAtDistance);
            }
            var it = candidatesPoints.iterator();
            var candidates = it.next();
            while (it.hasNext()) {
                candidates.retainAll(it.next());
            }
            return candidates;
        }

        private final Map<Integer, SequencedMap<Integer, Integer>> memo = new HashMap<>();

        private SequencedMap<Integer, Integer> distancesFrom(Integer id) {
            if (memo.containsKey(id)) {
                return memo.get(id);
            }
            var sortedIds = distancesFrom(List.of(id));
            memo.put(id, sortedIds);
            return sortedIds;
        }

        private SequencedMap<Integer, Integer> distancesFrom(List<Integer> ids) {
            var queue = new ArrayDeque<int[]>();
            var seen = new LinkedHashMap<Integer, Integer>();
            for (var id : ids) {
                seen.put(id, 0);
                queue.offer(new int[]{id, 0});
            }
            while (!queue.isEmpty()) {
                var current = queue.poll();
                var id = current[0];
                var distance = current[1];
                for (var adjacent : adjacentsById.get(id)) {
                    if (seen.containsKey(adjacent)) {
                        continue;
                    }
                    seen.put(adjacent, distance + 1);
                    queue.offer(new int[]{adjacent, distance + 1});
                }
            }
            return seen;
        }

        private static Set<Offset> offsetsAt(int distance) {
            var offsets = new HashSet<Offset>();
            for (int row = 0; row <= distance; row++) {
                int col = distance - row;
                offsets.add(new Offset(row, col));
                offsets.add(new Offset(-row, col));
                offsets.add(new Offset(row, -col));
                offsets.add(new Offset(-row, -col));
            }
            return offsets;
        }
    }

    private record Point(int row, int col) {
        Collection<Point> at(Collection<Offset> offsets) {
            var points = new HashSet<Point>();
            for (var offset : offsets) {
                points.add(at(offset));
            }
            return points;
        }

        Point at(Offset offset) {
            return new Point(row + offset.row, col + offset.col);
        }
    }

    private record Offset(int row, int col) {
    }
}
