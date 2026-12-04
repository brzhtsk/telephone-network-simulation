package ua.kpi.telephone.random;

import java.util.random.RandomGenerator;

/** Генератори випадкових величин, потрібних моделі (формули 2.3 та 2.5). */
public final class Distributions {

    private Distributions() {
    }

    /** Стала затримка (використовується під час верифікації). */
    public static Distribution constant(double value) {
        return () -> value;
    }

    /** Експоненціальний розподіл, метод оберненої функції. */
    public static Distribution exponential(double mean, RandomGenerator random) {
        // nextDouble() повертає [0; 1), тому 1 - nextDouble() належить (0; 1]
        return () -> -mean * Math.log(1.0 - random.nextDouble());
    }

    /** Експоненціальний розподіл, усічений на [min; max], метод оберненої функції. */
    public static Distribution truncatedExponential(double mean, double min, double max,
                                                    RandomGenerator random) {
        double upper = Math.exp(-min / mean);
        double lower = Math.exp(-max / mean);
        return () -> -mean * Math.log(upper - random.nextDouble() * (upper - lower));
    }

    /** Нормальний розподіл (Бокс - Мюллер); значення поза [min; max] генеруються повторно. */
    public static Distribution truncatedNormal(double mean, double deviation, double min, double max,
                                               RandomGenerator random) {
        return () -> {
            while (true) {
                double z1 = 1.0 - random.nextDouble();
                double z2 = random.nextDouble();
                double x = mean + deviation * Math.sqrt(-2.0 * Math.log(z1)) * Math.cos(2.0 * Math.PI * z2);
                if (x >= min && x <= max) {
                    return x;
                }
            }
        };
    }

    /** Математичне сподівання усіченої експоненціальної величини (формула 2.4). */
    public static double truncatedExponentialMean(double mean, double min, double max) {
        double tail = Math.exp(-(max - min) / mean);
        return mean + min - (max - min) * tail / (1.0 - tail);
    }
}
