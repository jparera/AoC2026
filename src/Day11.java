import util.Lines;
import util.Numbers;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.LongPredicate;

public class Day11 {
    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input11.txt");
        var instructions = Lines.asStrings(path).stream().map(Instruction::parse).toList();

        var part1 = execute(instructions, 2026);
        terminal.printf("Part 1 Answer: %d\n", part1);

        List<Range> outputs = new ArrayList<>();
        outputs.add(new Range(2026, 2026));
        for (var instruction : instructions.reversed()) {
            outputs = instruction.reverseOutputs(outputs);
        }
        var part2 = outputs.stream().mapToLong(Range::length).reduce(0L, Math::addExact);
        terminal.printf("Part 2 Answer: %d\n", part2);
    }

    private static long execute(List<Instruction> instructions, long value) {
        long acc = value;
        for (var instruction : instructions) {
            acc = instruction.execute(acc);
        }
        return acc;
    }

    static class Instruction {
        private final Op op;

        private final Op reverse;

        private final ConditionType conditionType;

        private final long threshold;

        private final LongPredicate predicate;

        private Instruction(Op op, Op reverse, ConditionType conditionType, long threshold, LongPredicate predicate) {
            this.op = op;
            this.reverse = reverse;
            this.conditionType = conditionType;
            this.threshold = threshold;
            this.predicate = predicate;
        }

        public long execute(long value) {
            if (predicate.test(value)) {
                return op.apply(value);
            }
            return value;
        }

        public List<Range> reverseOutputs(List<Range> outputs) {
            var trueInput = trueInputBounds();
            var falseInput = falseInputBounds();
            var candidates = new ArrayList<Range>();
            for (var output : outputs) {
                var start = reverse.apply(output.start());
                var end = reverse.apply(output.end());
                var input = new Range(Math.min(start, end), Math.max(start, end));
                input.intersect(trueInput).ifPresent(candidates::add);
                falseInput.flatMap(output::intersect).ifPresent(candidates::add);
            }
            return Range.mergeAll(candidates);
        }

        private Range trueInputBounds() {
            return switch (conditionType) {
                case NONE -> new Range(Long.MIN_VALUE, Long.MAX_VALUE);
                case GT -> new Range(Math.incrementExact(threshold), Long.MAX_VALUE);
                case LT -> new Range(Long.MIN_VALUE, Math.decrementExact(threshold));
            };
        }

        private Optional<Range> falseInputBounds() {
            return Optional.ofNullable(switch (conditionType) {
                case NONE -> null;
                case GT -> new Range(Long.MIN_VALUE, threshold);
                case LT -> new Range(threshold, Long.MAX_VALUE);
            });
        }

        public static Instruction parse(String line) {
            var numbers = Numbers.asLongStream(line).toArray();
            Op op;
            Op reverse;
            LongPredicate predicate;
            final long constant = numbers[0];
            if (line.indexOf('+') >= 0) {
                op = value -> Math.addExact(value, constant);
                reverse = value -> Math.subtractExact(value, constant);
            } else {
                op = value -> Math.subtractExact(constant, value);
                reverse = value -> Math.subtractExact(constant, value);
            }
            ConditionType conditionType;
            final long threshold = numbers.length == 2 ? numbers[1] : 0;
            if (line.indexOf('>') >= 0) {
                conditionType = ConditionType.GT;
                predicate = value -> value > threshold;
            } else if (line.indexOf('<') >= 0) {
                conditionType = ConditionType.LT;
                predicate = value -> value < threshold;
            } else {
                conditionType = ConditionType.NONE;
                predicate = _ -> true;
            }
            return new Instruction(op, reverse, conditionType, threshold, predicate);
        }

        interface Op {
            long apply(long value);
        }
    }

    enum ConditionType {
        NONE,
        LT,
        GT,
    }

    record Range(long start, long end) {
        public boolean overlaps(Range other) {
            return this.start <= other.end && this.end >= other.start;
        }

        public Optional<Range> intersect(Range other) {
            if (!overlaps(other)) {
                return Optional.empty();
            }
            return Optional.of(new Range(Math.max(start, other.start), Math.min(end, other.end)));
        }

        public boolean overlapsOrAdjacent(Range other) {
            Range first = start <= other.start ? this : other;
            Range second = start <= other.start ? other : this;
            return first.end >= second.start || first.end + 1 == second.start;
        }

        public Range merge(Range other) {
            if (!overlapsOrAdjacent(other)) {
                throw new IllegalArgumentException("Ranges cannot be merged.");
            }
            return new Range(Math.min(this.start, other.start), Math.max(this.end, other.end));
        }

        public static List<Range> mergeAll(Collection<Range> ranges) {
            if (ranges == null || ranges.isEmpty()) {
                return List.of();
            }
            var sorted = new ArrayList<>(ranges);
            sorted.sort(Comparator.comparingLong(Range::start).thenComparingLong(Range::end));

            var merged = new ArrayList<Range>();
            var current = sorted.getFirst();
            for (int i = 1; i < sorted.size(); i++) {
                var next = sorted.get(i);
                if (current.overlapsOrAdjacent(next)) {
                    current = current.merge(next);
                } else {
                    merged.add(current);
                    current = next;
                }
            }
            merged.add(current);
            return merged;
        }

        public long length() {
            return Math.incrementExact(Math.subtractExact(end, start));
        }
    }
}
