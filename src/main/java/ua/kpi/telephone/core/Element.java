package ua.kpi.telephone.core;

/** Елемент моделі, який може породжувати події. */
public abstract class Element {

    private final String name;

    protected Element(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    /** Момент найближчої події елемента або нескінченність. */
    public abstract double nextTime();

    /** Виконання найближчої події елемента. */
    public abstract void fire(double time);

    /** Накопичення статистики на інтервалі, де стан не змінюється. */
    public void doStatistics(double delta) {
    }

    public void resetStatistics() {
    }
}
