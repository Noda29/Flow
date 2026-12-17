/// `ChatKind` of the backend: the chat of a study group or a personal one.
enum ChatKind {
  group,
  direct,

  /// A kind this app version does not know: shown like a group chat.
  unknown;

  static ChatKind parse(Object? value) => switch (value) {
    'GROUP' => group,
    'DIRECT' => direct,
    _ => unknown,
  };
}
