package util;

import java.math.BigInteger;
import java.util.Arrays;

/**
 * Utility methods for solving integer linear systems represented as augmented matrices.
 *
 * <p>Matrix shape convention: {@code rows x (variables + 1)}, where the last column is the RHS.
 */
public class Solver {
    /**
     * Row-echelon analysis result used after elimination.
     *
     * @param pivotRowForCol for each variable column, stores the row containing its leading coefficient,
     *                       or -1 if the column is free
     * @param inconsistent true when a row became 0...0 | non-zero
     */
    private record RowEchelonInfo(int[] pivotRowForCol, boolean inconsistent) {
    }

    /**
     * Minimal rational helper to keep exact arithmetic while checking uniqueness of a single variable.
     */
    private record Rational(BigInteger num, BigInteger den) {
        private Rational {
            if (den.signum() == 0) {
                throw new ArithmeticException("Zero denominator");
            }
            if (den.signum() < 0) {
                num = num.negate();
                den = den.negate();
            }
            var gcd = num.gcd(den);
            num = num.divide(gcd);
            den = den.divide(gcd);
        }

        private static Rational of(BigInteger value) {
            return new Rational(value, BigInteger.ONE);
        }

        private Rational add(Rational other) {
            return new Rational(num.multiply(other.den).add(other.num.multiply(den)), den.multiply(other.den));
        }

        private Rational subtract(Rational other) {
            return add(new Rational(other.num.negate(), other.den));
        }

        private Rational multiply(Rational other) {
            return new Rational(num.multiply(other.num), den.multiply(other.den));
        }

        private Rational divide(Rational other) {
            return new Rational(num.multiply(other.den), den.multiply(other.num));
        }

        private boolean isInteger() {
            return den.equals(BigInteger.ONE);
        }

        private int toIntExact() {
            return num.intValueExact();
        }
    }

    private static RowEchelonInfo analyzeRowEchelon(BigInteger[][] A, int nVars) {
        return analyzeRowEchelon(A, nVars, nVars);
    }

    private static RowEchelonInfo analyzeRowEchelon(BigInteger[][] A, int nVars, int rhsColumn) {
        int[] pivotRowForCol = new int[nVars];
        Arrays.fill(pivotRowForCol, -1);
        for (int row = 0; row < A.length; row++) {
            int pivotCol = firstNonZeroColumn(A[row], nVars);
            if (pivotCol == -1) {
                if (!A[row][rhsColumn].equals(BigInteger.ZERO)) {
                    return new RowEchelonInfo(pivotRowForCol, true);
                }
                continue;
            }
            if (pivotRowForCol[pivotCol] == -1) {
                pivotRowForCol[pivotCol] = row;
            }
        }
        return new RowEchelonInfo(pivotRowForCol, false);
    }

    private static int firstNonZeroColumn(BigInteger[] row, int nVars) {
        for (int col = 0; col < nVars; col++) {
            if (!row[col].equals(BigInteger.ZERO)) {
                return col;
            }
        }
        return -1;
    }

    /**
     * Back-substitutes the row-echelon matrix assuming every free variable is fixed to zero.
     *
     * @return one value per variable column, or {@code null} if any pivot equation yields non-integer values
     */
    private static BigInteger[] backSubstituteWithZeroFreeVariables(BigInteger[][] A, int nVars, int[] pivotRowForCol) {
        return backSubstituteWithZeroFreeVariables(A, nVars, pivotRowForCol, nVars);
    }

    private static BigInteger[] backSubstituteWithZeroFreeVariables(BigInteger[][] A, int nVars, int[] pivotRowForCol, int rhsColumn) {
        BigInteger[] values = new BigInteger[nVars];
        Arrays.fill(values, BigInteger.ZERO);
        for (int col = nVars - 1; col >= 0; col--) {
            int row = pivotRowForCol[col];
            if (row == -1) {
                continue;
            }
            BigInteger rhs = A[row][rhsColumn];
            for (int j = col + 1; j < nVars; j++) {
                if (!A[row][j].equals(BigInteger.ZERO)) {
                    rhs = rhs.subtract(A[row][j].multiply(values[j]));
                }
            }
            BigInteger[] qr = rhs.divideAndRemainder(A[row][col]);
            if (!qr[1].equals(BigInteger.ZERO)) {
                return null;
            }
            values[col] = qr[0];
        }
        return values;
    }

