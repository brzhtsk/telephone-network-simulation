package ua.kpi.telephone.model;

import java.util.SplittableRandom;
import ua.kpi.telephone.random.Distribution;
import ua.kpi.telephone.random.Distributions;

/** Вхідні змінні та параметри моделі (таблиці 1.1 та 1.2). Час у хвилинах. */
public final class Parameters {

    public int voiceLines = 10;
    public int dialLines = 1;

    public double intervalMean = 1.0;
    public double intervalMin = 0.0;
    public double intervalMax = 60.0;

    public double retryMean = 15.0;
    public double retryDeviation = 2.0;
    public double retryMin = 0.0;
    public double retryMax = 60.0;

    public double dialMean = 0.2;
    public double dialMin = 0.1;
    public double dialMax = 0.5;

    public double talkMean = 10.0;
    public double talkMin = 3.0;
    public double talkMax = 30.0;

    /** Часові затримки елементів мережі. */
    public record Delays(Distribution interval, Distribution retry, Distribution dial, Distribution talk) {
    }

    /** Кожна величина має власний потік випадкових чисел, відтворюваний за seed. */
    public Delays delays(long seed) {
        SplittableRandom master = new SplittableRandom(seed);
        return new Delays(
                Distributions.truncatedExponential(intervalMean, intervalMin, intervalMax, master.split()),
                Distributions.truncatedNormal(retryMean, retryDeviation, retryMin, retryMax, master.split()),
                Distributions.truncatedExponential(dialMean, dialMin, dialMax, master.split()),
                Distributions.truncatedExponential(talkMean, talkMin, talkMax, master.split()));
    }
}
