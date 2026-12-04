package ua.kpi.telephone.stats;

import java.util.Arrays;

/** Статистичні характеристики вибірки: формули 2.6, 2.7 (алгоритм Велфорда). */
public final class SampleStats {

    private long count;
    private double mean;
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
        double delta = x - mean;
        mean += delta / count;
        sumSquares += delta * (x - mean);
        min = Math.min(min, x);
        max = Math.max(max, x);
    }

    public void reset() {
        count = 0;
        mean = 0;
        sumSquares = 0;
        min = Double.POSITIVE_INFINITY;
        max = Double.NEGATIVE_INFINITY;
    }

    public long count() {
        return count;
    }

    public double mean() {
        return count == 0 ? Double.NaN : mean;
    }

    public double deviation() {
        return count < 2 ? Double.NaN : Math.sqrt(sumSquares / (count - 1));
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
