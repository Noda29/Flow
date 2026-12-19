/**
 * Student ID card helpers. The card shows a safe public number (FLOW-00012) instead of
 * a national ID (ИИН), and a decorative QR-like pattern drawn without extra packages.
 * The same algorithm lives in mobile/lib/features/profile/data/models/student_id.dart,
 * so web and mobile draw the same pattern for the same student.
 */

/** «FLOW-00012»: the user id padded to five digits. */
export function studentIdNumber(userId: number): string {
  return `FLOW-${String(Math.max(0, Math.trunc(userId))).padStart(5, '0')}`
}

/** Academic year the card is valid for: September starts a new one («2026/2027»). */
export function academicYear(today: Date): string {
  const start = today.getMonth() >= 8 ? today.getFullYear() : today.getFullYear() - 1
  return `${start}/${start + 1}`
}

export const CODE_SIZE = 21
const FINDER = 7

/** 32-bit FNV-1a hash of the UTF-16 code units of a string. */
export function fnv1a(text: string): number {
  let h = 0x811c9dc5
  for (let i = 0; i < text.length; i++) {
    h ^= text.charCodeAt(i)
    h = Math.imul(h, 0x01000193) >>> 0
  }
  return h >>> 0
}

function finderCell(r: number, c: number): boolean {
  const ring = Math.max(Math.abs(r - 3), Math.abs(c - 3))
  return ring !== 2 // dark outer ring, light inner ring, dark 3×3 centre
}

/**
 * 21×21 cells (true = dark) with three corner squares like a QR code. Cells outside the
 * corners come from an xorshift32 sequence seeded by the hash of [seed]: the same seed
 * always gives the same picture. It is not a scannable QR code.
 */
export function codePattern(seed: string): boolean[][] {
  let x = fnv1a(seed) || 0x9e3779b9
  const grid: boolean[][] = []
  for (let r = 0; r < CODE_SIZE; r++) {
    const row: boolean[] = []
    for (let c = 0; c < CODE_SIZE; c++) {
      x ^= x << 13
      x >>>= 0
      x ^= x >>> 17
      x ^= x << 5
      x >>>= 0
      const corner = [
        [0, 0],
        [0, CODE_SIZE - FINDER],
        [CODE_SIZE - FINDER, 0],
      ].find(([r0, c0]) => r >= r0 - 1 && r <= r0 + FINDER && c >= c0 - 1 && c <= c0 + FINDER)
      if (corner) {
        const [r0, c0] = corner
        const inside = r >= r0 && r < r0 + FINDER && c >= c0 && c < c0 + FINDER
        row.push(inside && finderCell(r - r0, c - c0))
      } else {
        row.push(((x >>> 16) & 1) === 1)
      }
    }
    grid.push(row)
  }
  return grid
}

/** Rows as strings of '#' and '.', handy in tests and for comparing with mobile. */
export function patternRows(grid: boolean[][]): string[] {
  return grid.map((row) => row.map((d) => (d ? '#' : '.')).join(''))
}
