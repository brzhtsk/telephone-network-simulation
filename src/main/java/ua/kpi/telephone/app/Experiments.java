package ua.kpi.telephone.app;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.function.DoubleUnaryOperator;
import java.util.function.ToDoubleFunction;
import ua.kpi.telephone.model.Parameters;
import ua.kpi.telephone.model.Results;
import ua.kpi.telephone.model.TelephoneNetwork;
import ua.kpi.telephone.random.Distribution;
import ua.kpi.telephone.random.Distributions;
import ua.kpi.telephone.stats.Anova;
import ua.kpi.telephone.stats.ChiSquare;
import ua.kpi.telephone.stats.Regression;
import ua.kpi.telephone.stats.SampleStats;

/** Експериментальне дослідження моделі (розділ 4). Дані для графіків пишуться в results/. */
public final class Experiments {

    /** Перехідний період, хв. */
    private static final double WARM_UP = 5_000;
    /** Тривалість спостереження у сталому режимі, хв. */
    private static final double OBSERVATION = 40_000;
    /** Кількість повторних прогонів. */
    private static final int RUNS = 40;
    /** Горизонт дослідження базового варіанта (8 годин), хв. */
    private static final double SHIFT = 480;
    private static final Path OUTPUT = Path.of("results");

    private Experiments() {
    }

    public static void main(String[] args) throws IOException {
        Files.createDirectories(OUTPUT);
        stability();
        warmUp();
        observationLength();
        replications();
        characteristics();
        identification();
        voiceLinesAnova();
        regression();
        search();
        truncation();
    }

    private static Parameters lines(int voiceLines) {
        Parameters p = new Parameters();
        p.voiceLines = voiceLines;
        return p;
    }

    private static Results[] replicate(Parameters p, double warmUp, double observation,
                                       long firstSeed, int runs) {
        Results[] results = new Results[runs];
        for (int i = 0; i < runs; i++) {
            results[i] = new TelephoneNetwork(p, firstSeed + i).simulate(warmUp, observation);
        }
        return results;
    }

    private static Results[] steady(Parameters p, long firstSeed) {
        return replicate(p, WARM_UP, OBSERVATION, firstSeed, RUNS);
    }

    private static SampleStats collect(Results[] results, ToDoubleFunction<Results> value) {
        SampleStats stats = new SampleStats();
        for (Results r : results) {
            stats.add(value.applyAsDouble(r));
        }
        return stats;
    }

    private static double mean(Results[] results, ToDoubleFunction<Results> value) {
        return collect(results, value).mean();
    }

    private static PrintWriter csv(String name, String header) throws IOException {
        PrintWriter out = new PrintWriter(Files.newBufferedWriter(OUTPUT.resolve(name),
                StandardCharsets.UTF_8));
        out.println(header);
        return out;
    }

    private static void title(String text) {
        System.out.printf("%n== %s ==%n", text);
    }

    /** Середня кількість викликів у СМО3 на послідовних відрізках часу. */
    private static void stability() throws IOException {
        title("1. Динаміка СМО3: середнє за 40 прогонів на відрізках по 250 хв");
        int[] variants = {10, 11, 12, 14};
        double window = 250;
        int windows = 20;
        double[][] orbit = new double[variants.length][windows];
        for (int v = 0; v < variants.length; v++) {
            for (int run = 1; run <= RUNS; run++) {
                TelephoneNetwork network = new TelephoneNetwork(lines(variants[v]), run);
                for (int w = 0; w < windows; w++) {
                    orbit[v][w] += network.simulate(0, window).meanWaitingRetry() / RUNS;
                }
            }
        }
        try (PrintWriter out = csv("stability.csv", "t,n10,n11,n12,n14")) {
            System.out.println("   t, хв   N1=10   N1=11   N1=12   N1=14");
            for (int w = 0; w < windows; w++) {
                double t = (w + 1) * window;
                System.out.printf("%8.0f %7.1f %7.1f %7.1f %7.1f%n", t, orbit[0][w], orbit[1][w],
                        orbit[2][w], orbit[3][w]);
                out.printf(Locale.ROOT, "%.0f,%.2f,%.2f,%.2f,%.2f%n", t, orbit[0][w], orbit[1][w],
                        orbit[2][w], orbit[3][w]);
            }
        }
    }

