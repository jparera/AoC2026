import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.PriorityQueue;

public class Day01 {
    private static final int TOP_3 = 3;

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input01.txt");

        var counters = new HashMap<Integer, Crate>();

        for (var line : Lines.asStrings(path)) {
            var id = Integer.parseInt(line);
            var crate = counters.computeIfAbsent(id, Crate::new);
            crate.increment();
        }

        var minHeap = new PriorityQueue<Crate>();
        var maxHeap = new PriorityQueue<Crate>(Comparator.reverseOrder());

        counters.values().forEach(crate -> {
            // Part 1: Get the top 3 crates with the most counts
            minHeap.offer(crate);
            if(minHeap.size() > TOP_3) {
                // Remove the crate with the least count from the minHeap
                minHeap.poll();
            }
            // Part 2: Get the top 3 crates with the least counts
            maxHeap.offer(crate);
            if (maxHeap.size() > TOP_3) {
                // Remove the crate with the most count from the maxHeap
                maxHeap.poll();
            }
        });

        var part1 = 1L;
        var part2 = 1L;

        for (var crate : minHeap) {
            part1 *= crate.id();
        }

        for (var crate : maxHeap) {
            part2 *= crate.id();
        }

        terminal.printf("%s\n", part1);
        terminal.printf("%s\n", part2);
    }

    static class Crate implements Comparable<Crate> {
        private final int id;

        private int count;

        public Crate(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public void increment() {
            count++;
        }

        @Override
        public int compareTo(Crate other) {
            return Integer.compare(this.count, other.count);
        }
    }
}
