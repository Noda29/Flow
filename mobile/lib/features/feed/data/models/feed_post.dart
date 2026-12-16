import 'feed_json.dart';
import 'identified.dart';

/// `FeedPostResponse`: a text post with the numbers under it.
class FeedPost implements Identified {
  const FeedPost({
    required this.id,
    required this.authorId,
    required this.authorName,
    required this.body,
    this.createdAt,
    this.likes = 0,
    this.comments = 0,
    this.likedByMe = false,
  });

  /// What a post shows as the author when the server has no name for them.
  static const String unknownAuthor = 'Участник';

  @override
  final int id;
  final int authorId;
  final String authorName;
  final String body;
  final DateTime? createdAt;
  final int likes;

  /// How many comments are under the post.
  final int comments;

  /// Whether the signed-in student has liked it.
  final bool likedByMe;

  factory FeedPost.fromJson(Map<String, dynamic> json) => FeedPost(
    id: (json['id'] as num?)?.toInt() ?? 0,
    authorId: (json['authorId'] as num?)?.toInt() ?? 0,
    authorName: nonBlank(json['authorName']) ?? unknownAuthor,
    body: json['body'] as String? ?? '',
    createdAt: parseInstant(json['createdAt']),
    likes: (json['likes'] as num?)?.toInt() ?? 0,
    comments: (json['comments'] as num?)?.toInt() ?? 0,
    likedByMe: json['likedByMe'] == true,
  );

  FeedPost copyWith({int? likes, int? comments, bool? likedByMe}) => FeedPost(
    id: id,
    authorId: authorId,
    authorName: authorName,
    body: body,
    createdAt: createdAt,
    likes: likes ?? this.likes,
    comments: comments ?? this.comments,
    likedByMe: likedByMe ?? this.likedByMe,
  );
}
