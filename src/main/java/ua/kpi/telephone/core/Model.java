package ua.kpi.telephone.core;

import java.util.List;
import java.util.function.ObjIntConsumer;

/** Алгоритм імітації з просуванням часу до найближчої події. */
public final class Model {

    private final List<Element> elements;
    private double time;
    private long events;
    private ObjIntConsumer<Element> listener;

    /**
     * @param elements елементи в порядку пріоритету одночасних подій
     *                 (завершення обслуговування перед надходженнями)
     */
    public Model(List<Element> elements) {
        this.elements = List.copyOf(elements);
    }

    /** Спостерігач, що викликається після кожної події (протокол, перевірки). */
    public void setListener(ObjIntConsumer<Element> listener) {
        this.listener = listener;
    }

    public void run(double until) {
        while (true) {
            Element nearest = null;
            double nextTime = Double.POSITIVE_INFINITY;
            for (Element element : elements) {
                if (element.nextTime() < nextTime) {
                    nextTime = element.nextTime();
                    nearest = element;
                }
            }
            if (nearest == null || nextTime > until) {
                break;
            }
            advance(nextTime);
            nearest.fire(time);
            events++;
            if (listener != null) {
                listener.accept(nearest, (int) Math.min(events, Integer.MAX_VALUE));
            }
        }
        advance(until);
    }

    private void advance(double newTime) {
        double delta = newTime - time;
        for (Element element : elements) {
            element.doStatistics(delta);
        }
        time = newTime;
    }

    public void resetStatistics() {
        elements.forEach(Element::resetStatistics);
    }

    public double time() {
        return time;
    }

    public long events() {
        return events;
    }
}
