import util.Lines;
import util.Numbers;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class Day05 {
    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input05.txt");
        var buttons = Lines.asStrings(path).stream()
                .map(Day05::parseOf).findFirst().orElseThrow().toArray(Button[]::new);
        terminal.printf("Part 1: %d%n", part1(buttons));
        terminal.printf("Part 2: %d%n", part2(buttons));
    }

    private static long part1(Button[] buttons) {
        var part1 = new Part1(buttons);
        part1.dfs(0, 3);
        return part1.values.stream().mapToLong(Long::longValue).sum();
    }

    private static class Part1 {
        private final Button[] buttons;

        private final Set<Long> values = new HashSet<>();

        Part1(Button[] buttons) {
            this.buttons = buttons;
        }

        private void dfs(long value, int depth) {
            values.add(value);
            if (depth == 0) {
                return;
            }
            for (var button : buttons) {
                dfs(button.apply(value), depth - 1);
            }
        }
    }

    private static final int MAX_VALUE = 9999;

    private static long part2(Button[] buttons) {
        var next = new int[buttons.length][MAX_VALUE + 1];
        for (int i = 0; i < buttons.length; i++) {
            for (int j = 0; j <= MAX_VALUE; j++) {
                next[i][j] = Math.toIntExact(buttons[i].apply(j));
            }
        }
        var found = new boolean[MAX_VALUE + 1];
        var queue = new ArrayDeque<Integer>();
        found[0] = true;
        queue.offer(0);
        while (!queue.isEmpty()) {
            int current = queue.poll();
            for (int i = 0; i < buttons.length; i++) {
                int value = next[i][current];
                if (value > MAX_VALUE || found[value]) {
                    continue;
                }
                found[value] = true;
                queue.offer(value);
            }
        }
        var sum = 0L;
        for (int i = 0; i < MAX_VALUE + 1; i++) {
            if (found[i]) {
                sum += i;
            }
        }
        return sum;
    }

    private static List<Button> parseOf(String line) {
        return Pattern.compile(" ").splitAsStream(line).map(Button::parseOf).toList();
    }

    static interface Button {
        long apply(long value);

        public static Button parseOf(String text) {
            var values = Numbers.asIntStream(text).toArray();
            if (values.length == 0) {
                if (text.contains("o")) {
                    return Octal.INSTANCE;
                } else if (text.contains("b")) {
                    return Backspace.INSTANCE;
                }
            } else if (values.length == 2) {
                return new Replace(values[0], values[1]);
            } else if (values.length == 1) {
                if (text.contains("*")) {
                    return new Multiply(values[0]);
                } else if (text.contains("/")) {
                    return new Divide(values[0]);
                } else {
                    return new Append(values[0]);
                }
            }
            throw new IllegalArgumentException("Unknown button!");
        }
    }

    private static class Append implements Button {
        private final String operand;

        private final int defaultValue;

        Append(int operand) {
            this.operand = Integer.toString(operand, 10);
            this.defaultValue = operand;
        }

        @Override
        public long apply(long value) {
            if (value == 0) {
                return defaultValue;
            }
            return Long.parseLong(Long.toString(value, 10) + operand);
        }

        @Override
        public String toString() {
            return String.format("[%d]", defaultValue);
        }
    }

    private record Multiply(int operand) implements Button {

        @Override
        public long apply(long value) {
            return Math.multiplyExact(value, operand);
        }

        @Override
        public String toString() {
            return String.format("[*%d]", operand);
        }
    }

    private record Divide(int operand) implements Button {

        @Override
        public long apply(long value) {
            return Math.divideExact(value, operand);
        }

        @Override
        public String toString() {
            return String.format("[/%d]", operand);
        }
    }

    private static class Replace implements Button {
        private final char src;

        private final char dst;

        Replace(int src, int dst) {
            this.src = (char) (src + '0');
            this.dst = (char) (dst + '0');
        }

        @Override
        public long apply(long value) {
            return Long.parseLong(Long.toString(value).replace(src, dst));
        }

        @Override
        public String toString() {
            return String.format("[%s->%s]", src, dst);
        }
    }

    private static class Octal implements Button {
        static final Octal INSTANCE = new Octal();

        @Override
        public long apply(long value) {
            return Long.parseLong(Long.toString(value, 8));
        }

        @Override
        public String toString() {
            return "[oct]";
        }
    }

    private static class Backspace implements Button {
        static final Backspace INSTANCE = new Backspace();

        @Override
        public long apply(long value) {
            var text = Long.toString(value);
            if (text.length() == 1) {
                return 0L;
            }
            return Long.parseLong(text.substring(0, text.length() - 1));
        }

        @Override
        public String toString() {
            return "[bksp]";
        }
    }
}
