import util.Lines;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;

public class Day08 {
    private static final long PART2_START_OFFSET = 100_000_000_000_000L;

    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input08.txt");
        var lines = Lines.asStrings(path);
        var seed = lines.get(0).split(" ")[1];
        var pwStart = Integer.parseInt(lines.get(1).split(" ")[2]);
        var pwLength = Integer.parseInt(lines.get(2).split(" ")[2]);
        terminal.printf("Seed: %s Password start: %d Password length: %d%n", seed, pwStart, pwLength);
        var part1 = generatePasswordPart1(seed, pwStart, pwLength);
        terminal.printf("Part 1: %s%n", part1);
        var part2 = generatePasswordPart2(seed, pwStart + PART2_START_OFFSET, pwLength);
        terminal.printf("Part 2: %s%n", part2);
    }

    private static String generatePasswordPart1(String seed, int pwStart, int pwLength) {
        var buffer = new StringBuilder(seed);
        for (int start = 0, end = 1; ; start++, end += 2) {
            if (buffer.length() >= pwStart + pwLength) {
                break;
            }
            for (int i = end - 1; i >= start; i--) {
                buffer.append(buffer.charAt(i));
            }
        }
        return buffer.substring(pwStart - 1, pwStart - 1 + pwLength);
    }

    private static String generatePasswordPart2(String seed, long pwStart, int pwLength) {
        var start = pwStart - 1;
        var password = new StringBuilder(pwLength);
        for (int i = 0; i < pwLength; i++) {
            password.append(charAtAbsolute(seed, start + i));
        }
        return password.toString();
    }

    private static char charAtAbsolute(String seed, long absoluteIndex) {
        long index = absoluteIndex;
        var seedLength = seed.length();
        while (index >= seedLength) {
            long offset = index - seedLength;
            long step = stepForOffset(offset);
            long stepStart = seedLength + triangular(step - 1);
            long offsetInStep = index - stepStart;
            index = 2L * (step - 1) - offsetInStep;
        }
        return seed.charAt((int) index);
    }

    private static long stepForOffset(long offset) {
        long lo = 1;
        long hi = 1;
        while (triangular(hi) <= offset) {
            hi <<= 1;
        }
        while (lo < hi) {
            long mid = (lo + hi) >>> 1;
            if (triangular(mid) <= offset) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    private static long triangular(long n) {
        return n * (n + 1) / 2;
    }
}