    /** Частка відмов на відрізках від порожнього стану: коли зникає вплив початку. */
    private static void warmUp() {
        title("2. Перехідний період: частка відмов на відрізках по 1000 хв (40 прогонів)");
        for (int voiceLines : new int[] {12, 14}) {
            double[] share = new double[10];
            for (int run = 1; run <= RUNS; run++) {
                TelephoneNetwork network = new TelephoneNetwork(lines(voiceLines), run);
                for (int w = 0; w < share.length; w++) {
                    share[w] += network.simulate(0, 1000).failedShare() / RUNS;
                }
            }
            System.out.print("N1 = " + voiceLines + ":");
            for (double value : share) {
                System.out.printf(" %.3f", value);
            }
            System.out.println();
        }
    }

    /** Умова |y_i(T) - y_j(T)| < ε для накопичених середніх п'яти прогонів. */
    private static void observationLength() throws IOException {
        title("3. Тривалість спостереження: накопичена частка відмов, N1 = 14");
        int runs = 5;
        double window = 500;
        int windows = 120;
        double[][] share = new double[runs][windows];
        double[][] load = new double[runs][windows];
        for (int run = 0; run < runs; run++) {
            TelephoneNetwork network = new TelephoneNetwork(lines(14), run + 1);
            network.simulate(0, WARM_UP);
            long attempts = 0;
            long failed = 0;
            double area = 0;
            for (int w = 0; w < windows; w++) {
                Results r = network.simulate(0, window);
                attempts += r.attempts();
                failed += r.failedAttempts();
                area += r.loadL1() * window;
                share[run][w] = (double) failed / attempts;
                load[run][w] = area / ((w + 1) * window);
            }
        }
        try (PrintWriter out = csv("cumulative.csv", "t,r1,r2,r3,r4,r5")) {
            for (int w = 0; w < windows; w++) {
                out.printf(Locale.ROOT, "%.0f", (w + 1) * window);
                for (int run = 0; run < runs; run++) {
                    out.printf(Locale.ROOT, ",%.5f", share[run][w]);
                }
                out.println();
            }
        }
        System.out.println("   T, хв  прогін1 прогін2 прогін3 прогін4 прогін5  розмах P  розмах U1");
        for (int w : new int[] {1, 3, 9, 19, 39, 59, 79, 99, 119}) {
            System.out.printf("%8.0f", (w + 1) * window);
            for (int run = 0; run < runs; run++) {
                System.out.printf(" %7.4f", share[run][w]);
            }
            System.out.printf("  %8.4f  %9.4f%n", range(share, w), range(load, w));
        }
    }

    private static double range(double[][] values, int column) {
        SampleStats stats = new SampleStats();
        for (double[] row : values) {
            stats.add(row[column]);
        }
        return stats.max() - stats.min();
    }

    /** Кількість прогонів за нерівністю Чебишева: p = σ² / (ε² (1 - β)). */
    private static void replications() {
        title("4. Кількість прогонів (пробна серія з 20 прогонів, N1 = 14, β = 0,95)");
        Results[] pilot = replicate(lines(14), WARM_UP, OBSERVATION, 500, 20);
        required("Частка відмов", collect(pilot, Results::failedShare), 0.01);
        required("Частота відмов, 1/хв", collect(pilot, Results::failedPerMinute), 0.02);
        required("Завантаження Л1", collect(pilot, Results::loadL1), 0.01);
        required("Завантаження Л2", collect(pilot, Results::loadL2), 0.005);
        required("Загальний час зв'язку, хв", collect(pilot, r -> r.totalTime().mean()), 0.5);
    }

    private static void required(String name, SampleStats stats, double epsilon) {
        double sigma = stats.deviation();
        double runs = sigma * sigma / (epsilon * epsilon * 0.05);
        System.out.printf("%-28s σ = %.5f  ε = %.3f  p = %.1f%n", name, sigma, epsilon, runs);
    }

    /** Статистичні характеристики, визначені завданням. */
    private static void characteristics() {
        title("5. Характеристики: N1 = 10 за 480 хв та N1 = 14 у сталому режимі");
        print("N1 = 10, перші 480 хв від порожнього стану",
                replicate(lines(10), 0, SHIFT, 1, RUNS));
        print("N1 = 14, сталий режим", steady(lines(14), 1));
    }

