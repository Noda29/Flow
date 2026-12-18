package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RussianPluralTest {

    @ParameterizedTest
    @CsvSource({
        "0,   0 задач",
        "1,   1 задача",
        "2,   2 задачи",
        "4,   4 задачи",
        "5,   5 задач",
        "11,  11 задач",
        "12,  12 задач",
        "14,  14 задач",
        "21,  21 задача",
        "22,  22 задачи",
        "111, 111 задач",
        "101, 101 задача",
    })
    void should_pickNounForm_when_numberGiven(long count, String expected) {
        assertThat(RussianPlural.of(count, "задача", "задачи", "задач")).isEqualTo(expected);
    }
}
