package ua.kpi.telephone.app;

import java.util.Arrays;
import ua.kpi.telephone.model.Parameters;
import ua.kpi.telephone.model.Results;
import ua.kpi.telephone.model.TelephoneNetwork;

/** Експериментальна оцінка складності алгоритму: час виконання залежно від обсягу моделювання. */
public final class Complexity {

    private static final int REPEATS = 7;

    private Complexity() {
    }

    public static void main(String[] args) {
        System.out.printf("Java %s, %s %s, процесорів: %d%n", System.getProperty("java.version"),
                System.getProperty("os.name"), System.getProperty("os.arch"),
                Runtime.getRuntime().availableProcessors());
        // прогрів віртуальної машини, щоб компіляція під час виконання не спотворювала виміри
        for (int i = 0; i < 20; i++) {
            run(14, 50_000);
        }
        System.out.println("\n1. Залежність від тривалості моделювання (N1 = 14)");
        header();
        for (double time : new double[] {100_000, 200_000, 400_000, 800_000, 1_600_000}) {
            measure(14, time);
        }
        System.out.println("\n2. Залежність від навантаження мережі (T = 100 000 хв)");
        header();
        for (int lines : new int[] {30, 14, 12, 11, 10}) {
            measure(lines, 100_000);
        }
    }

    private static void header() {
        System.out.printf("%4s %12s %12s %14s %12s %14s%n", "N1", "T, хв", "подій", "середнє СМО3",
                "час, мс", "нс на подію");
    }

    private static void measure(int lines, double time) {
        double[] millis = new double[REPEATS];
        long events = 0;
        double waiting = 0;
        for (int i = 0; i < REPEATS; i++) {
            long start = System.nanoTime();
            Run run = run(lines, time);
            millis[i] = (System.nanoTime() - start) / 1e6;
            events = run.events();
            waiting = run.results().meanWaitingRetry();
        }
        Arrays.sort(millis);
        double median = millis[REPEATS / 2];
        System.out.printf("%4d %12.0f %12d %14.1f %12.1f %14.1f%n", lines, time, events, waiting, median,
                median * 1e6 / events);
    }

    private record Run(Results results, long events) {
    }

    private static Run run(int lines, double time) {
        Parameters parameters = new Parameters();
        parameters.voiceLines = lines;
        TelephoneNetwork network = new TelephoneNetwork(parameters, 1);
        Results results = network.simulate(0, time);
        return new Run(results, network.model().events());
    }
}
