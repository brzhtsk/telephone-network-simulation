package ua.kpi.telephone.core;

import ua.kpi.telephone.stats.SampleStats;

/** Вихід замовлень із мережі. */
public final class Sink implements Node {

    private long total;
    private final SampleStats timeInSystem = new SampleStats();
    private final SampleStats attempts = new SampleStats();

    @Override
    public void accept(Request request, double time) {
        total++;
        timeInSystem.add(time - request.createdAt());
        attempts.add(request.attempts());
    }

    public void resetStatistics() {
        timeInSystem.reset();
        attempts.reset();
    }

    /** Кількість замовлень, що покинули мережу від початку моделювання. */
    public long total() {
        return total;
    }

    public SampleStats timeInSystem() {
        return timeInSystem;
    }

    public SampleStats attempts() {
        return attempts;
    }
}