    private static Integer findUniqueIntegerValueFromEchelon(BigInteger[][] A, int nVars, int[] pivotRowForCol, int targetColumn, int rhsColumn) {
        if (targetColumn < 0 || targetColumn >= nVars || pivotRowForCol[targetColumn] == -1) {
            return null;
        }

        boolean[] dependsOnFree = new boolean[nVars];
        Rational[] values = new Rational[nVars];
        for (int col = nVars - 1; col >= 0; col--) {
            int row = pivotRowForCol[col];
            if (row == -1) {
                dependsOnFree[col] = true;
                continue;
            }
            var rhs = Rational.of(A[row][rhsColumn]);
            boolean depends = false;
            for (int j = col + 1; j < nVars; j++) {
                if (A[row][j].equals(BigInteger.ZERO)) {
                    continue;
                }
                if (dependsOnFree[j]) {
                    depends = true;
                    break;
                }
                var term = Rational.of(A[row][j]).multiply(values[j]);
                rhs = rhs.subtract(term);
            }
            if (depends) {
                dependsOnFree[col] = true;
                continue;
            }
            values[col] = rhs.divide(Rational.of(A[row][col]));
            dependsOnFree[col] = false;
        }

        if (dependsOnFree[targetColumn] || values[targetColumn] == null || !values[targetColumn].isInteger()) {
            return null;
        }
        try {
            return values[targetColumn].toIntExact();
        } catch (ArithmeticException ex) {
            return null;
        }
    }

    public static Integer findUniqueIntegerValue(int[][] matrix, int targetColumn) {
        return findUniqueIntegerValue(extractCoefficients(matrix), extractRightHandSide(matrix), targetColumn);
    }

    /**
     * Solves A*x=b for one target variable, returning it only when that variable is uniquely derivable.
     */
    public static Integer findUniqueIntegerValue(int[][] coefficients, int[] rhs, int targetColumn) {
        var A = buildAugmentedMatrix(coefficients, rhs);
        if (A == null) {
            return null;
        }
        int nVars = coefficients[0].length;
        gaussAugmented(A, nVars);
        var echelon = analyzeRowEchelon(A, nVars);
        if (echelon.inconsistent()) {
            return null;
        }
        return findUniqueIntegerValueFromEchelon(A, nVars, echelon.pivotRowForCol(), targetColumn, nVars);
    }

    /**
     * Computes one concrete integer value for a target variable by assigning all free variables to zero.
     * Useful as a deterministic fallback when uniqueness is not required.
     */
    public static Integer findAnyIntegerValueWithFreeZeros(int[][] matrix, int targetColumn) {
        return findAnyIntegerValueWithFreeZeros(extractCoefficients(matrix), extractRightHandSide(matrix), targetColumn);
    }

    /**
     * Solves A*x=b and returns one deterministic integer value for the target variable by fixing free
     * variables to zero.
     */
    public static Integer findAnyIntegerValueWithFreeZeros(int[][] coefficients, int[] rhs, int targetColumn) {
        var A = buildAugmentedMatrix(coefficients, rhs);
        if (A == null) {
            return null;
        }
        int nVars = coefficients[0].length;
        gaussAugmented(A, nVars);
        var echelon = analyzeRowEchelon(A, nVars);
        if (echelon.inconsistent() || targetColumn < 0 || targetColumn >= nVars) {
            return null;
        }
        var values = backSubstituteWithZeroFreeVariables(A, nVars, echelon.pivotRowForCol());
        if (values == null) {
            return null;
        }
        try {
            return values[targetColumn].intValueExact();
        } catch (ArithmeticException ex) {
            return null;
        }
    }

