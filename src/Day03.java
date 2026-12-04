import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class Day03 {
    private static final char TREE = '#';

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input03.txt");
        var map = Lines.asCharMatrix(path);

        var cols = map[0].length;
        var rows = map.length;
        terminal.printf("Cols: %d%n", cols);
        terminal.printf("Rows: %d%n", rows);
        terminal.printf("Size: %d%n", rows * cols);

        var trees = new LinkedHashSet<Position>();
        for (var row = 0; row < rows; row++) {
            for (var col = 0; col < cols; col++) {
                if (map[row][col] == TREE) {
                    trees.add(new Position(row, col));
                }
            }
        }
        terminal.printf("Trees: %d%n", trees.size());
        terminal.printf("Part 1: %d%n", countPart1(trees));
        terminal.printf("Part 2: %d%n", countPart2(trees));
    }

    private static long countPart1(SequencedSet<Position> trees) {
        var treesInRow = new LinkedHashMap<Integer, SequencedSet<Position>>();
        for (var tree : trees) {
            treesInRow.computeIfAbsent(tree.row(), _ -> new LinkedHashSet<>()).add(tree);
        }
        var count = 0;
        for (var topLeft : trees) {
            var treesInSameRow = treesInRow.get(topLeft.row());
            treesInSameRow.removeFirst();
            for (var topRight : treesInSameRow) {
                var distance = topRight.col() - topLeft.col();
                var bottomLeft = new Position(topLeft.row() + distance, topLeft.col());
                var bottomRight = new Position(topRight.row() + distance, topRight.col());
                if (trees.contains(bottomLeft) && trees.contains(bottomRight)) {
                    count++;
                }
            }
        }
        return count;
    }

    private static long countPart2(SequencedSet<Position> trees) {
        var treesInSector = new TreeMap<Integer, NavigableMap<Integer, Position>>();
        for (var tree : trees) {
            treesInSector.computeIfAbsent(tree.row(), _ -> new TreeMap<>()).put(tree.col(), tree);
        }
        var count = 0L;
        for (var topLeft : trees) {
            var rowCandidates = treesInSector.tailMap(topLeft.row(), true).values();
            for (var rowCandidate : rowCandidates) {
                var topRightCandidates = rowCandidate.tailMap(topLeft.col(), false).values();
                for (var topRight : topRightCandidates) {
                    var rowDistance = topRight.row() - topLeft.row();
                    var colDistance = topRight.col() - topLeft.col();
                    var bottomLeft = new Position(topLeft.row() + colDistance, topLeft.col() - rowDistance);
                    var bottomRight = new Position(topRight.row() + colDistance, topRight.col() - rowDistance);
                    if (trees.contains(bottomLeft) && trees.contains(bottomRight)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    record Position(int row, int col) {
    }
}
