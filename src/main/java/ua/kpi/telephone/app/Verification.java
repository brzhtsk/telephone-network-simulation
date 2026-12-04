package ua.kpi.telephone.app;

import java.util.SplittableRandom;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.ToDoubleFunction;
import ua.kpi.telephone.model.Parameters;
import ua.kpi.telephone.model.Results;
import ua.kpi.telephone.model.TelephoneNetwork;
import ua.kpi.telephone.random.Distribution;
import ua.kpi.telephone.random.Distributions;
import ua.kpi.telephone.stats.SampleStats;

/** Верифікація алгоритму імітації: порівняння з відомими аналітичними результатами. */
public final class Verification {

    private static final int RUNS = 10;
    private static final double WARM_UP = 5_000;
    private static final double OBSERVATION = 50_000;

    private Verification() {
    }

    public static void main(String[] args) {
        generators();
        erlang();
        singleServer();
        conservationLaws();
        invariants();
        inputVariation();
    }

    private static void generators() {
        title("1. Генератори випадкових величин (n = 1 000 000)");
        Parameters p = new Parameters();
        Parameters.Delays d = p.delays(11);
        generator("Інтервал викликів", d.interval(),
                Distributions.truncatedExponentialMean(p.intervalMean, p.intervalMin, p.intervalMax));
        generator("Інтервал повтору", d.retry(), p.retryMean);
        generator("Набір номера", d.dial(),
                Distributions.truncatedExponentialMean(p.dialMean, p.dialMin, p.dialMax));
        generator("Розмова", d.talk(),
                Distributions.truncatedExponentialMean(p.talkMean, p.talkMin, p.talkMax));
    }

    private static void generator(String name, Distribution distribution, double expected) {
        SampleStats stats = new SampleStats();
        for (int i = 0; i < 1_000_000; i++) {
            stats.add(distribution.sample());
        }
        compare(name + " (середнє)", expected, stats.mean());
        System.out.printf("%-44s мін. %.4f, макс. %.4f, відхилення %.4f%n", "", stats.min(), stats.max(),
                stats.deviation());
    }

    /** Без повторів і з нульовим набором мережа є системою з відмовами M/M/N/0. */
    private static void erlang() {
        title("2. Без повторних викликів і з нульовим набором: формула Ерланга B");
        int lines = 10;
        double load = 10.0;
        double blocking = 1.0;
        for (int n = 1; n <= lines; n++) {
            blocking = load * blocking / (n + load * blocking);
        }
        average(seed -> {
            SplittableRandom r = new SplittableRandom(seed);
            Parameters.Delays delays = new Parameters.Delays(Distributions.exponential(1.0, r.split()),
                    Distributions.constant(0), Distributions.constant(0),
                    Distributions.exponential(10.0, r.split()));
            return new TelephoneNetwork(lines, 1, delays, false).simulate(WARM_UP, OBSERVATION);
        }, Results::failedShare, Results::loadL1, blocking, load * (1 - blocking) / lines);
    }

    private static void average(LongFunction<Results> run,
                                  ToDoubleFunction<Results> first, ToDoubleFunction<Results> second,
                                  double expectedFirst, double expectedSecond) {
        double a = 0;
        double b = 0;
        for (int seed = 1; seed <= RUNS; seed++) {
            Results results = run.apply(seed);
            a += first.applyAsDouble(results) / RUNS;
            b += second.applyAsDouble(results) / RUNS;
        }
        compare("Частка відмов", expectedFirst, a);
        compare("Завантаження Л1", expectedSecond, b);
    }

    /** За необмеженої кількості ліній Л1 СМО1 є одноканальною системою M/G/1. */
    private static void singleServer() {
        title("3. Необмежена кількість Л1: СМО1 як M/G/1 (Поллачек - Хінчин)");
        Parameters p = new Parameters();
        double a = p.dialMin;
        double b = p.dialMax;
        // другий початковий момент тривалості набору, чисельне інтегрування
        int steps = 200_000;
        double h = (b - a) / steps;
        double norm = Math.exp(-a / p.dialMean) - Math.exp(-b / p.dialMean);
        double first = 0;
        double second = 0;
        for (int i = 0; i < steps; i++) {
            double x = a + (i + 0.5) * h;
            double density = Math.exp(-x / p.dialMean) / p.dialMean / norm;
            first += x * density * h;
            second += x * x * density * h;
        }
        double lambda = 1.0;
        double wait = lambda * second / (2 * (1 - lambda * first));
        double meanWait = 0;
        double load = 0;
        for (int seed = 1; seed <= RUNS; seed++) {
            Parameters.Delays base = p.delays(seed);
            Parameters.Delays delays = new Parameters.Delays(
                    Distributions.exponential(1.0, new SplittableRandom(1000 + seed)),
                    base.retry(), base.dial(), base.talk());
            Results r = new TelephoneNetwork(100_000, 1, delays, true).simulate(WARM_UP, OBSERVATION);
            meanWait += r.meanDialWait() / RUNS;
            load += r.loadL2() / RUNS;
        }
        compare("Середнє очікування лінії Л2, хв", wait, meanWait);
        compare("Завантаження Л2", lambda * first, load);
    }

