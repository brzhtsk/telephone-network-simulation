package ua.kpi.telephone.core;

import ua.kpi.telephone.random.Distribution;

/** Надходження замовлень ззовні. */
public final class Create extends Element {

    private final Distribution interval;
    private final Node next;
    private double nextTime;
    private long created;

    public Create(String name, Distribution interval, Node next) {
        super(name);
        this.interval = interval;
        this.next = next;
        this.nextTime = interval.sample();
    }

    @Override
    public double nextTime() {
        return nextTime;
    }

    @Override
    public void fire(double time) {
        nextTime = time + interval.sample();
        next.accept(new Request(++created, time), time);
    }

    /** Кількість замовлень, створених від початку моделювання. */
    public long created() {
        return created;
    }
}