    /**
     * Solves two systems that share the same coefficient matrix (for example X and Y coordinates)
     * in a single elimination pass, preserving exact BigInteger arithmetic.
     *
     * @return [valueFromFirstSystem, valueFromSecondSystem] or {@code null} if either is not uniquely derivable
     */
    public static int[] findUniqueIntegerValuePair(int[][] firstSystem, int[][] secondSystem, int targetColumn) {
        var coefficients = extractCoefficients(firstSystem);
        var rhsFirst = extractRightHandSide(firstSystem);
        var rhsSecond = extractRightHandSide(secondSystem);
        if (coefficients == null || rhsFirst == null || rhsSecond == null) {
            return null;
        }
        for (int row = 0; row < coefficients.length; row++) {
            if (firstSystem[row].length != secondSystem[row].length) {
                return null;
            }
            for (int col = 0; col < coefficients[row].length; col++) {
                if (firstSystem[row][col] != secondSystem[row][col]) {
                    return null;
                }
            }
        }
        return findUniqueIntegerValuePair(coefficients, rhsFirst, rhsSecond, targetColumn);
    }

    /**
     * Solves A*x=b1 and A*x=b2 in one elimination pass and returns the target variable from each solution.
     */
    public static int[] findUniqueIntegerValuePair(int[][] coefficients, int[] firstRhs, int[] secondRhs, int targetColumn) {
        if (coefficients == null || coefficients.length == 0 || firstRhs == null || secondRhs == null) {
            return null;
        }
        int rows = coefficients.length;
        if (firstRhs.length != rows || secondRhs.length != rows) {
            return null;
        }
        int nVars = coefficients[0].length;
        if (nVars == 0 || targetColumn < 0 || targetColumn >= nVars) {
            return null;
        }
        var merged = buildAugmentedMatrix(coefficients, firstRhs, secondRhs);
        if (merged == null) {
            return null;
        }

        gaussAugmented(merged, nVars, nVars + 1);
        var firstInfo = analyzeRowEchelon(merged, nVars, nVars);
        var secondInfo = analyzeRowEchelon(merged, nVars, nVars + 1);
        if (firstInfo.inconsistent() || secondInfo.inconsistent()) {
            return null;
        }

        var x = findUniqueIntegerValueFromEchelon(merged, nVars, firstInfo.pivotRowForCol(), targetColumn, nVars);
        var y = findUniqueIntegerValueFromEchelon(merged, nVars, secondInfo.pivotRowForCol(), targetColumn, nVars + 1);
        if (x == null || y == null) {
            return null;
        }
        return new int[]{x, y};
    }

    /**
     * Finds a non-negative integer solution with minimal sum of variables.
     * This is a bounded search over free variables plus exact back-substitution on pivot variables.
     */
    public static int[] findMinSumIntegerSolution(int[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        int nVars = cols - 1;

        // Derive implicit global upper bound from the original RHS magnitudes (keep finite search)
        int implicitMax = 1;
        for (int[] value : matrix) {
            int rhsAbs = Math.abs(value[nVars]);
            if (rhsAbs > implicitMax) implicitMax = rhsAbs;
        }

        // compute per-variable upper bounds from the original integer matrix (before elimination)
        int[] perVarMax = new int[nVars];
        Arrays.fill(perVarMax, implicitMax);
        for (int var = 0; var < nVars; var++) {
            // consider only free variables later; for now compute a safe bound for each var
            int best = implicitMax;
            boolean sawPositive = false;
            for (int[] ints : matrix) {
                int coeff = ints[var];
                if (coeff > 0) {
                    // only use this row to bound var if the row has no negative coefficients
                    boolean rowHasNegative = false;
                    for (int k = 0; k < nVars; k++) {
                        if (ints[k] < 0) {
                            rowHasNegative = true;
                            break;
                        }
                    }
                    if (rowHasNegative) {
                        // skip this row; negative coefficients could let var be larger
                        continue;
                    }
                    sawPositive = true;
                    int rhs = ints[nVars];
                    // if RHS negative while all coeffs non-negative, no non-negative solution exists
                    if (rhs < 0) {
                        return null;
                    }
                    int cand = rhs / coeff; // floor division (rhs and coeff are ints)
                    if (cand < best) best = cand;
                }
            }
            if (!sawPositive) {
                // no direct positive-only constraint found — keep global cap
                perVarMax[var] = implicitMax;
            } else {
                perVarMax[var] = Math.min(best, implicitMax);
            }
        }

        // Use BigInteger for exact arithmetic and perform Gaussian elimination
        var A = convertMatrixToBigInteger(matrix);
        gaussAugmented(A, nVars);

        // find pivot column for each row (first non-zero coefficient)
        int[] pivotCol = new int[rows];
        Arrays.fill(pivotCol, -1);
        int[] pivotRowForCol = new int[nVars];
        Arrays.fill(pivotRowForCol, -1);
        boolean[] isPivot = new boolean[nVars];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < nVars; j++) {
                if (!A[i][j].equals(BigInteger.ZERO)) {
                    pivotCol[i] = j;
                    isPivot[j] = true;
                    pivotRowForCol[j] = i;
                    break;
                }
            }
            // inconsistent row check: 0 ... 0 | rhs != 0
            if (pivotCol[i] == -1 && !A[i][nVars].equals(BigInteger.ZERO)) {
                return null;
            }
        }

