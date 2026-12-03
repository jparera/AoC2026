import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;

public class Day02 {

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input02.txt");
        var programs = Lines.asStrings(path);
        for (var program : programs) {
            terminal.printf("Program length: %d%n", program.length());
            var array = program.toCharArray();
            var part1 = distancePart1(array);
            terminal.printf("Part 1 Distance: %d%n", part1);
            var part2 = distancePart2(array);
            terminal.printf("Part 2 Distance: %d%n", part2);
        }
    }

    private static long distancePart1(char[] program) {
        var distance = 0L;
        var currentWaypoint = getWaypoint('r');
        for (var next : program) {
            var nextWaypoint = getWaypoint(next);
            var delta = nextWaypoint - currentWaypoint;
            distance += delta <= 0 ? delta + NUM_WAYPOINTS : delta;
            currentWaypoint = nextWaypoint;
        }
        return distance;
    }

    private static long distancePart2(char[] program) {
        var counters = new int[NUM_WAYPOINTS];
        for (var next : program) {
            var nextWaypoint = getWaypoint(next);
            counters[nextWaypoint]++;
        }
        var distance = 0L;
        var currentWaypoint = getWaypoint('r');
        for (int i = 0; i < program.length; i++) {
            for (int j = 0; j < NUM_WAYPOINTS; j++) {
                int candidate = currentWaypoint - j;
                int candidateWaypoint = candidate < 0 ? candidate + NUM_WAYPOINTS : candidate;
                if (counters[candidateWaypoint] > 0) {
                    var delta = candidateWaypoint - currentWaypoint;
                    distance += delta <= 0 ? delta + NUM_WAYPOINTS : delta;
                    counters[candidateWaypoint]--;
                    currentWaypoint = candidateWaypoint;
                    break;
                }
            }
        }
        return distance;
    }

    private static final int NUM_WAYPOINTS = 6;

    private static int getWaypoint(char c) {
        return switch (c) {
            case 'r' -> 0;
            case 'o' -> 1;
            case 'y' -> 2;
            case 'g' -> 3;
            case 'b' -> 4;
            case 'v' -> 5;
            default -> throw new IllegalArgumentException("Unknown waypoint: " + c);
        };
    }
}
