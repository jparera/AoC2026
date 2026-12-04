import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;

public class Day04 {

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input04.txt");
        var lines = Lines.asStrings(path);
        lines.forEach(terminal::println);
        var part1 = lines.stream().mapToInt(Day04::shortestPrefix).sum();
        terminal.printf("Part 1: %d%n", part1);
        var part2 = shortestPrefix(String.join("", lines));
        terminal.printf("Part 2: %d%n", part2);
    }

    private static final char WILDCARD = '?';

    private static int shortestPrefix(String barcode) {
        for (int i = 1; i < barcode.length(); i++) {
            if (isValid(i, barcode)) {
                return i;
            }
        }
        return barcode.length();
    }

    private static boolean isValid(int length, String barcode) {
        var prefix = new char[length];
        int i = 0;
        for (; i < length; i++) {
            prefix[i] = barcode.charAt(i);
        }
        for (int j = 0; i < barcode.length(); i++, j = (j + 1) % length) {
            var ci = barcode.charAt(i);
            var cj = prefix[j];
            if (cj != ci) {
                if (ci == WILDCARD) {
                    continue;
                } else if (cj == WILDCARD) {
                    prefix[j] = ci;
                    continue;
                }
                return false;
            }
        }
        return true;
    }
}
