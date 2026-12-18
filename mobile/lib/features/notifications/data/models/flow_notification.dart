/// `NotificationResponseType`: what happened.
enum NotificationType {
  newTask('NEW_TASK', 'Новая задача'),
  workSubmitted('WORK_SUBMITTED', 'Работа сдана'),
  workAccepted('WORK_ACCEPTED', 'Работа принята'),
  workReturned('WORK_RETURNED', 'Работа возвращена'),
  highRisk('HIGH_RISK', 'Риск сорвать срок'),
  taskGraded('TASK_GRADED', 'Оценка'),
  deadlineSoon('DEADLINE_SOON', 'Скоро дедлайн'),
  newMessage('NEW_MESSAGE', 'Сообщение'),
  newComment('NEW_COMMENT', 'Комментарий');

  const NotificationType(this.code, this.label);

  final String code;
  final String label;

  static NotificationType? tryParse(String? code) {
    for (final type in values) {
      if (type.code == code) return type;
    }
    return null;
  }
}

/// `NotificationResponse` of `GET /api/notifications` and
/// `POST /api/notifications/{id}/read`. Named `FlowNotification` because
/// Flutter already has a `Notification` class.
class FlowNotification {
  const FlowNotification({
    required this.id,
    required this.title,
    required this.read,
    this.type,
    this.body,
    this.taskId,
    this.createdAt,
  });

  final int id;

  /// Null when the server sends a type this app does not know yet.
  final NotificationType? type;
  final String title;
  final String? body;
  final int? taskId;
  final DateTime? createdAt;
  final bool read;

  /// HIGH_RISK notifications are highlighted in the list.
  bool get isImportant => type == NotificationType.highRisk;

  FlowNotification markedRead() => FlowNotification(
    id: id,
    type: type,
    title: title,
    body: body,
    taskId: taskId,
    createdAt: createdAt,
    read: true,
  );

  factory FlowNotification.fromJson(Map<String, dynamic> json) =>
      FlowNotification(
        id: (json['id'] as num?)?.toInt() ?? 0,
        type: NotificationType.tryParse(json['type'] as String?),
        title: json['title'] as String? ?? '',
        body: json['body'] as String?,
        taskId: (json['taskId'] as num?)?.toInt(),
        createdAt: json['createdAt'] is String
            ? DateTime.tryParse(json['createdAt'] as String)?.toLocal()
            : null,
        read: json['read'] as bool? ?? false,
      );

  Map<String, dynamic> toJson() => {
    'id': id,
    'type': type?.code,
    'title': title,
    'body': body,
    'taskId': taskId,
    'createdAt': createdAt?.toUtc().toIso8601String(),
    'read': read,
  };
}
