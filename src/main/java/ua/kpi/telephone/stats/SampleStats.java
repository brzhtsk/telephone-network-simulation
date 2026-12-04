package ua.kpi.telephone.stats;

import java.util.Arrays;

/** Статистичні характеристики вибірки: формули 2.6, 2.7. */
public final class SampleStats {

    private long count;
    /** Сума спостережень та сума їх квадратів. */
    private double sum;
    private double sumSquares;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;
    /** Спостереження зберігаються для гістограм та ідентифікації законів розподілу. */
    private double[] values = new double[64];

    public void add(double x) {
        if (count == values.length) {
            values = Arrays.copyOf(values, values.length * 2);
        }
        values[(int) count] = x;
        count++;
        sum += x;
        sumSquares += x * x;
        min = Math.min(min, x);
        max = Math.max(max, x);
    }

    public void reset() {
        count = 0;
        sum = 0;
        sumSquares = 0;
        min = Double.POSITIVE_INFINITY;
        max = Double.NEGATIVE_INFINITY;
    }

    public long count() {
        return count;
    }

    public double sum() {
        return sum;
    }

    /** Формула 2.6. */
    public double mean() {
        return count == 0 ? Double.NaN : sum / count;
    }

    /** Формула 2.7; від'ємний нуль через округлення замінюється нулем. */
    public double deviation() {
        if (count < 2) {
            return Double.NaN;
        }
        return Math.sqrt(Math.max(0, sumSquares - sum * sum / count) / (count - 1));
    }

    public double min() {
        return count == 0 ? Double.NaN : min;
    }

    public double max() {
        return count == 0 ? Double.NaN : max;
    }

    public double[] values() {
        return Arrays.copyOf(values, (int) count);
    }
}
