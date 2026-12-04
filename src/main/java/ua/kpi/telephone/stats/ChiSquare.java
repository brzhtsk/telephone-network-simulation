package ua.kpi.telephone.stats;

import java.util.function.DoubleUnaryOperator;

/** Перевірка гіпотези про закон розподілу за критерієм згоди хі-квадрат. */
public final class ChiSquare {

    /** Мінімальна очікувана кількість спостережень в інтервалі. */
    private static final double MIN_EXPECTED = 5;
    /** Квантиль стандартного нормального розподілу рівня 0,95. */
    private static final double Z_95 = 1.644854;

    /**
     * @param observed частоти за інтервалами гістограми
     * @param expected теоретичні частоти за тими ж інтервалами
     */
    public record Result(double statistic, int degrees, double critical,
                         double[] observed, double[] expected) {
        public boolean accepted() {
            return statistic < critical;
        }
    }

    private ChiSquare() {
    }

    /**
     * @param data      вибірка
     * @param low       ліва межа гістограми
     * @param high      права межа гістограми
     * @param bins      кількість інтервалів однакової ширини
     * @param cdf       функція розподілу, що перевіряється
     * @param estimated кількість параметрів, оцінених за вибіркою
     */
    public static Result test(double[] data, double low, double high, int bins,
                              DoubleUnaryOperator cdf, int estimated) {
        double width = (high - low) / bins;
        double[] observed = new double[bins];
        for (double x : data) {
            int i = (int) ((x - low) / width);
            observed[Math.max(0, Math.min(bins - 1, i))]++;
        }
        double[] expected = new double[bins];
        for (int i = 0; i < bins; i++) {
            // крайні інтервали охоплюють «хвости» розподілу
            double from = i == 0 ? 0 : cdf.applyAsDouble(low + i * width);
            double to = i == bins - 1 ? 1 : cdf.applyAsDouble(low + (i + 1) * width);
            expected[i] = data.length * (to - from);
        }
        // сусідні інтервали з малою очікуваною частотою об'єднуються
        double statistic = 0;
        int groups = 0;
        double o = 0;
        double e = 0;
        double rest = data.length;
        for (int i = 0; i < bins; i++) {
            o += observed[i];
            e += expected[i];
            rest -= expected[i];
            if ((e >= MIN_EXPECTED && rest >= MIN_EXPECTED) || i == bins - 1) {
                statistic += (o - e) * (o - e) / e;
                groups++;
                o = 0;
                e = 0;
            }
        }
        int degrees = groups - 1 - estimated;
        return new Result(statistic, degrees, critical(degrees), observed, expected);
    }

    /** Критичне значення рівня значущості 0,05 (наближення Вілсона - Гілферті). */
    public static double critical(int degrees) {
        double a = 2.0 / (9.0 * degrees);
        return degrees * Math.pow(1 - a + Z_95 * Math.sqrt(a), 3);
    }

    /** Функція нормального розподілу (апроксимація функції помилок, похибка до 1,5e-7). */
    public static double normalCdf(double x, double mean, double deviation) {
        double z = Math.abs(x - mean) / (deviation * Math.sqrt(2));
        double t = 1 / (1 + 0.3275911 * z);
        double erf = 1 - t * (0.254829592 + t * (-0.284496736 + t * (1.421413741
                + t * (-1.453152027 + t * 1.061405429)))) * Math.exp(-z * z);
        return x >= mean ? (1 + erf) / 2 : (1 - erf) / 2;
    }
}
