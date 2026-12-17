import 'dart:math' as math;

/// `DashboardResponse` of `GET /api/dashboard` (backend `DashboardFacade`):
/// every block of «Главная» in one request. Which blocks the user's role gets
/// is listed in [sections]; the other lists come empty.
/// Contract: frontend/src/api/generated/model/dashboardResponse.ts.
class Dashboard {
  const Dashboard({
    required this.fullName,
    required this.role,
    required this.sections,
    this.todaySchedule = const [],
    this.myTasks = const [],
    this.authoredTasks = const [],
    this.chats = const [],
    this.upcoming = const [],
    this.unreadNotifications = 0,
    this.monthProgress,
    this.highRiskTasks = 0,
  });

  final String fullName;

  /// `STUDENT` / `TEACHER` / `CURATOR` / `ADMIN`.
  final String role;

  /// `SCHEDULE`, `MY_TASKS`, `AUTHORED_TASKS`, `CHATS`, `UPCOMING`,
  /// `PROGRESS`, `RISKS`.
  final Set<String> sections;
  final List<DashboardLesson> todaySchedule;
  final List<DashboardTask> myTasks;
  final List<DashboardAuthoredTask> authoredTasks;
  final List<DashboardChat> chats;
  final List<DashboardEvent> upcoming;
  final int unreadNotifications;
  final DashboardProgress? monthProgress;
  final int highRiskTasks;

  bool has(String section) => sections.contains(section);

  /// «Гузель» of «Гузель Кылычбекова», for the greeting.
  String get firstName {
    final parts = fullName.trim().split(RegExp(r'\s+'));
    return parts.first;
  }

  factory Dashboard.fromJson(Map<String, dynamic> json) => Dashboard(
    fullName: json['fullName'] as String? ?? '',
    role: json['role'] as String? ?? '',
    sections: {
      for (final s in json['sections'] as List? ?? const [])
        if (s is String) s,
    },
    todaySchedule: _list(json['todaySchedule'], DashboardLesson.fromJson),
    myTasks: _list(json['myTasks'], DashboardTask.fromJson),
    authoredTasks: _list(json['authoredTasks'], DashboardAuthoredTask.fromJson),
    chats: _list(json['chats'], DashboardChat.fromJson),
    upcoming: _list(json['upcoming'], DashboardEvent.fromJson),
    unreadNotifications: _int(json['unreadNotifications']),
    monthProgress: json['monthProgress'] is Map<String, dynamic>
        ? DashboardProgress.fromJson(
            json['monthProgress'] as Map<String, dynamic>,
          )
        : null,
    highRiskTasks: _int(json['highRiskTasks']),
  );

  Map<String, dynamic> toJson() => {
    'fullName': fullName,
    'role': role,
    'sections': sections.toList(),
    'todaySchedule': [for (final l in todaySchedule) l.toJson()],
    'myTasks': [for (final t in myTasks) t.toJson()],
    'authoredTasks': [for (final t in authoredTasks) t.toJson()],
    'chats': [for (final c in chats) c.toJson()],
    'upcoming': [for (final e in upcoming) e.toJson()],
    'unreadNotifications': unreadNotifications,
    'monthProgress': monthProgress?.toJson(),
    'highRiskTasks': highRiskTasks,
  };
}

/// `LessonCard`: a lesson of today's schedule.
class DashboardLesson {
  const DashboardLesson({
    required this.subjectName,
    required this.type,
    this.startsAt,
    this.endsAt,
    this.roomCode,
  });

  final DateTime? startsAt;
  final DateTime? endsAt;
  final String subjectName;

  /// `LECTURE` / `PRACTICE` / `LAB_WORK` / `EXAM`.
  final String type;
  final String? roomCode;

  factory DashboardLesson.fromJson(Map<String, dynamic> json) =>
      DashboardLesson(
        startsAt: _date(json['startsAt']),
        endsAt: _date(json['endsAt']),
        subjectName: json['subjectName'] as String? ?? '',
        type: json['type'] as String? ?? '',
        roomCode: json['roomCode'] as String?,
      );

  Map<String, dynamic> toJson() => {
    'startsAt': startsAt?.toUtc().toIso8601String(),
    'endsAt': endsAt?.toUtc().toIso8601String(),
    'subjectName': subjectName,
    'type': type,
    'roomCode': roomCode,
  };
}

/// `TaskCard`: a task of the student («Мои задачи»).
class DashboardTask {
  const DashboardTask({
    required this.taskId,
    required this.title,
    required this.status,
    this.subjectName,
    this.deadline,
    this.author,
  });

  final int taskId;
  final String title;
  final String? subjectName;
  final DateTime? deadline;

  /// `TODO` / `IN_PROGRESS` / `SUBMITTED` / `DONE`.
  final String status;

  /// Teacher's name for a task «От преподавателя»; null for a personal task.
  final String? author;

