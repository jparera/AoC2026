import util.Lines;
import util.Numbers;
import util.Solver;
import util.Terminal;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Day07 {
    public static void main() throws IOException {
        var terminal = Terminal.get();
        var path = Path.of("input07.txt");
        var instructions = Instructions.from(path);
        var part1 = instructions.solve("SHOVEL").orElseThrow();
        terminal.printf("Part 1: %d,%d%n", part1.x(), part1.y());
        var part2 = instructions.solve("X");
        if (part2.isPresent()) {
            terminal.printf("Part 2: %d,%d%n", part2.get().x(), part2.get().y());
        } else {
            terminal.println("Part 2: unresolved (X is not uniquely derivable with current constraints)");
        }
    }

    static class Instructions {
        private final List<Instruction> instructions;

        private final Map<String, Point> facts = new HashMap<>();

        private Instructions(List<Instruction> instructions, Map<String, Point> facts) {
            this.instructions = new ArrayList<>(instructions);
            this.facts.putAll(facts);
        }

        private Optional<Point> solve(String id) {
            var remainingInstructions = new ArrayList<>(instructions);
            var knownFacts = deriveKnownFacts(remainingInstructions);
            if (knownFacts.containsKey(id)) {
                return Optional.of(knownFacts.get(id));
            }

            var instructionsPerVariable = groupInstructionsByVariable(remainingInstructions);
            var component = collectConnectedComponent(id, instructionsPerVariable);
            var system = buildSystem(id, component.variables(), component.instructions(), knownFacts);
            if (system == null) {
                return Optional.empty();
            }

            var pair = Solver.findUniqueIntegerValuePair(system.coefficients(), system.rhsX(), system.rhsY(), system.targetIndex());
            if (pair == null) {
                return Optional.empty();
            }

            var point = new Point(pair[0], pair[1]);
            return Optional.of(point);
        }

        private Map<String, Point> deriveKnownFacts(List<Instruction> remainingInstructions) {
            var knownFacts = new HashMap<>(facts);
            boolean learnedSomething = true;
            while (learnedSomething) {
                learnedSomething = false;
                for (var it = remainingInstructions.iterator(); it.hasNext(); ) {
                    var instruction = it.next();
                    if (knownFacts.containsKey(instruction.id())) {
                        continue;
                    }
                    if (knownFacts.keySet().containsAll(instruction.dependencies())) {
                        knownFacts.put(instruction.id(), instruction.solve(knownFacts));
                        it.remove();
                        learnedSomething = true;
                    }
                }
            }
            return knownFacts;
        }

        private Map<String, List<Instruction>> groupInstructionsByVariable(List<Instruction> instructions) {
            var instructionsPerVariable = new HashMap<String, List<Instruction>>();
            for (var instruction : instructions) {
                for (var variable : instruction.variables()) {
                    instructionsPerVariable.computeIfAbsent(variable, _ -> new ArrayList<>()).add(instruction);
                }
            }
            return instructionsPerVariable;
        }

        private Component collectConnectedComponent(String start, Map<String, List<Instruction>> instructionsPerVariable) {
            var seen = new LinkedHashSet<String>();
            var queue = new ArrayDeque<String>();
            var involved = new LinkedHashSet<Instruction>();
            seen.add(start);
            queue.offer(start);
            while (!queue.isEmpty()) {
                var current = queue.poll();
                var relatedInstructions = instructionsPerVariable.getOrDefault(current, List.of());
                involved.addAll(relatedInstructions);
                for (var instruction : relatedInstructions) {
                    for (var variable : instruction.variables()) {
                        if (seen.add(variable)) {
                            queue.offer(variable);
                        }
                    }
                }
            }
            return new Component(seen, involved);
        }

        private LinearSystem buildSystem(String targetId,
                                         LinkedHashSet<String> involvedVariables,
                                         LinkedHashSet<Instruction> involvedInstructions,
                                         Map<String, Point> knownFacts) {
            var variables = involvedVariables.reversed().toArray(String[]::new);
            var indexByVariable = new HashMap<String, Integer>();
            for (int i = 0; i < variables.length; i++) {
                indexByVariable.put(variables[i], i);
            }

            var knownVariables = involvedVariables.stream().filter(knownFacts::containsKey).toList();
            int rowCount = involvedInstructions.size() + knownVariables.size();
            var coefficients = new int[rowCount][variables.length];
            var rhsX = new int[rowCount];
            var rhsY = new int[rowCount];

            int row = 0;
            for (var instruction : involvedInstructions) {
                var idIndex = indexByVariable.get(instruction.id());
                var firstDependencyIndex = indexByVariable.get(instruction.dependencies().getFirst());
                var secondDependencyIndex = indexByVariable.get(instruction.dependencies().getLast());
                if (instruction instanceof From from) {
                    coefficients[row][idIndex] = 1;
                    coefficients[row][firstDependencyIndex] = -1;
                    rhsX[row] = from.offset().x();
                    rhsY[row] = from.offset().y();
                } else if (instruction instanceof Between ignored) {
                    coefficients[row][idIndex] = 2;
                    coefficients[row][firstDependencyIndex] = -1;
                    coefficients[row][secondDependencyIndex] = -1;
                }
                row++;
            }

            for (var variable : knownVariables) {
                var variableIndex = indexByVariable.get(variable);
                var fact = knownFacts.get(variable);
                coefficients[row][variableIndex] = 1;
                rhsX[row] = fact.x();
                rhsY[row] = fact.y();
                row++;
            }

            var targetIndex = indexByVariable.get(targetId);
            if (targetIndex == null) {
                return null;
            }
            return new LinearSystem(coefficients, rhsX, rhsY, targetIndex);
        }

        private record LinearSystem(int[][] coefficients, int[] rhsX, int[] rhsY, int targetIndex) {
        }

        private record Component(LinkedHashSet<String> variables, LinkedHashSet<Instruction> instructions) {
        }

        public static Instructions from(Path path) throws IOException {
            var instructions = Lines.asStrings(path)
                    .stream().flatMap(Instruction::from).toList();
            var facts = Lines.asStrings(path)
                    .stream().flatMap(Instruction::factsFrom)
                    .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            return new Instructions(instructions, facts);
        }
    }

    static abstract class Instruction {
        private final String id;

        private final SequencedSet<String> dependencies;

        private final SequencedSet<String> variables;

        private Instruction(String id, SequencedSet<String> dependencies) {
            this.id = id;
            this.dependencies = new LinkedHashSet<>(dependencies);
            this.variables = new LinkedHashSet<>(List.of(id));
            variables.addAll(dependencies);
        }

        public String id() {
            return id;
        }

        public SequencedSet<String> dependencies() {
            return dependencies;
        }

        public SequencedSet<String> variables() {
            return variables;
        }

        public static Stream<Map.Entry<String, Point>> factsFrom(String line) {
            var facts = new ArrayList<Map.Entry<String, Point>>();
            var ids = idsStream(line).toArray(String[]::new);
            if (line.contains("at")) {
                var coordinates = Numbers.asIntStream(line).toArray();
                var point = new Point(coordinates[0], coordinates[1]);
                facts.add(Map.entry(ids[0], point));
            }
            return facts.stream();
        }

        public static Stream<Instruction> from(String line) {
            var instructions = new ArrayList<Instruction>();
            var ids = idsStream(line).toArray(String[]::new);
            if (line.contains("from")) {
                var coordinates = Numbers.asIntStream(line).toArray();
                var offsetFrom = new Offset(coordinates[0], coordinates[1]);
                instructions.add(new From(ids[0], new LinkedHashSet<>(Set.of(ids[1])), offsetFrom));
            } else if (line.contains("between")) {
                instructions.add(new Between(ids[0], new LinkedHashSet<>(Set.of(ids[1], ids[2]))));
            }
            return instructions.stream();
        }

        private static final Pattern IDS_PATTERN = Pattern.compile("[A-Z]+");

        private static Stream<String> idsStream(String line) {
            return IDS_PATTERN.matcher(line).results().map(MatchResult::group);
        }

        public abstract Point solve(Map<String, Point> facts);
    }

    static class From extends Instruction {
        private final Offset offset;

        private From(String id, SequencedSet<String> dependencies, Offset offset) {
            super(id, dependencies);
            this.offset = offset;
        }

        public Offset offset() {
            return offset;
        }

        @Override
        public String toString() {
            return String.format("%s is %d,%d from %s", id(), offset.x(), offset.y(), dependencies().getFirst());
        }

        @Override
        public Point solve(Map<String, Point> facts) {
            return facts.get(dependencies().getFirst()).add(offset);
        }
    }

    static class Between extends Instruction {
        private Between(String id, SequencedSet<String> dependencies) {
            super(id, dependencies);
        }

        @Override
        public String toString() {
            return String.format("%s is between %s and %s", id(), dependencies().getFirst(), dependencies().getLast());
        }

        @Override
        public Point solve(Map<String, Point> facts) {
            var a = facts.get(dependencies().getFirst());
            var b = facts.get(dependencies().getLast());
            return a.between(b);
        }
    }

    record Offset(int x, int y) {
    }

    record Point(int x, int y) {
        public Point add(Offset offset) {
            return new Point(x + offset.x, y + offset.y);
        }

        public Point between(Point other) {
            return new Point((x + other.x) >>> 1, (y + other.y) >>> 1);
        }
    }
}
