/// Something the server numbers: posts and comments. The paged lists use the
/// id to drop an item that arrives twice (a page shifts when somebody
/// publishes while the next one is being read).
abstract interface class Identified {
  int get id;
}
