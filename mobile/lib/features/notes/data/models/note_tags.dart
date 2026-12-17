/// Tag rules of a note, the same as the backend (`NoteTags`): trimmed,
/// lower-case, unique, at most 5 tags of at most 30 characters.
abstract final class NoteTags {
  static const int maxCount = 5;
  static const int maxLength = 30;

  static const String problem = 'Не больше 5 тегов, каждый до 30 символов';

  /// What the user typed into the «Теги» field, as the backend will store it:
  /// «Диплом, #Идеи, диплом» → `[диплом, идеи]`. Tags are split on commas, a
  /// leading `#` is dropped, blanks and repeats are skipped (the first stays).
  static List<String> parse(String text) {
    final tags = <String>[];
    for (final part in text.split(',')) {
      final tag = part
          .trim()
          .replaceFirst(RegExp(r'^#+'), '')
          .trim()
          .toLowerCase();
      if (tag.isNotEmpty && !tags.contains(tag)) tags.add(tag);
    }
    return tags;
  }

  /// Null when [tags] are fine, otherwise the text for the field.
  static String? problemWith(List<String> tags) =>
      tags.length > maxCount || tags.any((tag) => tag.length > maxLength)
      ? problem
      : null;
}
