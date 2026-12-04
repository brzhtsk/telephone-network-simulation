package ua.kpi.telephone.model;

import ua.kpi.telephone.stats.SampleStats;

/**
 * Вихідні характеристики за час спостереження (таблиця 1.3, формули 2.6 - 2.15).
 */
public record Results(
        double observationTime,
        SampleStats dialTime,
        SampleStats talkTime,
        SampleStats totalTime,
        double loadL1,
        double loadL2,
        long attempts,
        long failedAttempts,
        double failedShare,
        double failedPerMinute,
        double meanDialWait,
        double meanAttemptsPerCall,
        double meanWaitingRetry,
        int waitingRetryAtEnd) {
}
