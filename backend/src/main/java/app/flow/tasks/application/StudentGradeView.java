package app.flow.tasks.application;

import java.math.BigDecimal;

/** A student's final result in a course; {@code finalPercent == null} while nothing is scored. */
public record StudentGradeView(PersonView student, int gradedWorks, BigDecimal finalPercent) {}
