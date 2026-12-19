/// What a student hands in with «Сдать на проверку» (`AdvanceRequest` on the
/// backend): an optional link to the work and an optional comment for the
/// teacher. Blank text counts as absent.
class Submission {
  const Submission({this.link, this.comment});

  static const int linkMaxLength = 500;
  static const int commentMaxLength = 1000;

  final String? link;
  final String? comment;

  bool get isEmpty => link == null && comment == null;

  /// Trims both fields and drops the empty ones.
  factory Submission.fromInput(String link, String comment) {
    final l = link.trim();
    final c = comment.trim();
    return Submission(
      link: l.isEmpty ? null : l,
      comment: c.isEmpty ? null : c,
    );
  }

  Map<String, dynamic> toJson() => {
    if (link != null) 'submissionLink': link,
    if (comment != null) 'submissionComment': comment,
  };
}

/// Only absolute http(s) addresses, the same rule as the backend: no
/// `javascript:`, `file:` and the like.
bool isWebLink(String value) {
  if (value.contains(RegExp(r'\s'))) return false;
  final uri = Uri.tryParse(value);
  return uri != null &&
      (uri.scheme == 'http' || uri.scheme == 'https') &&
      uri.host.isNotEmpty;
}
