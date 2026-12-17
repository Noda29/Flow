import 'note_json.dart';

/// `NoteSummaryResponse` of `GET /api/notes`: a note in the list.
class NoteSummary {
  const NoteSummary({
    required this.id,
    required this.title,
    this.preview = '',
    this.courseId,
    this.pinned = false,
    this.tags = const [],
    this.updatedAt,
  });

  final int id;
  final String title;

  /// The start of the text (the backend cuts it), empty for a note without text.
  final String preview;
  final int? courseId;
  final bool pinned;
  final List<String> tags;

  /// When the note was last edited.
  final DateTime? updatedAt;

  factory NoteSummary.fromJson(Map<String, dynamic> json) => NoteSummary(
    id: (json['id'] as num?)?.toInt() ?? 0,
    title: json['title'] as String? ?? '',
    preview: json['preview'] as String? ?? '',
    courseId: (json['courseId'] as num?)?.toInt(),
    pinned: json['pinned'] as bool? ?? false,
    tags: parseTagList(json['tags']),
    updatedAt: parseInstant(json['updatedAt']),
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'title': title,
    'preview': preview,
    'courseId': courseId,
    'pinned': pinned,
    'tags': tags,
    'updatedAt': updatedAt?.toUtc().toIso8601String(),
  };
}
