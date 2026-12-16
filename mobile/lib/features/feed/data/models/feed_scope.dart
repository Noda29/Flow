/// Whose posts the feed shows (`FeedScope` of the backend).
enum FeedScope {
  /// Everybody's posts: the campus feed.
  all('ALL', 'Все'),

  /// The posts of the authors the student follows, and their own.
  following('FOLLOWING', 'Подписки');

  const FeedScope(this.apiName, this.label);

  /// The value of the `scope` query parameter.
  final String apiName;

  /// The name on the switch above the feed.
  final String label;
}