    private static void print(String name, Results[] results) {
        System.out.println(name);
        times("тривалість набору, хв", results, 0);
        times("тривалість розмови, хв", results, 1);
        times("загальний час зв'язку, хв", results, 2);
        perRun("завантаження Л1", results, Results::loadL1);
        perRun("завантаження Л2", results, Results::loadL2);
        perRun("частота відмов, 1/хв", results, Results::failedPerMinute);
        perRun("частка відмов", results, Results::failedShare);
        perRun("очікування лінії Л2, хв", results, Results::meanDialWait);
        perRun("спроб на виклик", results, Results::meanAttemptsPerCall);
        perRun("викликів у СМО3", results, Results::meanWaitingRetry);
    }

    /** Характеристики за всіма спостереженнями всіх прогонів. */
    private static void times(String name, Results[] results, int kind) {
        SampleStats all = new SampleStats();
        for (Results r : results) {
            SampleStats run = kind == 0 ? r.dialTime() : kind == 1 ? r.talkTime() : r.totalTime();
            for (double value : run.values()) {
                all.add(value);
            }
        }
        System.out.printf("  %-28s середнє %8.4f  σ %8.4f  мін %7.3f  макс %8.3f  n %d%n", name,
                all.mean(), all.deviation(), all.min(), all.max(), all.count());
    }

    /** Характеристики, що дають одне значення на прогін. */
    private static void perRun(String name, Results[] results, ToDoubleFunction<Results> value) {
        SampleStats s = collect(results, value);
        System.out.printf("  %-28s середнє %8.4f  σ %8.4f  мін %7.3f  макс %8.3f  ε %.4f%n", name,
                s.mean(), s.deviation(), s.min(), s.max(), s.deviation() * Math.sqrt(20.0 / RUNS));
    }

    private static void identification() throws IOException {
        title("6. Ідентифікація законів розподілу (N1 = 14, критерій хі-квадрат, 0,05)");
        Parameters p = lines(14);
        TelephoneNetwork network = new TelephoneNetwork(p, 1);
        Results run = network.simulate(WARM_UP, OBSERVATION);

        exponentialLaw("dial", "Тривалість набору", run.dialTime(), p.dialMin, p.dialMax);
        exponentialLaw("talk", "Тривалість розмови", run.talkTime(), p.talkMin, p.talkMax);

        // загальний час: кожне 20-те спостереження, щоб послабити залежність сусідніх
        double[] total = thin(run.totalTime().values(), 20);
        SampleStats t = of(total);
        double shift = t.min();
        report("total", "Загальний час: зсунутий експоненціальний", total.length,
                String.format("зсув %.3f, середнє %.3f, σ %.3f", shift, t.mean(), t.deviation()),
                ChiSquare.test(total, shift, 90, 40,
                        x -> 1 - Math.exp(-Math.max(0, x - shift) / (t.mean() - shift)), 2),
                shift, 90);

        // кількість спроб дзвінка на виклик: геометричний закон
        double[] attempts = thin(network.attemptsPerCall().values(), 20);
        double success = 1 / of(attempts).mean();
        report("attempts", "Спроби на виклик: геометричний", attempts.length,
                String.format("p = %.4f", success),
                ChiSquare.test(attempts, 0.5, 12.5, 12,
                        x -> 1 - Math.pow(1 - success, Math.floor(x)), 1),
                0.5, 12.5);

        // характеристики «одне значення на прогін»: нормальний закон
        Results[] many = replicate(p, WARM_UP, OBSERVATION, 2000, 200);
        normalLaw("loadL1", "Завантаження Л1", collect(many, Results::loadL1));
        normalLaw("loadL2", "Завантаження Л2", collect(many, Results::loadL2));
        normalLaw("failed", "Частота відмов", collect(many, Results::failedPerMinute));
        normalLaw("logfailed", "Логарифм частоти відмов",
                collect(many, r -> Math.log(r.failedPerMinute())));
    }

    private static double[] thin(double[] values, int step) {
        double[] result = new double[values.length / step];
        for (int i = 0; i < result.length; i++) {
            result[i] = values[i * step];
        }
        return result;
    }

    private static SampleStats of(double[] values) {
        SampleStats stats = new SampleStats();
        for (double value : values) {
            stats.add(value);
        }
        return stats;
    }

