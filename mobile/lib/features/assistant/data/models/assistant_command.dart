/// `ActionResponse` of `GET /api/assistant/actions`: one command of the
/// assistant (`show-risks`, `make-plan`, `recalculate-risks`, ...).
class AssistantCommand {
  const AssistantCommand({
    required this.id,
    required this.title,
    this.description,
  });

  final String id;
  final String title;
  final String? description;

  factory AssistantCommand.fromJson(Map<String, dynamic> json) =>
      AssistantCommand(
        id: json['id'] as String? ?? '',
        title: json['title'] as String? ?? '',
        description: json['description'] as String?,
      );

  Map<String, dynamic> toJson() => {
    'id': id,
    'title': title,
    'description': description,
  };
}

/// `ReplyItemResponse`: one line of a reply. [tag] is often a risk level
/// (`HIGH`), but any short text is allowed.
class ReplyItem {
  const ReplyItem({required this.title, this.detail, this.tag});

  final String title;
  final String? detail;
  final String? tag;

  factory ReplyItem.fromJson(Map<String, dynamic> json) => ReplyItem(
    title: json['title'] as String? ?? '',
    detail: json['detail'] as String?,
    tag: json['tag'] as String?,
  );

  Map<String, dynamic> toJson() => {
    'title': title,
    'detail': detail,
    'tag': tag,
  };
}

/// `ReplyResponse` of `POST /api/assistant/actions/{actionId}`.
class AssistantReply {
  const AssistantReply({
    required this.actionId,
    required this.message,
    this.items = const [],
  });

  final String actionId;
  final String message;
  final List<ReplyItem> items;

  factory AssistantReply.fromJson(Map<String, dynamic> json) {
    final rawItems = json['items'];
    return AssistantReply(
      actionId: json['actionId'] as String? ?? '',
      message: json['message'] as String? ?? '',
      items: rawItems is List
          ? rawItems
                .whereType<Map<String, dynamic>>()
                .map(ReplyItem.fromJson)
                .toList(growable: false)
          : const [],
    );
  }

  Map<String, dynamic> toJson() => {
    'actionId': actionId,
    'message': message,
    'items': [for (final i in items) i.toJson()],
  };
}
