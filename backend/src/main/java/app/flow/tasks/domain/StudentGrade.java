package app.flow.tasks.domain;

import java.math.BigDecimal;

/** A student's result in a course: how many works are scored and the final percentage ({@code null} = none yet). */
public record StudentGrade(Long studentId, int gradedWorks, BigDecimal finalPercent) {}