        // collect free variable indices -> int[]
        int freeCount = 0;
        for (int j = 0; j < nVars; j++) {
            if (!isPivot[j]) freeCount++;
        }
        int[] freeVars = new int[freeCount];
        for (int j = 0, idx = 0; j < nVars; j++) {
            if (!isPivot[j]) freeVars[idx++] = j;
        }

        // collect pivot columns in descending order (higher index first) to back-substitute -> int[]
        int pivotCount = 0;
        for (int j = nVars - 1; j >= 0; j--) {
            if (pivotRowForCol[j] != -1) pivotCount++;
        }
        int[] pivotCols = new int[pivotCount];
        for (int j = nVars - 1, idx = 0; j >= 0; j--) {
            if (pivotRowForCol[j] != -1) pivotCols[idx++] = j;
        }

        int[] solution = new int[nVars];
        boolean[] assigned = new boolean[nVars];

        final int[] bestSolution = new int[nVars];
        final long[] bestSum = new long[]{Long.MAX_VALUE};
        final boolean[] found = new boolean[]{false};

        // Quick attempt: set all free variables to 0 and compute pivot variables by back-substitution
        boolean trivialOk = true;
        for (int col : pivotCols) {
            int row = pivotRowForCol[col];
            BigInteger rhs = A[row][nVars];
            BigInteger sum = BigInteger.ZERO;
            for (int j = col + 1; j < nVars; j++) {
                if (!A[row][j].equals(BigInteger.ZERO)) {
                    if (!assigned[j]) {
                        trivialOk = false;
                        break;
                    }
                    sum = sum.add(A[row][j].multiply(BigInteger.valueOf(solution[j])));
                }
            }
            if (!trivialOk) break;
            BigInteger lhs = rhs.subtract(sum);
            BigInteger pivotCoeff = A[row][col];
            BigInteger[] qr = lhs.divideAndRemainder(pivotCoeff);
            if (!qr[1].equals(BigInteger.ZERO)) {
                trivialOk = false;
                break;
            }
            BigInteger val = qr[0];
            if (val.compareTo(BigInteger.ZERO) < 0) {
                trivialOk = false;
                break;
            }
            try {
                int v = val.intValueExact();
                solution[col] = v;
                assigned[col] = true;
            } catch (ArithmeticException ex) {
                trivialOk = false;
                break;
            }
        }
        if (trivialOk) {
            if (validateSolution(A, solution, nVars)) {
                return Arrays.copyOf(solution, nVars);
            }
            // otherwise fallthrough to full search
            for (int col : pivotCols) {
                assigned[col] = false;
                solution[col] = 0;
            }
        }

        // start recursion with sumFree = 0; variables are required to be >= 0
        // pass perVarMax (computed from original matrix) into backtrack
        backtrack(A, nVars, pivotRowForCol, freeVars, freeCount, pivotCols, pivotCount, perVarMax, solution, assigned, 0, 0L, bestSolution, bestSum, found);

