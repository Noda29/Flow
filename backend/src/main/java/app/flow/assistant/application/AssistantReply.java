package app.flow.assistant.application;

import java.util.List;

/** What the assistant answers to a command: a sentence for the chat bubble plus items to show as cards. */
public record AssistantReply(String actionId, String message, List<ReplyItem> items) {

    public AssistantReply {
        items = List.copyOf(items);
    }
}
