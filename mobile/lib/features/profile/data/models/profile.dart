import '../../../../core/auth/user.dart';

/// «Личная карточка»: `UserResponse` of `GET /api/users/me` plus the group
/// code. `UserResponse` has only `groupId`, so the code is taken from the
/// student's courses (`CourseResponse.groupCode`), as on the web.
class Profile {
  const Profile({
    required this.id,
    required this.email,
    required this.fullName,
    required this.role,
    this.groupId,
    this.groupCode,
  });

  final int id;
  final String email;
  final String fullName;
  final UserRole role;
  final int? groupId;

  /// `D-23-2`; null for staff or when it could not be loaded.
  final String? groupCode;

  /// First letter for the avatar.
  String get initial =>
      fullName.trim().isEmpty ? '?' : fullName.trim()[0].toUpperCase();

  factory Profile.fromJson(Map<String, dynamic> json, {String? groupCode}) =>
      Profile(
        id: (json['id'] as num?)?.toInt() ?? 0,
        email: json['email'] as String? ?? '',
        fullName: json['fullName'] as String? ?? '',
        role: UserRole.fromCode(json['role'] as String?),
        groupId: (json['groupId'] as num?)?.toInt(),
        groupCode: groupCode,
      );

  Map<String, dynamic> toJson() => {
    'id': id,
    'email': email,
    'fullName': fullName,
    'role': role.code,
    'groupId': groupId,
  };
}
