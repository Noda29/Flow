import 'note_draft.dart';
import 'note_json.dart';

/// `NoteResponse` of `GET /api/notes/{id}`: the whole note.
class Note {
  const Note({
    required this.id,
    required this.title,
    this.content = '',
    this.courseId,
    this.pinned = false,
    this.tags = const [],
    this.createdAt,
  });

  final int id;
  final String title;
  final String content;
  final int? courseId;
  final bool pinned;
  final List<String> tags;
  final DateTime? createdAt;

  /// The note as a form value, to edit it and send it back whole.
  NoteDraft toDraft() => NoteDraft(
    title: title,
    content: content,
    courseId: courseId,
    pinned: pinned,
    tags: tags,
  );

  factory Note.fromJson(Map<String, dynamic> json) => Note(
    id: (json['id'] as num?)?.toInt() ?? 0,
    title: json['title'] as String? ?? '',
    content: json['content'] as String? ?? '',
    courseId: (json['courseId'] as num?)?.toInt(),
    pinned: json['pinned'] as bool? ?? false,
    tags: parseTagList(json['tags']),
    createdAt: parseInstant(json['createdAt']),
  );

  Map<String, dynamic> toJson() => {
    'id': id,
    'title': title,
    'content': content,
    'courseId': courseId,
    'pinned': pinned,
    'tags': tags,
    'createdAt': createdAt?.toUtc().toIso8601String(),
  };
}
