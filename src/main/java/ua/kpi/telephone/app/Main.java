package ua.kpi.telephone.app;

import ua.kpi.telephone.model.Parameters;
import ua.kpi.telephone.model.Results;
import ua.kpi.telephone.model.TelephoneNetwork;
import ua.kpi.telephone.stats.SampleStats;

/**
 * Один прогін моделі. Аргументи (необов'язкові), приклад:
 * lines=14 lines2=1 time=10000 warmup=1000 seed=7 protocol=20
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Parameters parameters = new Parameters();
        double time = 480;
        double warmUp = 0;
        long seed = 1;
        int protocol = 0;
        for (String arg : args) {
            String[] pair = arg.split("=", 2);
            if (pair.length != 2) {
                throw new IllegalArgumentException("Очікується ключ=значення: " + arg);
            }
            String value = pair[1];
            switch (pair[0]) {
                case "lines" -> parameters.voiceLines = Integer.parseInt(value);
                case "lines2" -> parameters.dialLines = Integer.parseInt(value);
                case "interval" -> parameters.intervalMean = Double.parseDouble(value);
                case "retry" -> parameters.retryMean = Double.parseDouble(value);
                case "dial" -> parameters.dialMean = Double.parseDouble(value);
                case "talk" -> parameters.talkMean = Double.parseDouble(value);
                case "time" -> time = Double.parseDouble(value);
                case "warmup" -> warmUp = Double.parseDouble(value);
                case "seed" -> seed = Long.parseLong(value);
                case "protocol" -> protocol = Integer.parseInt(value);
                default -> throw new IllegalArgumentException("Невідомий аргумент: " + arg);
            }
        }

        TelephoneNetwork network = new TelephoneNetwork(parameters, seed);
        if (protocol > 0) {
            int limit = protocol;
            network.model().setListener((element, number) -> {
                if (number <= limit) {
                    System.out.printf("%4d  t=%9.3f  %-14s %s%n", number, network.model().time(),
                            element.name(), network.state());
                }
            });
        }
        Results results = network.simulate(warmUp, time);

        System.out.printf("Лінії Л1: %d, перехідний період: %.0f хв, спостереження: %.0f хв, seed: %d%n",
                parameters.voiceLines, warmUp, results.observationTime(), seed);
        System.out.printf("%n%-32s %8s %9s %9s %9s %9s%n", "Величина, хв", "n", "середнє", "відхил.",
                "мін.", "макс.");
        print("Тривалість набору номера", results.dialTime());
        print("Тривалість розмови", results.talkTime());
        print("Загальний час здійснення зв'язку", results.totalTime());
        System.out.printf("%nЗавантаження ліній Л1:            %.4f%n", results.loadL1());
        System.out.printf("Завантаження лінії Л2:            %.4f%n", results.loadL2());
        System.out.printf("Спроб / невдалих:                 %d / %d%n", results.attempts(),
                results.failedAttempts());
        System.out.printf("Частка невдалих спроб:            %.4f%n", results.failedShare());
        System.out.printf("Невдалих спроб за хвилину:        %.4f%n", results.failedPerMinute());
        System.out.printf("Середнє очікування лінії Л2, хв:  %.4f%n", results.meanDialWait());
        System.out.printf("Спроб на завершений виклик:       %.3f%n", results.meanAttemptsPerCall());
        System.out.printf("Середня кількість у СМО3:         %.2f%n", results.meanWaitingRetry());
        System.out.printf("У СМО3 наприкінці:                %d%n", results.waitingRetryAtEnd());
    }

    private static void print(String name, SampleStats s) {
        System.out.printf("%-32s %8d %9.3f %9.3f %9.3f %9.3f%n", name, s.count(), s.mean(),
                s.deviation(), s.min(), s.max());
    }
}
