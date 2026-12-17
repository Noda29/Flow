import 'feed_json.dart';

/// `AuthorResponse`: somebody the student may follow.
class RecommendedAuthor {
  const RecommendedAuthor({
    required this.id,
    required this.fullName,
    this.score = 0,
  });

  /// What a card shows when the server has no name for the author.
  static const String unknownName = 'Участник';

  final int id;
  final String fullName;

  /// Why the author is suggested (posts written, likes collected): the server
  /// sends the best first, so the app does not sort by it.
  final int score;

  factory RecommendedAuthor.fromJson(Map<String, dynamic> json) =>
      RecommendedAuthor(
        id: (json['id'] as num?)?.toInt() ?? 0,
        fullName: nonBlank(json['fullName']) ?? unknownName,
        score: (json['score'] as num?)?.toInt() ?? 0,
      );
}
