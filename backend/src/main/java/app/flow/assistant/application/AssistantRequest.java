package app.flow.assistant.application;

import java.util.Map;

/** Who asks and with which parameters (all optional, as text, the way a chat button sends them). */
public record AssistantRequest(Long userId, Map<String, String> params) {

    public AssistantRequest {
        params = params == null ? Map.of() : Map.copyOf(params);
    }

    public int intParam(String name, int defaultValue) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Параметр " + name + " должен быть числом");
        }
    }

    public <E extends Enum<E>> E enumParam(String name, Class<E> type, E defaultValue) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Enum.valueOf(type, value.strip());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Неизвестное значение параметра " + name + ": " + value);
        }
    }
}
