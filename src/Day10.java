import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Path;
import java.util.*;

public class Day10 {
    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input10.txt");
        var part1 = Lines.asBlocks(path).parallelStream().map(Region::parse)
                .mapToLong(Region::part1).reduce(1, Math::multiplyExact);
        terminal.printf("Part 1 Answer: %d\n", part1);
        var part2 = Lines.asBlocks(path).stream().map(Region::parse)
                .mapToLong(Region::part2).reduce(1, Math::multiplyExact);
        terminal.printf("Part 2 Answer: %d\n", part2);
    }

    private static final char PATH = '.';

    private static final char ROBOT = '@';

    private static final char CRYSTAL = '#';

    private static final char SHELTER = 'S';

    static class Region {
        private final int rows;

        private final int cols;

        private final char[][] map;

        private final Set<Position> starts;

        private final Set<Position> shelters;

        private Region(int rows, int cols, char[][] map, Set<Position> starts, Set<Position> shelters) {
            this.rows = rows;
            this.cols = cols;
            this.map = map;
            this.starts = starts;
            this.shelters = shelters;
        }

        public int part1() {
            return starts.parallelStream().mapToInt(this::shortestPath).sum();
        }

        private int shortestPath(Position start) {
            record State(Position position, int distance) {
            }

            var seen = new HashSet<Position>();
            var queue = new ArrayDeque<State>();

            seen.add(start);
            queue.offer(new State(start, 0));

            while (!queue.isEmpty()) {
                var current = queue.poll();
                if (shelters.contains(current.position())) {
                    return current.distance();
                }
                for (var direction : Direction.values()) {
                    var next = current.position().forward(direction);
                    if (seen.contains(next) || !isPath(next)) {
                        continue;
                    }
                    seen.add(next);
                    queue.offer(new State(next, current.distance() + 1));
                }
            }

            throw new IllegalStateException("I found no path to shelter!");
        }

        public int part2() {
            record State(int[] positions, int distance, int priority) {
            }

            var distanceToShelter = toArray(distanceToShelter());

            var bestSeen = new HashMap<BigInteger, Integer>();
            var queue = new PriorityQueue<State>(Comparator.comparingInt(State::priority).thenComparingInt(State::distance));

            var robots = this.starts.stream().mapToInt(this::toIndex).toArray();
            var shelters = this.shelters.stream().mapToInt(this::toIndex).toArray();

            var encodedShelters = encodePositions(shelters);
            bestSeen.put(encodePositions(robots), 0);
            queue.offer(new State(robots, 0, heuristic(distanceToShelter, robots)));

            while (!queue.isEmpty()) {
                var current = queue.poll();
                var encodedCurrentPositions = encodePositions(current.positions());
                if (current.distance() > bestSeen.getOrDefault(encodedCurrentPositions, Integer.MAX_VALUE)) {
                    continue;
                }
                if (encodedShelters.equals(encodedCurrentPositions)) {
                    return current.distance();
                }
                for (var direction : Direction.values()) {
                    var positions = current.positions();
                    var nextPositions = new int[positions.length];
                    for (var i = 0; i < positions.length; i++) {
                        var next = positions[i] + toIndex(direction.offset());
                        nextPositions[i] = isPath(next) ? next : positions[i];
                    }
                    var encodedNext = encodePositions(nextPositions);
                    var nextDistance = current.distance() + 1;
                    if (nextDistance >= bestSeen.getOrDefault(encodedNext, Integer.MAX_VALUE)) {
                        continue;
                    }
                    bestSeen.put(encodedNext, nextDistance);
                    queue.offer(new State(nextPositions, nextDistance, nextDistance + heuristic(distanceToShelter, nextPositions)));
                }
            }
            throw new IllegalStateException("I found no path to shelter!");
        }

        private int heuristic(int[] distanceToShelter, int[] positions) {
            int max = 0;
            for (var position : positions) {
                max = Math.max(max, distanceToShelter[position]);
            }
            return max;
        }

        private int[][] distanceToShelter() {
            record State(Position position, int distance) {
            }

            var distances = new int[rows][cols];
            var seen = new HashSet<Position>();
            var queue = new ArrayDeque<State>();
            for (var shelter : shelters) {
                seen.add(shelter);
                queue.offer(new State(shelter, 0));
            }
            while (!queue.isEmpty()) {
                var current = queue.poll();
                var currentPosition = current.position();
                distances[currentPosition.row()][currentPosition.col()] = current.distance();
                for (var direction : Direction.values()) {
                    var next = current.position().forward(direction);
                    if (seen.contains(next) || !isPath(next)) {
                        continue;
                    }
                    seen.add(next);
                    queue.offer(new State(next, current.distance() + 1));
                }
            }
            return distances;
        }

        private static int[] toArray(int[][] matrix) {
            return Arrays.stream(matrix).flatMapToInt(Arrays::stream).toArray();
        }

        public static BigInteger encodePositions(int[] positions) {
            var encoded = BigInteger.ZERO;
            for (int position : positions) {
                encoded = encoded.add(BigInteger.valueOf(position)).shiftLeft(16);
            }
            return encoded;
        }

        public static Region parse(List<String> lines) {
            var starts = new LinkedHashSet<Position>();
            var shelters = new LinkedHashSet<Position>();
            int rows = lines.size();
            int cols = lines.getFirst().length();
            var map = new char[rows][cols];
            for (int row = 0; row < rows; row++) {
                var line = lines.get(row);
                for (int col = 0; col < cols; col++) {
                    var c = line.charAt(col);
                    var p = new Position(row, col);
                    if (c != CRYSTAL) {
                        map[row][col] = PATH;
                        if (c == ROBOT) {
                            starts.add(p);
                        } else if (c == SHELTER) {
                            shelters.add(p);
                        }
                    } else {
                        map[row][col] = CRYSTAL;
                    }
                }
            }
            return new Region(rows, cols, map, starts, shelters);
        }

        private boolean isPath(Position position) {
            if (position.row() < 0 || position.row() >= rows) {
                return false;
            }
            if (position.col() < 0 || position.col() >= cols) {
                return false;
            }
            return map[position.row()][position.col()] == PATH;
        }

        private boolean isPath(int position) {
            return isPath(position / cols, position % cols);
        }

        private boolean isPath(int row, int col) {
            if (row < 0 || row >= rows) {
                return false;
            }
            if (col < 0 || col >= cols) {
                return false;
            }
            return map[row][col] == PATH;
        }

        private int toIndex(Position position) {
            return position.row() * cols + position.col();
        }

        private int toIndex(Offset offset) {
            return offset.row() * cols + offset.col();
        }
    }

    enum Direction {
        UP(new Offset(-1, 0)),
        DOWN(new Offset(1, 0)),
        LEFT(new Offset(0, -1)),
        RIGHT(new Offset(0, 1));

        private final Offset offset;

        Direction(Offset offset) {
            this.offset = offset;
        }

        public Offset offset() {
            return offset;
        }
    }

    record Offset(int row, int col) {
    }

    record Position(int row, int col) {
        public Position forward(Direction direction) {
            return add(direction.offset());
        }

        Position add(Offset offset) {
            return new Position(row + offset.row(), col + offset.col());
        }
    }
}