  factory DashboardTask.fromJson(Map<String, dynamic> json) => DashboardTask(
    taskId: _int(json['taskId']),
    title: json['title'] as String? ?? '',
    subjectName: json['subjectName'] as String?,
    deadline: _date(json['deadline']),
    status: json['status'] as String? ?? 'TODO',
    author: json['author'] as String?,
  );

  Map<String, dynamic> toJson() => {
    'taskId': taskId,
    'title': title,
    'subjectName': subjectName,
    'deadline': deadline?.toUtc().toIso8601String(),
    'status': status,
    'author': author,
  };
}

/// `AuthoredTaskCard`: a task the teacher gave to groups («Задачи группам»).
class DashboardAuthoredTask {
  const DashboardAuthoredTask({
    required this.taskId,
    required this.title,
    required this.assigned,
    required this.done,
    this.subjectName,
    this.deadline,
  });

  final int taskId;
  final String title;
  final String? subjectName;
  final DateTime? deadline;
  final int assigned;
  final int done;

  /// Never «17 из 5» (mock-up bug): done is capped by assigned.
  int get safeDone => done.clamp(0, math.max(0, assigned));

  factory DashboardAuthoredTask.fromJson(Map<String, dynamic> json) =>
      DashboardAuthoredTask(
        taskId: _int(json['taskId']),
        title: json['title'] as String? ?? '',
        subjectName: json['subjectName'] as String?,
        deadline: _date(json['deadline']),
        assigned: _int(json['assigned']),
        done: _int(json['done']),
      );

  Map<String, dynamic> toJson() => {
    'taskId': taskId,
    'title': title,
    'subjectName': subjectName,
    'deadline': deadline?.toUtc().toIso8601String(),
    'assigned': assigned,
    'done': done,
  };
}

/// `ChatCard`: a chat with its last message («Сообщество»).
class DashboardChat {
  const DashboardChat({
    required this.chatId,
    required this.title,
    this.lastMessage,
    this.lastMessageAt,
  });

  final int chatId;
  final String title;
  final String? lastMessage;
  final DateTime? lastMessageAt;

  factory DashboardChat.fromJson(Map<String, dynamic> json) => DashboardChat(
    chatId: _int(json['chatId']),
    title: json['title'] as String? ?? '',
    lastMessage: json['lastMessage'] as String?,
    lastMessageAt: _date(json['lastMessageAt']),
  );

  Map<String, dynamic> toJson() => {
    'chatId': chatId,
    'title': title,
    'lastMessage': lastMessage,
    'lastMessageAt': lastMessageAt?.toUtc().toIso8601String(),
  };
}

/// `EventCard`: a row of `v_calendar_items` («Ближайшие события»).
class DashboardEvent {
  const DashboardEvent({
    required this.itemType,
    required this.title,
    this.subtype,
    this.startsAt,
  });

  /// `LESSON` / `TASK_DEADLINE` / `EVENT`.
  final String itemType;
  final String title;

  /// Lesson type, task kind or event kind (`COLLEGE`, `PERSONAL`).
  final String? subtype;
  final DateTime? startsAt;

  factory DashboardEvent.fromJson(Map<String, dynamic> json) => DashboardEvent(
    itemType: json['itemType'] as String? ?? '',
    title: json['title'] as String? ?? '',
    subtype: json['subtype'] as String?,
    startsAt: _date(json['startsAt']),
  );

  Map<String, dynamic> toJson() => {
    'itemType': itemType,
    'title': title,
    'subtype': subtype,
    'startsAt': startsAt?.toUtc().toIso8601String(),
  };
}

/// `ProgressCard`: tasks due this month and how many are done.
class DashboardProgress {
  const DashboardProgress({
    required this.month,
    required this.done,
    required this.total,
  });

  /// `2026-12`.
  final String month;
  final int done;
  final int total;

  /// Done capped by total (never «17 из 5»).
  int get safeTotal => math.max(0, total);
  int get safeDone => done.clamp(0, safeTotal);

  /// 0..100, recomputed from done / total instead of trusting the server.
  int get percent => safeTotal == 0 ? 0 : (safeDone * 100 / safeTotal).round();

  factory DashboardProgress.fromJson(Map<String, dynamic> json) =>
      DashboardProgress(
        month: json['month'] as String? ?? '',
        done: _int(json['done']),
        total: _int(json['total']),
      );

  Map<String, dynamic> toJson() => {
    'month': month,
    'done': done,
    'total': total,
    'percent': percent,
  };
}

List<T> _list<T>(Object? raw, T Function(Map<String, dynamic>) fromJson) =>
    raw is List
    ? raw.whereType<Map<String, dynamic>>().map(fromJson).toList()
    : <T>[];

int _int(Object? value) => (value as num?)?.toInt() ?? 0;

DateTime? _date(Object? value) =>
    value is String ? DateTime.tryParse(value)?.toLocal() : null;
