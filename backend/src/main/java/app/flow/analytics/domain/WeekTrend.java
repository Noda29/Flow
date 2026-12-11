package app.flow.analytics.domain;

import java.time.LocalDate;

/**
 * One week of the trend: assignments due that week, how many were accepted on time, the running total of on-time
 * work and the change against the previous week ({@code null} for the first week).
 */
public record WeekTrend(LocalDate weekStart, int due, int onTime, int cumulativeOnTime, Integer changeFromPrevious) {}
