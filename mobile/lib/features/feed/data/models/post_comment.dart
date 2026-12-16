import 'feed_json.dart';
import 'identified.dart';

/// `CommentResponse`: a flat comment under a post. (The request calls the
/// text `text`, the answer calls it `body`.)
class PostComment implements Identified {
  const PostComment({
    required this.id,
    required this.postId,
    required this.authorId,
    required this.authorName,
    required this.body,
    this.createdAt,
  });

  /// What a comment shows as the author when the server has no name for them.
  static const String unknownAuthor = 'Участник';

  @override
  final int id;
  final int postId;
  final int authorId;
  final String authorName;
  final String body;
  final DateTime? createdAt;

  factory PostComment.fromJson(Map<String, dynamic> json) => PostComment(
    id: (json['id'] as num?)?.toInt() ?? 0,
    postId: (json['postId'] as num?)?.toInt() ?? 0,
    authorId: (json['authorId'] as num?)?.toInt() ?? 0,
    authorName: nonBlank(json['authorName']) ?? unknownAuthor,
    body: json['body'] as String? ?? '',
    createdAt: parseInstant(json['createdAt']),
  );
}
