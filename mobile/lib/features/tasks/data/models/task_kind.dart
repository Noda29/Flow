/// Who set the task (`TaskKind` on the backend).
enum TaskKind {
  personal('PERSONAL', 'Индивидуальная задача'),
  teacher('TEACHER', 'От преподавателя'),
  group('GROUP', 'Групповая задача');

  const TaskKind(this.code, this.label);

  final String code;
  final String label;

  /// Null when the server sends a kind this app does not know yet.
  static TaskKind? tryParse(String? code) {
    for (final kind in values) {
      if (kind.code == code) return kind;
    }
    return null;
  }
}

/// `TaskStatus` values as the backend sends them. Labels and colors live in
/// `EntityStyles.taskStatus` (core), not here.
abstract final class TaskStatus {
  static const String todo = 'TODO';
  static const String inProgress = 'IN_PROGRESS';
  static const String submitted = 'SUBMITTED';
  static const String done = 'DONE';
}

/// What the student's button does for a task in [status], or null when there
/// is nothing to do. The backend moves TODO → IN_PROGRESS → SUBMITTED;
/// a personal task is finished by the student himself (DONE).
String? advanceLabelFor(String status, TaskKind? kind) => switch (status) {
  TaskStatus.todo => 'Взять в работу',
  TaskStatus.inProgress =>
    kind == TaskKind.personal ? 'Завершить' : 'Сдать на проверку',
  _ => null,
};

/// Text of the confirmation after the button of [advanceLabelFor] worked.
String advanceSuccessMessage(String status, TaskKind? kind) => switch (status) {
  TaskStatus.todo => 'Задача взята в работу',
  TaskStatus.inProgress =>
    kind == TaskKind.personal ? 'Задача завершена' : 'Задача сдана на проверку',
  _ => 'Статус обновлён',
};