        if (!found[0]) {
            // Conservative bounds may have been too tight; relax to global implicit max and retry once
            int[] relaxed = new int[nVars];
            Arrays.fill(relaxed, implicitMax);
            backtrack(A, nVars, pivotRowForCol, freeVars, freeCount, pivotCols, pivotCount, relaxed, solution, assigned, 0, 0L, bestSolution, bestSum, found);
        }

        if (found[0]) {
            // final sanity check before returning
            if (validateSolution(A, bestSolution, nVars)) {
                return Arrays.copyOf(bestSolution, nVars);
            }
        }
        return null;
    }

    // recursive backtracking helper extracted from findMinSumIntegerSolution for clarity
    private static void backtrack(BigInteger[][] A,
                                  int nVars,
                                  int[] pivotRowForCol,
                                  int[] freeVars,
                                  int freeLen,
                                  int[] pivotCols,
                                  int pivotLen,
                                  int[] perVarMax,
                                  int[] solution,
                                  boolean[] assigned,
                                  int idx,
                                  long sumFree,
                                  int[] bestSolution,
                                  long[] bestSum,
                                  boolean[] found) {
        if (found[0] && sumFree >= bestSum[0]) return; // prune if already no better
        if (idx == freeLen) {
            // attempt to compute pivot variables by back-substitution
            boolean ok = true;
            // compute pivot variables into solution in the order of pivotCols (desc)
            for (int p = 0; p < pivotLen; p++) {
                int col = pivotCols[p];
                int row = pivotRowForCol[col];
                BigInteger rhs = A[row][nVars];
                BigInteger sum = BigInteger.ZERO;
                for (int j = col + 1; j < nVars; j++) {
                    if (!A[row][j].equals(BigInteger.ZERO)) {
                        if (!assigned[j]) {
                            ok = false;
                            break;
                        }
                        sum = sum.add(A[row][j].multiply(BigInteger.valueOf(solution[j])));
                    }
                }
                if (!ok) break;
                BigInteger lhs = rhs.subtract(sum);
                BigInteger pivotCoeff = A[row][col];
                BigInteger[] qr = lhs.divideAndRemainder(pivotCoeff);
                if (!qr[1].equals(BigInteger.ZERO)) {
                    ok = false;
                    break;
                } // non-integer
                BigInteger val = qr[0];
                if (val.compareTo(BigInteger.ZERO) < 0) {
                    ok = false;
                    break;
                }
                try {
                    int v = val.intValueExact();
                    solution[col] = v;
                    assigned[col] = true;
                } catch (ArithmeticException ex) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                // final verification by substituting into all rows
                if (validateSolution(A, solution, nVars)) {
                    long total = 0L;
                    for (int k = 0; k < nVars; k++) total += solution[k];
                    if (total < bestSum[0]) {
                        bestSum[0] = total;
                        System.arraycopy(solution, 0, bestSolution, 0, nVars);
                        found[0] = true;
                    }
                } // else reject candidate as invalid
            }
            // undo pivot assignments for next try
            for (int p = 0; p < pivotLen; p++) {
                int col = pivotCols[p];
                assigned[col] = false;
                solution[col] = 0;
            }
            return;
        }

        int var = freeVars[idx];
        int maxV = perVarMax[var];
        // iterate free variable values from 0 to per-variable max
        for (int v = 0; v <= maxV; v++) {
            if (found[0] && sumFree + v >= bestSum[0]) {
                break;
            }
            solution[var] = v;
            assigned[var] = true;
            backtrack(A, nVars, pivotRowForCol, freeVars, freeLen, pivotCols, pivotLen, perVarMax, solution, assigned, idx + 1, sumFree + v, bestSolution, bestSum, found);
            assigned[var] = false;
            solution[var] = 0;
        }
    }

    // helper: verify solution satisfies A * sol == rhs for every row and non-negativity
    private static boolean validateSolution(BigInteger[][] A, int[] sol, int nVars) {
        for (int k : sol) {
            if (k < 0) return false;
        }
        for (BigInteger[] bigIntegers : A) {
            BigInteger sum = BigInteger.ZERO;
            for (int j = 0; j < nVars; j++) {
                if (!bigIntegers[j].equals(BigInteger.ZERO)) {
                    sum = sum.add(bigIntegers[j].multiply(BigInteger.valueOf(sol[j])));
                }
            }
            if (!sum.equals(bigIntegers[nVars])) return false;
        }
        return true;
    }

    /**
     * Fraction-free elimination for augmented systems [A|b], where only variable columns are pivot candidates.
     */
    private static int gaussAugmented(BigInteger[][] A, int nVars) {
        return gaussAugmented(A, nVars, nVars);
    }

    private static int gaussAugmented(BigInteger[][] A, int nVars, int lastAugmentedColumn) {
        int rows = A.length;
        var prevPivot = BigInteger.ONE;
        int rank = 0;
        int pivotRowIndex = 0;
        for (int col = 0; col < nVars && pivotRowIndex < rows; col++) {
            int pivotRow = pivotRowIndex;
            while (pivotRow < rows && BigInteger.ZERO.equals(A[pivotRow][col])) {
                pivotRow++;
            }
            if (pivotRow == rows) {
                continue;
            }
            if (pivotRow != pivotRowIndex) {
                var tmp = A[pivotRowIndex];
                A[pivotRowIndex] = A[pivotRow];
                A[pivotRow] = tmp;
            }
            rank++;
            var pivot = A[pivotRowIndex][col];
            for (int i = pivotRowIndex + 1; i < rows; i++) {
                for (int j = col + 1; j <= lastAugmentedColumn; j++) {
                    var num = A[i][j].multiply(pivot).subtract(A[i][col].multiply(A[pivotRowIndex][j]));
                    if (!BigInteger.ONE.equals(prevPivot)) {
                        num = num.divide(prevPivot);
                    }
                    A[i][j] = num;
                }
                A[i][col] = BigInteger.ZERO;
            }
            prevPivot = pivot;
            pivotRowIndex++;
        }
        return rank;
    }

    private static BigInteger[][] buildAugmentedMatrix(int[][] coefficients, int[]... rhsColumns) {
        if (coefficients == null || coefficients.length == 0) {
            return null;
        }
        int rows = coefficients.length;
        int nVars = coefficients[0].length;
        if (nVars == 0) {
            return null;
        }
        for (int[] row : coefficients) {
            if (row == null || row.length != nVars) {
                return null;
            }
        }
        for (int[] rhs : rhsColumns) {
            if (rhs == null || rhs.length != rows) {
                return null;
            }
        }

        var merged = new BigInteger[rows][nVars + rhsColumns.length];
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < nVars; col++) {
                merged[row][col] = BigInteger.valueOf(coefficients[row][col]);
            }
            for (int rhsIndex = 0; rhsIndex < rhsColumns.length; rhsIndex++) {
                merged[row][nVars + rhsIndex] = BigInteger.valueOf(rhsColumns[rhsIndex][row]);
            }
        }
        return merged;
    }

    private static int[][] extractCoefficients(int[][] matrix) {
        if (matrix == null || matrix.length == 0) {
            return null;
        }
        int cols = matrix[0].length;
        if (cols < 2) {
            return null;
        }
        int nVars = cols - 1;
        var coefficients = new int[matrix.length][nVars];
        for (int row = 0; row < matrix.length; row++) {
            if (matrix[row] == null || matrix[row].length != cols) {
                return null;
            }
            System.arraycopy(matrix[row], 0, coefficients[row], 0, nVars);
        }
        return coefficients;
    }

    private static int[] extractRightHandSide(int[][] matrix) {
        if (matrix == null || matrix.length == 0) {
            return null;
        }
        int cols = matrix[0].length;
        if (cols < 2) {
            return null;
        }
        var rhs = new int[matrix.length];
        for (int row = 0; row < matrix.length; row++) {
            if (matrix[row] == null || matrix[row].length != cols) {
                return null;
            }
            rhs[row] = matrix[row][cols - 1];
        }
        return rhs;
    }

    private static BigInteger[][] convertMatrixToBigInteger(int[][] matrix) {
        int rows = matrix.length;
        int cols = matrix[0].length;
        var A = new BigInteger[rows][cols];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                A[i][j] = BigInteger.valueOf(matrix[i][j]);
            }
        }
        return A;
    }
}
