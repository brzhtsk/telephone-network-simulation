package ua.kpi.telephone.model;

import java.util.List;
import ua.kpi.telephone.core.Create;
import ua.kpi.telephone.core.Element;
import ua.kpi.telephone.core.Model;
import ua.kpi.telephone.core.Node;
import ua.kpi.telephone.core.PriorityRouter;
import ua.kpi.telephone.core.Process;
import ua.kpi.telephone.core.Sink;
import ua.kpi.telephone.stats.SampleStats;

/** Мережа масового обслуговування приватної телефонної мережі (рисунок 2.1). */
public final class TelephoneNetwork {

    private final int voiceLines;
    private final int dialLines;
    private final Process dial;
    private final Process talk;
    private final Process retry;
    private final PriorityRouter router;
    private final Create calls;
    private final Sink completed = new Sink();
    private final Sink lost = new Sink();
    private final Model model;
    private double observationStart;

    public TelephoneNetwork(Parameters parameters, long seed) {
        this(parameters.voiceLines, parameters.dialLines, parameters.delays(seed), true);
    }

    /**
     * @param retriesEnabled false - відмова остаточна (лише для верифікації)
     */
    public TelephoneNetwork(int voiceLines, int dialLines, Parameters.Delays delays,
                            boolean retriesEnabled) {
        if (voiceLines < 1 || dialLines < 1) {
            throw new IllegalArgumentException("Потрібна щонайменше одна лінія кожного типу");
        }
        this.voiceLines = voiceLines;
        this.dialLines = dialLines;
        dial = new Process("СМО1 набір", dialLines, Process.UNLIMITED, delays.dial());
        talk = new Process("СМО2 розмова", voiceLines, 0, delays.talk());
        retry = new Process("СМО3 повтор", Process.UNLIMITED, 0, delays.retry());

        Node fallback = retriesEnabled ? retry : lost;
        router = new PriorityRouter(() -> busyVoiceLines() >= this.voiceLines, dial, fallback);

        dial.setNext(talk);
        talk.setNext(completed);
        retry.setNext(router);
        calls = new Create("надходження", delays.interval(), router);

        List<Element> elements = List.of(dial, talk, retry, calls);
        model = new Model(elements);
    }

    /** L1 + K1 + K2 - кількість зайнятих ліній Л1. */
    public int busyVoiceLines() {
        return dial.queueLength() + dial.busyCount() + talk.busyCount();
    }

    /**
     * @param warmUp      тривалість перехідного періоду, статистика за нього відкидається
     * @param observation тривалість спостереження
     */
    public Results simulate(double warmUp, double observation) {
        model.run(model.time() + warmUp);
        resetStatistics();
        model.run(model.time() + observation);
        return results();
    }

    private void resetStatistics() {
        model.resetStatistics();
        router.resetStatistics();
        completed.resetStatistics();
        lost.resetStatistics();
        observationStart = model.time();
    }

    private Results results() {
        double time = model.time() - observationStart;
        long attempts = router.attempts();
        long failed = router.failed();
        return new Results(
                time,
                dial.serviceTimes(),
                talk.serviceTimes(),
                completed.timeInSystem(),
                (dial.queueArea() + dial.busyArea() + talk.busyArea()) / (voiceLines * time),
                dial.busyArea() / (dialLines * time),
                attempts,
                failed,
                attempts == 0 ? 0 : (double) failed / attempts,
                failed / time,
                dial.waitTimes().mean(),
                completed.attempts().mean(),
                retry.busyArea() / time,
                retry.busyCount());
    }

    /** Кількість спроб дзвінка для кожного завершеного виклику (для ідентифікації закону). */
    public SampleStats attemptsPerCall() {
        return completed.attempts();
    }

    /** Стан мережі для протоколу подій. */
    public String state() {
        return String.format("L1=%d K1=%d K2=%d K3=%d", dial.queueLength(), dial.busyCount(),
                talk.busyCount(), retry.busyCount());
    }

    /** Інваріанти: обмеження на лінії та баланс замовлень. */
    public void checkInvariants() {
        require(busyVoiceLines() <= voiceLines, "зайнято більше ліній Л1, ніж є");
        require(dial.busyCount() <= dialLines, "зайнято більше ліній Л2, ніж є");
        require(dial.queueLength() == 0 || dial.busyCount() == dialLines, "черга при вільній лінії Л2");
        require(calls.created() == completed.total() + lost.total() + busyVoiceLines() + retry.busyCount(),
                "порушено баланс викликів");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    public Model model() {
        return model;
    }
}
