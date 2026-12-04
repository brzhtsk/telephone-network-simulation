package ua.kpi.telephone.random;

/** Генератор випадкової часової затримки (у хвилинах). */
@FunctionalInterface
public interface Distribution {
    double sample();
}
