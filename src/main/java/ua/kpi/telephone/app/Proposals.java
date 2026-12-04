package ua.kpi.telephone.app;

import java.util.function.ToDoubleFunction;
import ua.kpi.telephone.model.Parameters;
import ua.kpi.telephone.model.Results;
import ua.kpi.telephone.model.TelephoneNetwork;
import ua.kpi.telephone.random.Distribution;

/** Пробні запуски пропозицій щодо поліпшення мережі (розділ 5). */
public final class Proposals {

    private static final int RUNS = 40;

    private Proposals() {
    }

    /**
     * @param lines     кількість ліній Л1
     * @param talkLimit тривалість, після якої розмова припиняється примусово, хв
     * @param fastDial  чи скорочено вдвічі тривалість набору номера
     * @param retryMean середній інтервал до повторного виклику, хв
     */
    private record Variant(String name, int lines, double talkLimit, boolean fastDial,
                           double retryMean) {
    }

    private static final double NO_LIMIT = Double.POSITIVE_INFINITY;

    private static final Variant[] VARIANTS = {
        new Variant("A: базовий, N1 = 10", 10, NO_LIMIT, false, 15),
        new Variant("B: набір номера вдвічі швидший", 10, NO_LIMIT, true, 15),
        new Variant("C: повтор у середньому через 5 хв", 10, NO_LIMIT, false, 5),
        new Variant("D: обмеження розмови 20 хв", 10, 20, false, 15),
        new Variant("E: N1 = 12", 12, NO_LIMIT, false, 15),
        new Variant("F: N1 = 14", 14, NO_LIMIT, false, 15),
        new Variant("G: N1 = 14 та обмеження 20 хв", 14, 20, false, 15),
        new Variant("H: N1 = 15 та обмеження 20 хв", 15, 20, false, 15),
        new Variant("I: N1 = 16", 16, NO_LIMIT, false, 15),
    };

    public static void main(String[] args) {
        System.out.println("Перші 480 хв від порожнього стану, 40 прогонів");
        table(0, 480);
        System.out.println();
        System.out.println("Сталий режим: перехідний період 5000 хв, спостереження 40000 хв");
        // варіанти з 10 лініями не мають сталого режиму і тут пропускаються
        table(5_000, 40_000);
    }

    private static void table(double warmUp, double observation) {
        System.out.printf("%-36s %6s %7s %7s %7s %7s %8s %7s %7s%n", "Варіант", "U1", "U2",
                "P", "ν", "tр", "tз", "СМО3", "обірв.");
        for (Variant v : VARIANTS) {
            if (warmUp > 0 && v.lines() == 10) {
                continue;
            }
            run(v, warmUp, observation);
        }
    }

    private static void run(Variant v, double warmUp, double observation) {
        Parameters p = new Parameters();
        p.retryMean = v.retryMean();
        if (v.fastDial()) {
            p.dialMean /= 2;
            p.dialMin /= 2;
            p.dialMax /= 2;
        }
        Results[] results = new Results[RUNS];
        long[] talks = new long[2];
        for (int i = 0; i < RUNS; i++) {
            Parameters.Delays d = p.delays(i + 1);
            Parameters.Delays delays = new Parameters.Delays(d.interval(), d.retry(), d.dial(),
                    limited(d.talk(), v.talkLimit(), talks));
            results[i] = new TelephoneNetwork(v.lines(), p.dialLines, delays, true).simulate(warmUp, observation);
        }
        System.out.printf("%-36s %6.3f %7.3f %7.3f %7.3f %7.2f %8.2f %7.1f %6.1f%%%n", v.name(),
                mean(results, Results::loadL1), mean(results, Results::loadL2),
                mean(results, Results::failedShare), mean(results, Results::failedPerMinute),
                mean(results, r -> r.talkTime().mean()), mean(results, r -> r.totalTime().mean()),
                mean(results, Results::meanWaitingRetry), 100.0 * talks[1] / talks[0]);
    }

    /** Примусове завершення розмови; talks[0] - усі розмови, talks[1] - перервані. */
    private static Distribution limited(Distribution talk, double limit, long[] talks) {
        return () -> {
            double duration = talk.sample();
            talks[0]++;
            if (duration > limit) {
                talks[1]++;
                return limit;
            }
            return duration;
        };
    }

    private static double mean(Results[] results, ToDoubleFunction<Results> value) {
        double sum = 0;
        for (Results r : results) {
            sum += value.applyAsDouble(r);
        }
        return sum / results.length;
    }
}
