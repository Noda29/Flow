package app.flow.assistant.application;

/** One line of an assistant reply: what, a detail line, and a short tag (e.g. the risk level). */
public record ReplyItem(String title, String detail, String tag) {}
