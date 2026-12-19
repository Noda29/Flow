import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../data/models/student_id.dart';

/// Электронный студенческий билет: name, group, academic year and the public
/// number FLOW-00012. No ИИН or document numbers.
class StudentIdCard extends StatelessWidget {
  const StudentIdCard({
    super.key,
    required this.userId,
    required this.fullName,
    this.groupCode,
    this.today,
  });

  final int userId;
  final String fullName;
  final String? groupCode;

  /// Injected in tests; otherwise the current date.
  final DateTime? today;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final number = StudentId.number(userId);
    const onCard = AppColors.primaryForeground;
    final label = text.labelSmall?.copyWith(
      color: onCard.withValues(alpha: 0.8),
    );
    final value = text.titleSmall?.copyWith(color: onCard);

    Widget field(String name, String v, {TextStyle? style}) => Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      mainAxisSize: MainAxisSize.min,
      children: [
        Text(name, style: label),
        Text(
          v,
          style: style ?? value,
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
      ],
    );

    return Semantics(
      container: true,
      label: 'Студенческий билет',
      child: Container(
        padding: const EdgeInsets.all(20),
        decoration: const BoxDecoration(
          borderRadius: AppRadii.cardRadius,
          boxShadow: AppShadows.card,
          gradient: LinearGradient(
            begin: Alignment.topLeft,
            end: Alignment.bottomRight,
            colors: [AppColors.primary, AppColors.primaryGradientEnd],
          ),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Text('FLOW', style: text.titleLarge?.copyWith(color: onCard)),
                const Icon(Icons.auto_awesome, size: 16, color: onCard),
                const SizedBox(width: 12),
                // Flexible: on a 360 px phone with large text the label
                // wraps instead of pushing the row past the card edge.
                Expanded(
                  child: Text(
                    'СТУДЕНЧЕСКИЙ БИЛЕТ',
                    textAlign: TextAlign.right,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: text.labelSmall?.copyWith(
                      color: onCard,
                      letterSpacing: 0.8,
                    ),
                  ),
                ),
              ],
            ),
            const SizedBox(height: 16),
            Row(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      field(
                        'Студент',
                        fullName.isEmpty ? '—' : fullName,
                        style: text.titleMedium?.copyWith(color: onCard),
                      ),
                      const SizedBox(height: 8),
                      Wrap(
                        spacing: 20,
                        runSpacing: 8,
                        children: [
                          field('Группа', groupCode ?? '—'),
                          field(
                            'Учебный год',
                            StudentId.academicYear(today ?? DateTime.now()),
                          ),
                        ],
                      ),
                      const SizedBox(height: 8),
                      field(
                        'Номер билета',
                        number,
                        style: value?.copyWith(letterSpacing: 1.2),
                      ),
                    ],
                  ),
                ),
                const SizedBox(width: 12),
                StudentIdCode(seed: number),
              ],
            ),
          ],
        ),
      ),
    );
  }
}

/// Decorative code drawn from the number. Not scannable, so it is hidden from
/// screen readers.
class StudentIdCode extends StatelessWidget {
  const StudentIdCode({super.key, required this.seed, this.size = 88});

  final String seed;
  final double size;

  @override
  Widget build(BuildContext context) {
    return ExcludeSemantics(
      child: Container(
        width: size,
        height: size,
        padding: const EdgeInsets.all(6),
        decoration: const BoxDecoration(
          color: AppColors.surface,
          borderRadius: AppRadii.controlRadius,
        ),
        child: CustomPaint(painter: _CodePainter(StudentId.pattern(seed))),
      ),
    );
  }
}

class _CodePainter extends CustomPainter {
  _CodePainter(this.grid);

  final List<List<bool>> grid;

  @override
  void paint(Canvas canvas, Size size) {
    final cell = size.width / StudentId.codeSize;
    final paint = Paint()..color = AppColors.foreground;
    for (var r = 0; r < grid.length; r++) {
      for (var c = 0; c < grid[r].length; c++) {
        if (grid[r][c]) {
          canvas.drawRect(
            Rect.fromLTWH(c * cell, r * cell, cell + 0.2, cell + 0.2),
            paint,
          );
        }
      }
    }
  }

  @override
  bool shouldRepaint(_CodePainter old) => old.grid != grid;
}
