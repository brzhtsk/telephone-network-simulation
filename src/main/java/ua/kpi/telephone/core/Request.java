package ua.kpi.telephone.core;

/** Замовлення мережі масового обслуговування (виклик абонента). */
public final class Request {

    private final long id;
    private final double createdAt;
    private double enteredAt;
    private int attempts;

    public Request(long id, double createdAt) {
        this.id = id;
        this.createdAt = createdAt;
    }

    public long id() {
        return id;
    }

    /** Момент першої спроби виклику. */
    public double createdAt() {
        return createdAt;
    }

    /** Момент надходження в поточну СМО. */
    public double enteredAt() {
        return enteredAt;
    }

    void setEnteredAt(double time) {
        enteredAt = time;
    }

    public int attempts() {
        return attempts;
    }

    void addAttempt() {
        attempts++;
    }
}