    private static void conservationLaws() {
        title("4. Закон Літтла у сталому режимі (N1 = 16)");
        Parameters p = new Parameters();
        p.voiceLines = 16;
        double lambda = 1 / Distributions.truncatedExponentialMean(p.intervalMean, p.intervalMin, p.intervalMax);
        double dial = Distributions.truncatedExponentialMean(p.dialMean, p.dialMin, p.dialMax);
        double talk = Distributions.truncatedExponentialMean(p.talkMean, p.talkMin, p.talkMax);
        Results[] results = replicate(p, WARM_UP);
        double wait = mean(results, Results::meanDialWait);
        compare("Завантаження Л2 = λ·tн", lambda * dial, mean(results, Results::loadL2));
        compare("Завантаження Л1 = λ(w + tн + tр)/N1", lambda * (wait + dial + talk) / p.voiceLines,
                mean(results, Results::loadL1));
        compare("Викликів у СМО3 = ν·T", mean(results, Results::failedPerMinute) * p.retryMean,
                mean(results, Results::meanWaitingRetry));
    }

    private static void invariants() {
        title("5. Інваріанти після кожної події");
        for (int lines : new int[] {1, 10, 16}) {
            Parameters p = new Parameters();
            p.voiceLines = lines;
            TelephoneNetwork network = new TelephoneNetwork(p, 3);
            network.model().setListener((element, number) -> network.checkInvariants());
            network.simulate(0, 3_000);
            System.out.printf("N1 = %2d: перевірено %d подій, порушень немає%n", lines, network.model().events());
        }
    }

    private static void inputVariation() {
        title("6. Зміна вхідних змінних (середнє за " + RUNS + " прогонів по 50000 хв)");
        System.out.printf("%-30s %7s %7s %8s %9s %9s %9s%n", "Зміна", "U1", "U2", "P нв", "ν нв, 1/хв",
                "t з, хв", "СМО3");
        row("базові значення, N1 = 14", p -> { });
        row("N1 = 12", p -> p.voiceLines = 12);
        row("N1 = 16", p -> p.voiceLines = 16);
        row("N1 = 30", p -> p.voiceLines = 30);
        row("N2 = 2", p -> p.dialLines = 2);
        row("інтервал викликів 0,9", p -> p.intervalMean = 0.9);
        row("інтервал викликів 2", p -> p.intervalMean = 2);
        row("інтервал повтору 5", p -> p.retryMean = 5);
        row("інтервал повтору 25", p -> p.retryMean = 25);
        row("набір 0,1", p -> p.dialMean = 0.1);
        row("набір 0,3", p -> p.dialMean = 0.3);
        row("розмова 8", p -> p.talkMean = 8);
        row("розмова 11", p -> p.talkMean = 11);
    }

    private static void row(String name, Consumer<Parameters> change) {
        Parameters p = new Parameters();
        p.voiceLines = 14;
        change.accept(p);
        // від порожнього стану: тривалість прогону набагато більша за час виходу на сталий режим
        Results[] r = replicate(p, 0);
        System.out.printf("%-30s %7.4f %7.4f %8.4f %9.4f %9.3f %9.2f%n", name, mean(r, Results::loadL1),
                mean(r, Results::loadL2), mean(r, Results::failedShare), mean(r, Results::failedPerMinute),
                mean(r, x -> x.totalTime().mean()), mean(r, Results::meanWaitingRetry));
    }

    private static Results[] replicate(Parameters p, double warmUp) {
        Results[] results = new Results[RUNS];
        for (int i = 0; i < RUNS; i++) {
            results[i] = new TelephoneNetwork(p, i + 1).simulate(warmUp, OBSERVATION);
        }
        return results;
    }

    private static double mean(Results[] results, ToDoubleFunction<Results> value) {
        double sum = 0;
        for (Results r : results) {
            sum += value.applyAsDouble(r);
        }
        return sum / results.length;
    }

    private static void title(String text) {
        System.out.printf("%n== %s ==%n", text);
    }

    private static void compare(String name, double expected, double actual) {
        System.out.printf("%-44s теорія %9.5f  модель %9.5f  відхилення %6.2f %%%n", name, expected, actual,
                100 * Math.abs(actual - expected) / Math.abs(expected));
    }
}
