package app.flow.assistant.application;

import java.util.Map;

/** Who asks and with which parameters (all optional, as text, the way a chat button sends them). */
public record AssistantRequest(Long userId, Map<String, String> params) {

    /** No command needs more than a couple of parameters; the limit keeps a request from carrying junk. */
    public static final int MAX_PARAMS = 10;

    public static final int MAX_KEY_LENGTH = 50;
    public static final int MAX_VALUE_LENGTH = 100;

    /** Invalid parameters are the caller's mistake: {@link IllegalArgumentException} (400), never an NPE (500). */
    public AssistantRequest {
        if (params == null) {
            params = Map.of();
        } else {
            if (params.size() > MAX_PARAMS) {
                throw new IllegalArgumentException("Не больше " + MAX_PARAMS + " параметров");
            }
            // Iterate instead of containsKey(null)/containsValue(null): some Map implementations throw on null.
            params.forEach((name, value) -> {
                if (name == null || value == null) {
                    throw new IllegalArgumentException("Параметр без имени или значения: " + name);
                }
            });
            params = Map.copyOf(params);
        }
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
