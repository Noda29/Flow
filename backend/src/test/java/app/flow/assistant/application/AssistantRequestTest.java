package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.assistant.domain.PlanningMode;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AssistantRequestTest {

    @Test
    void should_useDefaults_when_paramsMissing() {
        AssistantRequest request = new AssistantRequest(1L, null);

        assertThat(request.intParam("days", 7)).isEqualTo(7);
        assertThat(request.enumParam("mode", PlanningMode.class, PlanningMode.HIGHEST_RISK))
                .isEqualTo(PlanningMode.HIGHEST_RISK);
    }

    @Test
    void should_parseValues_when_given() {
        AssistantRequest request = new AssistantRequest(1L, Map.of("days", " 5 ", "mode", "EARLIEST_DEADLINE"));

        assertThat(request.intParam("days", 7)).isEqualTo(5);
        assertThat(request.enumParam("mode", PlanningMode.class, PlanningMode.HIGHEST_RISK))
                .isEqualTo(PlanningMode.EARLIEST_DEADLINE);
    }

    @Test
    void should_rejectAsBadInput_when_nameOrValueIsNull() {
        Map<String, String> nullValue = new HashMap<>();
        nullValue.put("days", null);
        Map<String, String> nullName = new HashMap<>();
        nullName.put(null, "5");

        assertThatThrownBy(() -> new AssistantRequest(1L, nullValue))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("days");
        assertThatThrownBy(() -> new AssistantRequest(1L, nullName)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectAsBadInput_when_tooManyParams() {
        Map<String, String> many = new HashMap<>();
        for (int i = 0; i <= AssistantRequest.MAX_PARAMS; i++) {
            many.put("p" + i, "v");
        }

        assertThatThrownBy(() -> new AssistantRequest(1L, many))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(AssistantRequest.MAX_PARAMS));
    }

    @Test
    void should_rejectWithReadableMessage_when_valueInvalid() {
        AssistantRequest request = new AssistantRequest(1L, Map.of("days", "семь", "mode", "FASTEST"));

        assertThatThrownBy(() -> request.intParam("days", 7)).hasMessageContaining("days");
        assertThatThrownBy(() -> request.enumParam("mode", PlanningMode.class, PlanningMode.HIGHEST_RISK))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FASTEST");
    }
}
