package ua.kpi.telephone.stats;

/** Однофакторний дисперсійний аналіз. */
public final class Anova {

    /** Факторна та залишкова дисперсії і значення критерію Фішера. */
    public record Result(double factorVariance, double residualVariance, double fisher,
                         int factorDegrees, int residualDegrees) {
    }

    private Anova() {
    }

    /** @param y y[j][i] - i-й повторний замір відгуку для j-го значення фактора */
    public static Result oneFactor(double[][] y) {
        int levels = y.length;
        int runs = y[0].length;
        double[] means = new double[levels];
        double total = 0;
        for (int j = 0; j < levels; j++) {
            for (double value : y[j]) {
                means[j] += value / runs;
            }
            total += means[j] / levels;
        }
        double factor = 0;
        double residual = 0;
        for (int j = 0; j < levels; j++) {
            factor += runs * (means[j] - total) * (means[j] - total);
            for (double value : y[j]) {
                residual += (value - means[j]) * (value - means[j]);
            }
        }
        int factorDegrees = levels - 1;
        int residualDegrees = levels * (runs - 1);
        factor /= factorDegrees;
        residual /= residualDegrees;
        return new Result(factor, residual, factor / residual, factorDegrees, residualDegrees);
    }
}
