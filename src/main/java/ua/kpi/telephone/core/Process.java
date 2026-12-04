package ua.kpi.telephone.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.PriorityQueue;
import ua.kpi.telephone.random.Distribution;
import ua.kpi.telephone.stats.SampleStats;

/** Система масового обслуговування: однакові пристрої та черга FIFO перед ними. */
public final class Process extends Element implements Node {

    /** Необмежена кількість пристроїв або місць у черзі. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

    /** Зайнятий пристрій: замовлення, момент завершення та тривалість обслуговування. */
    private record Service(Request request, double finish, double duration, long order)
            implements Comparable<Service> {
        @Override
        public int compareTo(Service other) {
            int byTime = Double.compare(finish, other.finish);
            return byTime != 0 ? byTime : Long.compare(order, other.order);
        }
    }

    private final int channels;
    private final int maxQueue;
    private final Distribution delay;
    private final Deque<Request> queue = new ArrayDeque<>();
    /** Календар завершень: найближча подія вибирається за O(log n). */
    private final PriorityQueue<Service> busy = new PriorityQueue<>();
    private Node next;
    private long started;

    private final SampleStats serviceTimes = new SampleStats();
    private final SampleStats waitTimes = new SampleStats();
    private double queueArea;
    private double busyArea;

    public Process(String name, int channels, int maxQueue, Distribution delay) {
        super(name);
        this.channels = channels;
        this.maxQueue = maxQueue;
        this.delay = delay;
    }

    public void setNext(Node next) {
        this.next = next;
    }

    @Override
    public void accept(Request request, double time) {
        request.setEnteredAt(time);
        if (busy.size() < channels) {
            start(request, time);
        } else if (queue.size() < maxQueue) {
            queue.addLast(request);
        } else {
            // у моделі телефонної мережі це неможливо: цьому запобігає блокування маршруту
            throw new IllegalStateException("Немає місця в СМО " + name());
        }
    }

    private void start(Request request, double time) {
        double duration = delay.sample();
        waitTimes.add(time - request.enteredAt());
        busy.add(new Service(request, time + duration, duration, ++started));
    }

    @Override
    public double nextTime() {
        Service first = busy.peek();
        return first == null ? Double.POSITIVE_INFINITY : first.finish();
    }

    @Override
    public void fire(double time) {
        Service done = busy.remove();
        serviceTimes.add(done.duration());
        if (!queue.isEmpty()) {
            start(queue.removeFirst(), time);
        }
        next.accept(done.request(), time);
    }

    @Override
    public void doStatistics(double delta) {
        queueArea += queue.size() * delta;
        busyArea += busy.size() * delta;
    }

    @Override
    public void resetStatistics() {
        serviceTimes.reset();
        waitTimes.reset();
        queueArea = 0;
        busyArea = 0;
    }

    public int queueLength() {
        return queue.size();
    }

    public int busyCount() {
        return busy.size();
    }

    public double queueArea() {
        return queueArea;
    }

    public double busyArea() {
        return busyArea;
    }

    public SampleStats serviceTimes() {
        return serviceTimes;
    }

    public SampleStats waitTimes() {
        return waitTimes;
    }
}
