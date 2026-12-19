/// Student ID card helpers. The card shows a safe public number (FLOW-00012)
/// instead of a national ID (ИИН) and a decorative QR-like pattern drawn
/// without extra packages. The same algorithm is in the web
/// `frontend/src/lib/student-id.ts`, so both clients draw the same picture.
abstract final class StudentId {
  static const int codeSize = 21;
  static const int _finder = 7;
  static const int _mask = 0xFFFFFFFF;

  /// `FLOW-00012`: the user id padded to five digits.
  static String number(int userId) =>
      'FLOW-${(userId < 0 ? 0 : userId).toString().padLeft(5, '0')}';

  /// Academic year of [today]: September starts a new one (`2026/2027`).
  static String academicYear(DateTime today) {
    final start = today.month >= 9 ? today.year : today.year - 1;
    return '$start/${start + 1}';
  }

  /// 32-bit FNV-1a hash of the UTF-16 code units of [text].
  static int fnv1a(String text) {
    var h = 0x811c9dc5;
    for (final unit in text.codeUnits) {
      h ^= unit;
      h = (h * 0x01000193) & _mask;
    }
    return h;
  }

  /// 21×21 cells (true = dark) with three corner squares like a QR code.
  /// Other cells come from xorshift32 seeded by the hash of [seed]. It is not
  /// a scannable QR code.
  static List<List<bool>> pattern(String seed) {
    var x = fnv1a(seed);
    if (x == 0) x = 0x9e3779b9;
    const corners = [(0, 0), (0, codeSize - _finder), (codeSize - _finder, 0)];
    final grid = <List<bool>>[];
    for (var r = 0; r < codeSize; r++) {
      final row = <bool>[];
      for (var c = 0; c < codeSize; c++) {
        x = (x ^ (x << 13)) & _mask;
        x ^= x >> 17;
        x = (x ^ (x << 5)) & _mask;
        bool? cornerCell;
        for (final (r0, c0) in corners) {
          final nearCorner =
              r >= r0 - 1 &&
              r <= r0 + _finder &&
              c >= c0 - 1 &&
              c <= c0 + _finder;
          if (nearCorner) {
            final inside =
                r >= r0 && r < r0 + _finder && c >= c0 && c < c0 + _finder;
            cornerCell = inside && _finderCell(r - r0, c - c0);
            break;
          }
        }
        row.add(cornerCell ?? ((x >> 16) & 1) == 1);
      }
      grid.add(row);
    }
    return grid;
  }

  /// Rows as strings of `#` and `.`, used in tests to compare with the web.
  static List<String> rows(List<List<bool>> grid) => [
    for (final row in grid) row.map((d) => d ? '#' : '.').join(),
  ];

  static bool _finderCell(int r, int c) {
    final dr = (r - 3).abs();
    final dc = (c - 3).abs();
    // Dark outer ring, light inner ring, dark 3×3 centre.
    return (dr > dc ? dr : dc) != 2;
  }
}
