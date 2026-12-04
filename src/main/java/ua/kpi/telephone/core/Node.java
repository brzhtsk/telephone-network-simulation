package ua.kpi.telephone.core;

/** Елемент маршруту, здатний прийняти замовлення. */
public interface Node {
    void accept(Request request, double time);
}
