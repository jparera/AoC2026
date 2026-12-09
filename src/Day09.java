import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class Day09 {
    private static final char OBSTRUCTION = '#';

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("test.txt");

        var mainboard = Lines.asCharMatrix(path);

        int rows = mainboard.length;
        int cols = mainboard[0].length;
        terminal.printf("Size: %dx%d%n", rows, cols);

        var tiles = new LinkedHashMap<Position, Tiles>();
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                var position = new Position(row, col);
                var tile = mainboard[row][col];
                if (tile != OBSTRUCTION) {
                    tiles.put(position, Tiles.from(tile));
                }
            }
        }
        terminal.printf("Tiles: %d%n", tiles.size());

        // Part 1: Partially-repaired mainboard.
        partiallyRepaired(tiles);
        var part1 = printingCost(tiles);

        // Part 2: Fully-repaired mainboard.
        fullyRepaired(tiles);
        var part2 = printingCost(tiles);

        terminal.printf("Part 1 Answer: %d\n", part1);
        terminal.printf("Part 2 Answer: %d\n", part2);
    }

    private static void partiallyRepaired(Map<Position, Tiles> tiles) {
        boolean changed;
        do {
            changed = false;
            for (var tile : tiles.entrySet()) {
                if (tile.getValue().isUndamaged()) {
                    continue;
                }
                var position = tile.getKey();
                var deducedType = deduceTileType(position, tiles);
                if (deducedType.size() == 1) {
                    var tileType = deducedType.getFirst();
                    tiles.put(position, tileType);
                    changed = true;
                }
            }
        } while (changed);
    }

    private static boolean fullyRepaired(Map<Position, Tiles> tiles) {
        // 1. Propagate all tiles that currently have only 1 valid shape.
        var changedPositions = new ArrayList<Position>();
        boolean changed;
        do {
            changed = false;
            for (var entry : tiles.entrySet()) {
                if (entry.getValue().isUndamaged()) {
                    continue;
                }
                var pos = entry.getKey();
                var candidates = deduceTileType(pos, tiles);
                if (candidates.isEmpty()) {
                    undo(tiles, changedPositions);
                    return false;
                }
                if (candidates.size() == 1) {
                    var chosen = candidates.getFirst();
                    tiles.put(pos, chosen);
                    changedPositions.add(pos);
                    changed = true;
                }
            }
        } while (changed);

        if (hasPrematureLoop(tiles)) {
            undo(tiles, changedPositions);
            return false;
        }

        // 2. Pick the damaged tile with the fewest candidate shapes.
        Position target = null;
        List<Tiles> bestCandidates = null;
        for (var entry : tiles.entrySet()) {
            if (entry.getValue().isUndamaged()) {
                continue;
            }
            var candidates = deduceTileType(entry.getKey(), tiles);
            if (bestCandidates == null || candidates.size() < bestCandidates.size()) {
                bestCandidates = candidates;
                target = entry.getKey();
            }
        }

        // 3. Base case: all damaged tiles filled — verify a single full loop.
        if (target == null) {
            if (isSingleLoop(tiles)) {
                return true;
            }
            undo(tiles, changedPositions);
            return false;
        }

        for (var candidate : bestCandidates) {
            tiles.put(target, candidate);
            if (fullyRepaired(tiles)) {
                return true;
            }
            tiles.put(target, Tiles.DAMAGED);
        }

        undo(tiles, changedPositions);
        return false;
    }

    private static void undo(Map<Position, Tiles> tiles, List<Position> positions) {
        for (var pos : positions) {
            tiles.put(pos, Tiles.DAMAGED);
        }
    }

    private static boolean hasPrematureLoop(Map<Position, Tiles> tiles) {
        int loopLength = findFirstLoopLength(tiles);
        return loopLength > 0 && loopLength < tiles.size();
    }

    private static boolean isSingleLoop(Map<Position, Tiles> tiles) {
        if (tiles.isEmpty()) {
            return false;
        }
        return findFirstLoopLength(tiles) == tiles.size();
    }

    private static int findFirstLoopLength(Map<Position, Tiles> tiles) {
        var checkedOpen = new HashSet<Position>();
        for (var entry : tiles.entrySet()) {
            var start = entry.getKey();
            if (entry.getValue().isDamaged() || checkedOpen.contains(start)) {
                continue;
            }
            var chain = new ArrayList<Position>();
            var chainSet = new HashSet<Position>();
            var currentPosition = start;
            Directions incoming = null;
            while (tiles.get(currentPosition).isUndamaged()) {
                chain.add(currentPosition);
                chainSet.add(currentPosition);
                var tile = tiles.get(currentPosition);
                Directions nextDirection = null;
                for (var direction : tile.directions()) {
                    if (!direction.equals(incoming)) {
                        nextDirection = direction;
                        break;
                    }
                }
                if (nextDirection == null) {
                    break;
                }
                var nextPosition = currentPosition.move(nextDirection);
                var nextTile = tiles.get(nextPosition);
                if (nextTile == null || (nextTile.isUndamaged() && !nextTile.canBeAccessFrom(nextDirection))) {
                    break;
                }
                if (nextPosition.equals(start)) {
                    return chain.size();
                }
                if (chainSet.contains(nextPosition)) {
                    int index = chain.indexOf(nextPosition);
                    return chain.size() - index;
                }
                currentPosition = nextPosition;
                incoming = nextDirection.reverse();
            }

            checkedOpen.addAll(chain);
        }
        return -1;
    }

    private static List<Tiles> deduceTileType(Position position, Map<Position, Tiles> tiles) {
        var connectableTiles = new ArrayList<Directions>();
        var undamagedTiles = new ArrayList<Directions>();
        for (var direction : Directions.values()) {
            var neighborPosition = position.move(direction);
            var neighborTile = tiles.get(neighborPosition);
            if (neighborTile == null) {
                continue;
            }
            if (neighborTile.isUndamaged()) {
                if (neighborTile.canBeAccessFrom(direction)) {
                    connectableTiles.add(direction);
                    undamagedTiles.add(direction);
                }
            } else if (hasAtLeastTwoOpenNeighbors(neighborPosition, tiles)) {
                connectableTiles.add(direction);
            }
        }
        if (undamagedTiles.size() > 2 || connectableTiles.size() < 2) {
            return List.of();
        }
        if (undamagedTiles.size() == 2) {
            return List.of(Tiles.connection(undamagedTiles.getFirst(), undamagedTiles.getLast()));
        } else if (connectableTiles.size() == 2) {
            return List.of(Tiles.connection(connectableTiles.getFirst(), connectableTiles.getLast()));
        } else {
            var deducedTiles = new HashSet<Tiles>();
            if (undamagedTiles.isEmpty()) {
                for (var d1 : connectableTiles) {
                    for (var d2 : connectableTiles) {
                        if (d1.equals(d2)) {
                            continue;
                        }
                        deducedTiles.add(Tiles.connection(d1, d2));
                    }
                }
            } else {
                var d1 = undamagedTiles.getFirst();
                for (var d2 : connectableTiles) {
                    if (d1.equals(d2)) {
                        continue;
                    }
                    deducedTiles.add(Tiles.connection(d1, d2));
                }
            }
            return new ArrayList<>(deducedTiles);
        }
    }

    private static boolean hasAtLeastTwoOpenNeighbors(Position position, Map<Position, Tiles> tiles) {
        int count = 0;
        for (var direction : Directions.values()) {
            var neighbour = tiles.get(position.add(direction.offset()));
            if (neighbour != null && neighbour.canBeAccessFrom(direction)) {
                if (++count >= 2) {
                    return true;
                }
            }
        }
        return false;
    }

    static long printingCost(Map<Position, Tiles> tiles) {
        return tiles.entrySet().stream().mapToLong(Day09::printingCost).sum();
    }

    static long printingCost(Map.Entry<Position, Tiles> entry) {
        return (long) entry.getKey().positionFactor() * entry.getValue().printingTime();
    }

    enum Tiles {
        DAMAGED('.', 0, Directions.UP, Directions.DOWN, Directions.LEFT, Directions.RIGHT),
        UP_DOWN('|', 2, Directions.UP, Directions.DOWN),
        LEFT_RIGHT('-', 3, Directions.LEFT, Directions.RIGHT),
        RIGHT_DOWN('F', 5, Directions.RIGHT, Directions.DOWN),
        LEFT_DOWN('7', 7, Directions.LEFT, Directions.DOWN),
        RIGHT_UP('L', 11, Directions.RIGHT, Directions.UP),
        LEFT_UP('J', 13, Directions.LEFT, Directions.UP);

        private static final Map<Directions, Map<Directions, Tiles>> CONNECTIONS = new HashMap<>();

        static {
            for (var value : values()) {
                if (value.isDamaged()) {
                    continue;
                }
                for (var d1 : value.directions) {
                    for (var d2 : value.directions) {
                        if (d1.equals(d2)) {
                            continue;
                        }
                        CONNECTIONS.computeIfAbsent(d1, _ -> new HashMap<>()).put(d2, value);
                    }
                }
            }
        }

        private final char tile;

        private final int printingTime;

        private final Set<Directions> directions;

        Tiles(char tile, int printingTime, Directions... directions) {
            this.tile = tile;
            this.printingTime = printingTime;
            this.directions = Set.of(directions);
        }

        static Tiles from(char c) {
            return switch (c) {
                case '.' -> DAMAGED;
                case '|' -> UP_DOWN;
                case '-' -> LEFT_RIGHT;
                case 'J' -> LEFT_UP;
                case 'L' -> RIGHT_UP;
                case '7' -> LEFT_DOWN;
                case 'F' -> RIGHT_DOWN;
                default -> throw new RuntimeException("Unknown tile!");
            };
        }

        public char tile() {
            return tile;
        }

        public int printingTime() {
            return printingTime;
        }

        private Set<Directions> directions() {
            return directions;
        }

        private boolean canBeAccessFrom(Directions direction) {
            return directions.contains(direction.reverse());
        }

        public boolean isDamaged() {
            return DAMAGED.equals(this);
        }

        public boolean isUndamaged() {
            return !DAMAGED.equals(this);
        }

        static Tiles connection(Directions a, Directions b) {
            return CONNECTIONS.get(a).get(b);
        }
    }

    enum Directions {
        UP,
        DOWN,
        RIGHT,
        LEFT;

        private static final Offset[] OFFSETS = new Offset[4];

        static {
            OFFSETS[Directions.UP.ordinal()] = new Offset(-1, 0);
            OFFSETS[Directions.DOWN.ordinal()] = new Offset(1, 0);
            OFFSETS[Directions.RIGHT.ordinal()] = new Offset(0, 1);
            OFFSETS[Directions.LEFT.ordinal()] = new Offset(0, -1);
        }

        public Offset offset() {
            return OFFSETS[ordinal()];
        }

        public Directions reverse() {
            return switch (this) {
                case UP -> DOWN;
                case DOWN -> UP;
                case RIGHT -> LEFT;
                case LEFT -> RIGHT;
            };
        }
    }

    record Position(int row, int col) {
        public Position move(Directions direction) {
            return add(direction.offset());
        }

        private Position add(Offset offset) {
            return new Position(row + offset.row(), col + offset.col());
        }

        public int positionFactor() {
            return 1 + row + 1000 * col;
        }
    }

    record Offset(int row, int col) {
    }
}