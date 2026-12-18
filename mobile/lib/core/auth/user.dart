/// Roles as the backend sends them (`users.role` discriminator).
enum UserRole {
  student('STUDENT', 'Студент'),
  teacher('TEACHER', 'Преподаватель'),
  curator('CURATOR', 'Куратор'),
  admin('ADMIN', 'Администратор'),
  unknown('UNKNOWN', 'Пользователь');

  const UserRole(this.code, this.label);

  /// Value in JSON: `STUDENT`, `TEACHER`, ...
  final String code;

  /// Russian label for the UI.
  final String label;

  static UserRole fromCode(String? code) => UserRole.values.firstWhere(
    (r) => r.code == code,
    orElse: () => UserRole.unknown,
  );

  /// Who sees which part of the app (mirrors frontend/src/auth/roles.ts).
  /// The backend still checks access; this only hides useless UI.
  bool canAccess(AppArea area) => area.roles.contains(this);
}

/// Parts of the app that are not available to every role.
enum AppArea {
  learning({UserRole.student, UserRole.teacher, UserRole.curator}),
  progress({UserRole.student}),
  assistant({UserRole.student, UserRole.curator, UserRole.admin}),
  tasksMy({UserRole.student}),
  tasksAuthored({UserRole.teacher}),
  admin({UserRole.admin});

  const AppArea(this.roles);

  final Set<UserRole> roles;
}

/// The signed-in user: `UserResponse` from `/api/users/me` and `/api/auth/login`.
class User {
  const User({
    required this.id,
    required this.email,
    required this.fullName,
    required this.role,
    this.groupId,
  });

  final int id;
  final String email;
  final String fullName;
  final UserRole role;

  /// Study group of a student; null for staff.
  final int? groupId;

  factory User.fromJson(Map<String, dynamic> json) => User(
    id: (json['id'] as num?)?.toInt() ?? 0,
    email: json['email'] as String? ?? '',
    fullName: json['fullName'] as String? ?? '',
    role: UserRole.fromCode(json['role'] as String?),
    groupId: (json['groupId'] as num?)?.toInt(),
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'email': email,
    'fullName': fullName,
    'role': role.code,
    'groupId': groupId,
  };

  /// First letter for avatars.
  String get initial =>
      fullName.trim().isEmpty ? '?' : fullName.trim()[0].toUpperCase();
}
