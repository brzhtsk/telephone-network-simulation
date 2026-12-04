package ua.kpi.telephone.core;

import java.util.function.BooleanSupplier;

/**
 * Розгалуження маршруту за пріоритетом із блокуванням (формула 2.1):
 * якщо основний маршрут заблокований, замовлення прямує резервним.
 */
public final class PriorityRouter implements Node {

    private final BooleanSupplier blocked;
    private final Node primary;
    private final Node fallback;
    private long attempts;
    private long failed;

    public PriorityRouter(BooleanSupplier blocked, Node primary, Node fallback) {
        this.blocked = blocked;
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public void accept(Request request, double time) {
        attempts++;
        request.addAttempt();
        if (blocked.getAsBoolean()) {
            failed++;
            fallback.accept(request, time);
        } else {
            primary.accept(request, time);
        }
    }

    public void resetStatistics() {
        attempts = 0;
        failed = 0;
    }

    public long attempts() {
        return attempts;
    }

    public long failed() {
        return failed;
    }
}
