/// A note as the user wrote it: the body of `POST /api/notes` and
/// `PUT /api/notes/{id}`.
///
/// `PUT` replaces the whole note. A client that sends only the title and the
/// text would unpin the note and drop its tags and its course, so [toJson]
/// always carries `pinned` and `tags` (and `courseId` when there is one).
class NoteDraft {
  const NoteDraft({
    required this.title,
    this.content = '',
    this.courseId,
    this.pinned = false,
    this.tags = const [],
  });

  static const int titleMaxLength = 200;
  static const int contentMaxLength = 20000;

  final String title;
  final String content;

  /// The course the note is about; the app has no field for it, so it is only
  /// carried over from the loaded note.
  final int? courseId;
  final bool pinned;
  final List<String> tags;

  NoteDraft copyWith({
    String? title,
    String? content,
    bool? pinned,
    List<String>? tags,
  }) => NoteDraft(
    title: title ?? this.title,
    content: content ?? this.content,
    courseId: courseId,
    pinned: pinned ?? this.pinned,
    tags: tags ?? this.tags,
  );

  Map<String, dynamic> toJson() {
    final text = content.trim();
    return {
      'title': title.trim(),
      if (text.isNotEmpty) 'content': text,
      'courseId': ?courseId,
      'pinned': pinned,
      'tags': tags,
    };
  }
}