    /** Усічений експоненціальний закон; параметр оцінюється методом моментів. */
    private static void exponentialLaw(String file, String name, SampleStats stats,
                                       double min, double max) throws IOException {
        double low = 1e-3;
        double high = 1e3;
        for (int i = 0; i < 100; i++) {
            double middle = (low + high) / 2;
            if (Distributions.truncatedExponentialMean(middle, min, max) < stats.mean()) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double theta = low;
        double norm = 1 - Math.exp(-(max - min) / theta);
        DoubleUnaryOperator cdf = x -> (1 - Math.exp(-(Math.min(Math.max(x, min), max) - min)
                / theta)) / norm;
        report(file, name + ": усічений експоненціальний", (int) stats.count(),
                String.format("середнє %.4f, σ %.4f, параметр %.4f", stats.mean(),
                        stats.deviation(), theta),
                ChiSquare.test(stats.values(), min, max, 20, cdf, 1), min, max);
    }

    private static void normalLaw(String file, String name, SampleStats s) throws IOException {
        double low = s.min();
        double high = s.max();
        report(file, name + ": нормальний", (int) s.count(),
                String.format("середнє %.4f, σ %.4f", s.mean(), s.deviation()),
                ChiSquare.test(s.values(), low, high, 12,
                        x -> ChiSquare.normalCdf(x, s.mean(), s.deviation()), 2),
                low, high);
    }

    private static void report(String file, String name, int n, String parameters,
                               ChiSquare.Result r, double low, double high) throws IOException {
        System.out.printf("%-46s n = %5d; %s%n", name, n, parameters);
        System.out.printf("%-46s χ² = %.2f, ν = %d, критичне %.2f - %s%n", "", r.statistic(),
                r.degrees(), r.critical(), r.accepted() ? "не відхиляється" : "відхиляється");
        try (PrintWriter out = csv("histogram-" + file + ".csv", "from,to,observed,expected")) {
            double width = (high - low) / r.observed().length;
            for (int i = 0; i < r.observed().length; i++) {
                out.printf(Locale.ROOT, "%.6f,%.6f,%.0f,%.3f%n", low + i * width,
                        low + (i + 1) * width, r.observed()[i], r.expected()[i]);
            }
        }
    }

    private static void voiceLinesAnova() {
        title("7. Дисперсійний аналіз: вплив N1 на частку відмов");
        int[] levels = {12, 13, 14, 15, 16};
        double[][] share = new double[levels.length][RUNS];
        for (int j = 0; j < levels.length; j++) {
            Results[] results = steady(lines(levels[j]), 3000 + 100 * j);
            for (int i = 0; i < RUNS; i++) {
                share[j][i] = results[i].failedShare();
            }
            SampleStats s = of(share[j]);
            System.out.printf("N1 = %d: середнє %.4f, σ %.4f%n", levels[j], s.mean(), s.deviation());
        }
        Anova.Result a = Anova.oneFactor(share);
        System.out.printf("Dф = %.5f, Dз = %.6f, F = %.1f, ступені свободи %d і %d%n",
                a.factorVariance(), a.residualVariance(), a.fisher(), a.factorDegrees(),
                a.residualDegrees());
    }

    /** Повний факторний експеримент 3x3x3 та лінійна регресія в нормованих факторах. */
    private static void regression() {
        title("8. Регресійний аналіз: N1, середній інтервал викликів, параметр розмови");
        double[] n1 = {14, 15, 16};
        double[] interval = {1.0, 1.1, 1.2};
        double[] talk = {9.0, 9.5, 10.0};
        double[][] x = new double[27][];
        double[] load = new double[27];
        double[] share = new double[27];
        double[] logShare = new double[27];
        int k = 0;
        System.out.println("  N1  інтервал  розмова      U1   P відмов");
        for (int a = 0; a < 3; a++) {
            for (int b = 0; b < 3; b++) {
                for (int c = 0; c < 3; c++) {
                    Parameters p = lines((int) n1[a]);
                    p.intervalMean = interval[b];
                    p.talkMean = talk[c];
                    Results[] r = steady(p, 5000 + 100 * k);
                    x[k] = new double[] {1, a - 1, b - 1, c - 1};
                    load[k] = mean(r, Results::loadL1);
                    share[k] = mean(r, Results::failedShare);
                    logShare[k] = Math.log(share[k]);
                    System.out.printf("%4.0f %9.2f %8.2f %7.4f %9.4f%n", n1[a], interval[b],
                            talk[c], load[k], share[k]);
                    k++;
                }
            }
        }
        Regression.Result u = Regression.fit(x, load);
        Regression.Result s = Regression.fit(x, share);
        Regression.Result l = Regression.fit(x, logShare);
        equation("U1", u);
        equation("P", s);
        equation("ln P", l);

        // контрольна точка, яка не використовувалась для побудови рівнянь
        Parameters p = lines(15);
        p.intervalMean = 1.05;
        p.talkMean = 9.75;
        Results[] r = steady(p, 9000);
        double[] point = {1, 0, -0.5, 0.5};
        System.out.printf("Контрольна точка (15; 1,05; 9,75): U1 модель %.4f, регресія %.4f%n",
                mean(r, Results::loadL1), u.predict(point));
        System.out.printf("P: модель %.4f, лінійна регресія %.4f, експоненціальна %.4f%n",
                mean(r, Results::failedShare), s.predict(point), Math.exp(l.predict(point)));
    }

    private static void equation(String name, Regression.Result r) {
        double[] b = r.coefficients();
        System.out.printf("%-5s = %.4f %+.4f x1 %+.4f x2 %+.4f x3;  R = %.4f%n", name, b[0], b[1],
                b[2], b[3], r.correlation());
    }

    /** Перебір кількості ліній Л1. */
    private static void search() throws IOException {
        title("9. Пошук кількості ліній Л1 (40 прогонів, сталий режим)");
        System.out.println("N1      U1      U2   P відмов  ν, 1/хв    t зв, хв    СМО3");
        try (PrintWriter out = csv("search.csv", "n1,load1,load2,share,perMinute,total,orbit")) {
            for (int n = 12; n <= 20; n++) {
                Results[] r = steady(lines(n), 1);
                double[] v = {mean(r, Results::loadL1), mean(r, Results::loadL2),
                        mean(r, Results::failedShare), mean(r, Results::failedPerMinute),
                        mean(r, x -> x.totalTime().mean()), mean(r, Results::meanWaitingRetry)};
                System.out.printf("%2d %7.4f %7.4f %10.4f %8.4f %11.3f %7.2f%n", n, v[0], v[1],
                        v[2], v[3], v[4], v[5]);
                out.printf(Locale.ROOT, "%d,%.5f,%.5f,%.5f,%.5f,%.4f,%.3f%n", n, v[0], v[1], v[2],
                        v[3], v[4], v[5]);
            }
        }
    }

    /** Інше тлумачення меж: значення поза [min; max] замінюється найближчою межею. */
    private static Distribution clamped(double mean, double min, double max, long seed) {
        Distribution base = Distributions.exponential(mean, new SplittableRandom(seed));
        return () -> Math.min(max, Math.max(min, base.sample()));
    }

    private static void truncation() {
        title("10. Чутливість до способу врахування меж (усічення / обмеження значення)");
        System.out.println("N1  режим       U1 усіч  U1 обмеж   P усіч  P обмеж");
        for (int n : new int[] {10, 12, 14}) {
            Parameters p = lines(n);
            double warmUp = n == 10 ? 0 : WARM_UP;
            double time = n == 10 ? SHIFT : OBSERVATION;
            Results[] base = replicate(p, warmUp, time, 1, RUNS);
            Results[] other = new Results[RUNS];
            for (int i = 0; i < RUNS; i++) {
                Parameters.Delays d = p.delays(i + 1);
                Parameters.Delays delays = new Parameters.Delays(
                        clamped(p.intervalMean, p.intervalMin, p.intervalMax, 7000 + i),
                        d.retry(),
                        clamped(p.dialMean, p.dialMin, p.dialMax, 8000 + i),
                        clamped(p.talkMean, p.talkMin, p.talkMax, 9000 + i));
                other[i] = new TelephoneNetwork(n, delays, true).simulate(warmUp, time);
            }
            System.out.printf("%2d  %-10s %8.4f %9.4f %8.4f %8.4f%n", n,
                    n == 10 ? "480 хв" : "сталий", mean(base, Results::loadL1),
                    mean(other, Results::loadL1), mean(base, Results::failedShare),
                    mean(other, Results::failedShare));
        }
    }
}
