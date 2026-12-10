package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;

class ScheduleConflictsTest {

    @ParameterizedTest
    @CsvSource({
        "ex_lessons_room_overlap, Аудитория уже занята в это время",
        "ex_lessons_group_overlap, У группы уже есть занятие в это время",
        "ex_lessons_teacher_overlap, Преподаватель уже ведёт занятие в это время"
    })
    void should_explainOverlap_when_exclusionConstraintBroken(String constraint, String message) {
        var ex = violation("ERROR: conflicting key value violates exclusion constraint \"" + constraint + "\"");

        assertThat(ScheduleConflicts.translate(ex)).hasMessage(message);
    }

    @Test
    void should_rethrowOriginal_when_otherConstraintBroken() {
        var ex = violation("ERROR: insert or update violates foreign key constraint \"fk_lessons_course_offering\"");

        assertThatThrownBy(() -> ScheduleConflicts.translate(ex)).isSameAs(ex);
    }

    private static DataIntegrityViolationException violation(String sqlMessage) {
        return new DataIntegrityViolationException("could not execute statement", new SQLException(sqlMessage));
    }
}
