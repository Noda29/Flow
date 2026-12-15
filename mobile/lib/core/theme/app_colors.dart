import 'package:material_ui/material_ui.dart';

/// FLOW design tokens, one-to-one with docs/design/design-system.md
/// (and `@theme` in frontend/src/index.css). Do not invent new colors in features.
abstract final class AppColors {
  // Violet accent: buttons, active navigation item, links, charts.
  static const Color primary = Color(0xFF6C63F6);
  static const Color primaryHover = Color(0xFF5A50EC);
  static const Color primarySoft = Color(0xFFE9E7FE);
  static const Color primaryForeground = Color(0xFFFFFFFF);

  /// Second stop of the primary button gradient (`to-[#8b84ff]`).
  static const Color primaryGradientEnd = Color(0xFF8B84FF);

  // Neutrals.
  static const Color background = Color(0xFFF3F2FB);
  static const Color surface = Color(0xFFFFFFFF);
  static const Color surfaceMuted = Color(0xFFF7F6FD);
  static const Color foreground = Color(0xFF16151D);
  static const Color mutedForeground = Color(0xFF6E6C80);
  static const Color border = Color(0xFFE4E2F4);
  static const Color input = Color(0xFFCFCBF7);

  // Accents seen on the mockups.
  static const Color accentOrange = Color(0xFFFF9A5C);
  static const Color accentGreen = Color(0xFF5CCF8A);
  static const Color accentBlue = Color(0xFF5AA7F5);
  static const Color accentPink = Color(0xFFC63FD4);

  // Semantic.
  static const Color success = Color(0xFF22A55B);
  static const Color successSoft = Color(0xFFDFF5E7);
  static const Color danger = Color(0xFFE5484D);
  static const Color dangerSoft = Color(0xFFFDE4E4);
  static const Color warningSoft = Color(0xFFFFF0D9);

  /// Two soft violet radial gradients behind every screen (`body` in index.css).
  static const Color gradientTop = Color(0x59AAA0FF); // rgb(170 160 255 / .35)
  static const Color gradientBottom = Color(
    0x59C8C3FF,
  ); // rgb(200 195 255 / .35)

  /// Translucent white of cards (`bg-surface/80`, border `white/70`).
  static const Color cardFill = Color(0xCCFFFFFF);
  static const Color cardBorder = Color(0xB3FFFFFF);
}

/// Corner radii: `rounded-card` and `rounded-control`.
abstract final class AppRadii {
  static const double card = 20;
  static const double control = 12;

  static const BorderRadius cardRadius = BorderRadius.all(
    Radius.circular(card),
  );
  static const BorderRadius controlRadius = BorderRadius.all(
    Radius.circular(control),
  );
}

/// `shadow-card`: 0 8px 30px -12px rgb(76 66 200 / .18).
abstract final class AppShadows {
  static const List<BoxShadow> card = [
    BoxShadow(
      color: Color(0x2E4C42C8),
      offset: Offset(0, 8),
      blurRadius: 30,
      spreadRadius: -12,
    ),
  ];
}

/// Badge tones from design-system.md (`Badge` violet / orange / green / red / gray).
enum FlowTone {
  violet(AppColors.primarySoft, AppColors.primary),
  orange(AppColors.warningSoft, AppColors.accentOrange),
  green(AppColors.successSoft, AppColors.success),
  red(AppColors.dangerSoft, AppColors.danger),
  gray(AppColors.surfaceMuted, AppColors.mutedForeground);

  const FlowTone(this.background, this.foreground);

  final Color background;
  final Color foreground;
}

/// Labels and colors of domain entities (design-system.md, section 2).
/// Screens use these instead of writing their own `switch` over statuses.
abstract final class EntityStyles {
  /// `TaskStatus`: TODO / IN_PROGRESS / SUBMITTED / DONE.
  static const Map<String, ({String label, FlowTone tone})> taskStatus = {
    'TODO': (label: 'Не начато', tone: FlowTone.gray),
    'IN_PROGRESS': (label: 'В процессе', tone: FlowTone.violet),
    'SUBMITTED': (label: 'На проверке', tone: FlowTone.orange),
    'DONE': (label: 'Готово', tone: FlowTone.green),
  };

  /// Lesson type: LECTURE / PRACTICE / LAB_WORK / EXAM.
  static const Map<String, ({String label, FlowTone tone, Color color})>
  lessonType = {
    'LECTURE': (
      label: 'Лекция',
      tone: FlowTone.violet,
      color: AppColors.primary,
    ),
    'PRACTICE': (
      label: 'Практика',
      tone: FlowTone.orange,
      color: AppColors.accentOrange,
    ),
    'LAB_WORK': (
      label: 'Лабораторная',
      tone: FlowTone.green,
      color: AppColors.accentGreen,
    ),
    'EXAM': (label: 'Экзамен', tone: FlowTone.red, color: AppColors.danger),
  };

  /// Calendar item (`itemType`, `subtype` of v_calendar_items):
  /// lesson → violet, task deadline → red, college event → green.
  static FlowTone calendarItemTone(String? itemType, String? subtype) {
    if (itemType == 'TASK_DEADLINE') return FlowTone.red;
    if (itemType == 'EVENT' && subtype == 'COLLEGE') return FlowTone.green;
    return FlowTone.violet;
  }

  static ({String label, FlowTone tone}) taskStatusOf(String? status) =>
      taskStatus[status] ?? (label: status ?? '—', tone: FlowTone.gray);

  static ({String label, FlowTone tone, Color color}) lessonTypeOf(
    String? type,
  ) =>
      lessonType[type] ??
      (
        label: type ?? '—',
        tone: FlowTone.gray,
        color: AppColors.mutedForeground,
      );

  /// Deadline badge: overdue → red, less than 3 days → orange, else green.
  static FlowTone deadlineTone(DateTime? deadline, {DateTime? now}) {
    if (deadline == null) return FlowTone.gray;
    final left = deadline.difference(now ?? DateTime.now());
    if (left.isNegative) return FlowTone.red;
    if (left < const Duration(hours: 72)) return FlowTone.orange;
    return FlowTone.green;
  }

  /// Final grade in percent: ≥ 85 → success, ≥ 60 → primary, else danger.
  static Color gradeColor(num percent) {
    if (percent >= 85) return AppColors.success;
    if (percent >= 60) return AppColors.primary;
    return AppColors.danger;
  }
}
