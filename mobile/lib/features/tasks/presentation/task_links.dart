/// A piece of a text: plain words or an `http(s)` link.
class TextPart {
  const TextPart(this.text, {this.uri});

  final String text;

  /// Set for a link: the address to open.
  final Uri? uri;

  bool get isLink => uri != null;
}

final RegExp _urlPattern = RegExp(r'https?://[^\s<>"]+', caseSensitive: false);

/// Closing marks glued to a link by a sentence: «см. https://a.b/c).»
const String _trailing = '.,;:!?)]}»\'"';

/// Only `http` and `https` with a host may be opened. `javascript:`,
/// `intent:`, `file:` and the like in a task text must never reach the system.
Uri? safeWebUri(String? raw) {
  if (raw == null) return null;
  final uri = Uri.tryParse(raw.trim());
  if (uri == null || !uri.hasAuthority || uri.host.isEmpty) return null;
  final scheme = uri.scheme.toLowerCase();
  return scheme == 'http' || scheme == 'https' ? uri : null;
}

/// Splits [text] into words and links, in order (concatenating the `text` of
/// the parts gives [text] back).
List<TextPart> splitLinks(String text) {
  final parts = <TextPart>[];
  var cursor = 0;
  for (final match in _urlPattern.allMatches(text)) {
    var end = match.end;
    while (end > match.start && _trailing.contains(text[end - 1])) {
      end--;
    }
    final uri = safeWebUri(text.substring(match.start, end));
    if (uri == null) continue;
    if (match.start > cursor) {
      parts.add(TextPart(text.substring(cursor, match.start)));
    }
    parts.add(TextPart(text.substring(match.start, end), uri: uri));
    cursor = end;
  }
  if (cursor < text.length) parts.add(TextPart(text.substring(cursor)));
  return parts;
}
