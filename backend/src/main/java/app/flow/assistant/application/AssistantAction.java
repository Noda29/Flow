package app.flow.assistant.application;

/**
 * Command: one thing «Помощник Флоу» can do. Every implementation is a Spring bean and arrives in a
 * {@code List<AssistantAction>}, so a new ability is a new class, without touching the dispatcher.
 */
public interface AssistantAction {

    /** Stable key used in the URL, e.g. {@code make-plan}. */
    String id();

    /** Button text. */
    String title();

    String description();

    AssistantReply execute(AssistantRequest request);
}
