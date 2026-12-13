import util.Lines;
import util.Strings;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.ObjLongConsumer;

public class Day12 {
    private static final char WORKSHOP = 'T';

    private static final char WALL = '#';

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input12.txt");
        var rooms = Rooms.parse(path);

        var part1 = rooms.shortestPath(8);
        terminal.printf("Part 1 Answer: %d\n", part1);
    }

    public static class Rooms {
        private final int[] indexesByName;

        private final Room[] rooms;

        private Rooms(int[] indexesByName, Room[] rooms) {
            this.indexesByName = indexesByName;
            this.rooms = rooms;
        }

        public long shortestPath(int recursiveExpansions) {
            var current = new ArrayList<Map<Door, Map<Door, Long>>>(rooms.length);
            for (var room : rooms) {
                current.add(mundaneDoorDistances(room));
            }

            int workshopIndex = indexesByName[WORKSHOP];
            if (workshopIndex < 0) {
                throw new IllegalStateException("Workshop room '" + WORKSHOP + "' not found!");
            }

            long subSize = rooms[0].mundaneSize();
            // Run recursiveExpansions + 1 passes (0..recursiveExpansions) on top of the mundane base level.
            for (int iteration = 0; iteration <= recursiveExpansions; iteration++) {
                var next = new ArrayList<Map<Door, Map<Door, Long>>>(rooms.length);
                for (var room : rooms) {
                    if (iteration == recursiveExpansions && room.name() != WORKSHOP) {
                        next.add(Map.of());
                        continue;
                    }
                    next.add(recursiveDoorDistances(room, subSize, current));
                }
                current = next;
                subSize = Math.multiplyExact(subSize, rooms[0].recursiveSize());
            }

            long best = Long.MAX_VALUE;
            for (var startEntry : current.get(workshopIndex).entrySet()) {
                var startDoor = startEntry.getKey();
                if (startDoor.side() != Direction.LEFT) {
                    continue;
                }
                for (var exitEntry : startEntry.getValue().entrySet()) {
                    var exitDoor = exitEntry.getKey();
                    var distance = exitEntry.getValue();
                    if (exitDoor.side() == Direction.RIGHT) {
                        best = Math.min(best, distance);
                    }
                }
            }
            if (best == Long.MAX_VALUE) {
                throw new IllegalStateException("No path found from LEFT to RIGHT!");
            }
            return best;
        }

        private Map<Door, Map<Door, Long>> mundaneDoorDistances(Room room) {
            record State(Position position, long distance) {
            }

            var outerDoors = findMundaneOuterDoors(room);
            var result = new HashMap<Door, Map<Door, Long>>();

            for (var startEntry : outerDoors.entrySet()) {
                var startPos = startEntry.getKey();
                var startDoor = startEntry.getValue();
                var exits = new HashMap<Door, Long>();
                var seen = new HashSet<Position>();
                var queue = new ArrayDeque<State>();

                seen.add(startPos);
                queue.offer(new State(startPos, 0L));

                while (!queue.isEmpty()) {
                    var current = queue.poll();
                    var pos = current.position();
                    var exitDoor = outerDoors.get(pos);
                    if (exitDoor != null && !exitDoor.equals(startDoor)) {
                        exits.put(exitDoor, current.distance());
                    }
                    for (var direction : Direction.values()) {
                        var next = pos.move(direction);
                        if (!room.inBounds(next, room.mundaneSize()) || room.isWall(next) || !seen.add(next)) {
                            continue;
                        }
                        queue.offer(new State(next, current.distance() + 1));
                    }
                }
                if (!exits.isEmpty()) {
                    result.put(startDoor, exits);
                }
            }
            return result;
        }

        private Map<Position, Door> findMundaneOuterDoors(Room room) {
            int size = room.mundaneSize();
            var outerDoors = new HashMap<Position, Door>();
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    var pos = new Position(r, c);
                    if (room.isWall(pos)) {
                        continue;
                    }
                    if (r == 0) {
                        outerDoors.put(pos, new Door(Direction.UP, c));
                    } else if (r == size - 1) {
                        outerDoors.put(pos, new Door(Direction.DOWN, c));
                    } else if (c == 0) {
                        outerDoors.put(pos, new Door(Direction.LEFT, r));
                    } else if (c == size - 1) {
                        outerDoors.put(pos, new Door(Direction.RIGHT, r));
                    }
                }
            }
            return outerDoors;
        }

        private Map<Door, Map<Door, Long>> recursiveDoorDistances(
                Room room,
                long subSize,
                List<Map<Door, Map<Door, Long>>> subRoomDistances) {
            record Node(Position subRoomPos, Door localDoor) {
            }
            record State(Node node, long distance) {
            }

            int size = room.recursiveSize();
            // Translate between local sub-room doors (used inside Dijkstra) and global doors on this room's outer border.
            var localToGlobalOuterDoors = new HashMap<Node, Door>();
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    var subRoomPos = new Position(r, c);
                    for (var localDoor : roomTransitions(room, subRoomPos, subRoomDistances).keySet()) {
                        if (!isOnOuterBorder(size, subRoomPos, localDoor.side())) {
                            continue;
                        }
                        long borderIndex = localDoor.side().borderIndex(subRoomPos);
                        var globalDoor = new Door(localDoor.side(), borderIndex * subSize + localDoor.offset());
                        localToGlobalOuterDoors.put(new Node(subRoomPos, localDoor), globalDoor);
                    }
                }
            }

            var result = new HashMap<Door, Map<Door, Long>>();
            for (var startEntry : localToGlobalOuterDoors.entrySet()) {
                var startNode = startEntry.getKey();
                var startGlobalDoor = startEntry.getValue();
                var globalExits = new HashMap<Door, Long>();
                var best = new HashMap<Node, Long>();
                var queue = new PriorityQueue<State>(Comparator.comparingLong(State::distance));
                ObjLongConsumer<Node> relax = (nextNode, nextDistance) -> {
                    if (nextDistance < best.getOrDefault(nextNode, Long.MAX_VALUE)) {
                        best.put(nextNode, nextDistance);
                        queue.offer(new State(nextNode, nextDistance));
                    }
                };

                best.put(startNode, 0L);
                queue.offer(new State(startNode, 0L));

                while (!queue.isEmpty()) {
                    var current = queue.poll();
                    var node = current.node();
                    if (current.distance() > best.getOrDefault(node, Long.MAX_VALUE)) {
                        continue;
                    }

                    var exitGlobalDoor = localToGlobalOuterDoors.get(node);
                    if (exitGlobalDoor != null && !exitGlobalDoor.equals(startGlobalDoor)) {
                        globalExits.put(exitGlobalDoor, current.distance());
                    }

                    // 1. Cross inside the current sub-room to any reachable local exit door.
                    var subRoomPos = node.subRoomPos();
                    var localDoor = node.localDoor();
                    var internalLocalExits = roomTransitions(room, subRoomPos, subRoomDistances).get(localDoor);
                    if (internalLocalExits != null) {
                        for (var exitEntry : internalLocalExits.entrySet()) {
                            var nextLocalDoor = exitEntry.getKey();
                            var internalDistance = exitEntry.getValue();
                            relax.accept(new Node(subRoomPos, nextLocalDoor), current.distance() + internalDistance);
                        }
                    }

                    // 2. Step across the current local door into the adjacent sub-room.
                    var side = localDoor.side();
                    var neighborPos = subRoomPos.move(side);
                    if (!room.inBounds(neighborPos, size)) {
                        continue;
                    }
                    var neighborLocalDoor = new Door(side.opposite(), localDoor.offset());
                    if (!roomTransitions(room, neighborPos, subRoomDistances).containsKey(neighborLocalDoor)) {
                        continue;
                    }
                    relax.accept(new Node(neighborPos, neighborLocalDoor), current.distance() + 1);
                }

                if (!globalExits.isEmpty()) {
                    result.put(startGlobalDoor, globalExits);
                }
            }
            return result;
        }

        private Map<Door, Map<Door, Long>> roomTransitions(
                Room room,
                Position subRoomPos,
                List<Map<Door, Map<Door, Long>>> subRoomDistances) {
            char subRoom = room.subRoomAt(subRoomPos);
            int index = indexesByName[subRoom];
            if (index < 0) {
                throw new IllegalStateException("Unknown room: " + subRoom);
            }
            return subRoomDistances.get(index);
        }

        private static boolean isOnOuterBorder(int size, Position pos, Direction side) {
            return switch (side) {
                case UP -> pos.row() == 0;
                case DOWN -> pos.row() == size - 1;
                case LEFT -> pos.col() == 0;
                case RIGHT -> pos.col() == size - 1;
            };
        }

        public static Rooms parse(Path path) throws IOException {
            var rooms = new ArrayList<Room>();
            var blocks = Lines.asBlocks(path);
            var indexesByName = new int[256];
            Arrays.fill(indexesByName, -1);
            var it = blocks.iterator();
            while (it.hasNext()) {
                var blockIndex = 0;
                char name = ' ';
                List<String> recursiveLines = List.of();
                List<String> mundaneLines = List.of();
                do {
                    var block = it.next();
                    switch (blockIndex) {
                        case 0 -> {
                            var line = block.getFirst();
                            // Header format: Room "K":
                            name = line.charAt(line.length() - 3);
                        }
                        case 1 -> recursiveLines = block;
                        case 2 -> mundaneLines = block;
                    }
                    blockIndex = (blockIndex + 1) % 4;
                } while (it.hasNext() && blockIndex != 0);
                var room = new Room(
                        name,
                        Strings.asCharMatrix(recursiveLines.stream()),
                        Strings.asCharMatrix(mundaneLines.stream())
                );
                if (!rooms.isEmpty()) {
                    var first = rooms.getFirst();
                    if (room.recursiveSize() != first.recursiveSize() || room.mundaneSize() != first.mundaneSize()) {
                        throw new IllegalArgumentException("Inconsistent room dimensions for room: " + name);
                    }
                }
                indexesByName[name] = rooms.size();
                rooms.add(room);
            }
            if (rooms.isEmpty()) {
                throw new IllegalStateException("No rooms parsed from " + path);
            }
            return new Rooms(indexesByName, rooms.toArray(Room[]::new));
        }
    }

    record Room(char name, char[][] recursiveMap, char[][] mundaneMap) {
        Room {
            assertSquare(recursiveMap, "recursive");
            assertSquare(mundaneMap, "mundane");
        }

        private static void assertSquare(char[][] map, String kind) {
            if (map.length == 0) {
                throw new IllegalArgumentException("Empty " + kind + " map");
            }
            for (var row : map) {
                if (row.length != map.length) {
                    throw new IllegalArgumentException("Non-square " + kind + " map");
                }
            }
        }

        public int recursiveSize() {
            return recursiveMap.length;
        }

        public int mundaneSize() {
            return mundaneMap.length;
        }

        public char subRoomAt(Position pos) {
            return recursiveMap[pos.row()][pos.col()];
        }

        public boolean inBounds(Position pos, int size) {
            return pos.row() >= 0 && pos.row() < size && pos.col() >= 0 && pos.col() < size;
        }

        public boolean isWall(Position pos) {
            return mundaneMap[pos.row()][pos.col()] == WALL;
        }
    }

    record Door(Direction side, long offset) {
    }

    enum Direction {
        RIGHT(new Offset(0, 1)),
        DOWN(new Offset(1, 0)),
        UP(new Offset(-1, 0)),
        LEFT(new Offset(0, -1));

        private final Offset offset;

        Direction(Offset offset) {
            this.offset = offset;
        }

        public Offset offset() {
            return offset;
        }

        public Direction opposite() {
            return switch (this) {
                case UP -> DOWN;
                case DOWN -> UP;
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
            };
        }

        public long borderIndex(Position pos) {
            return switch (this) {
                case UP, DOWN -> pos.col();
                case LEFT, RIGHT -> pos.row();
            };
        }
    }

    record Offset(int row, int col) {
    }

    record Position(int row, int col) {
        public Position move(Direction direction) {
            return new Position(row + direction.offset().row(), col + direction.offset().col());
        }
    }
}
