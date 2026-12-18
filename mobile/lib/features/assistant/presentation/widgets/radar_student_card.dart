import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/router/app_routes.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/assistant_providers.dart';
import '../../data/models/risk_radar.dart';
import 'reason_chips.dart';

/// Badge tone of a radar status (web `RADAR_STATUSES`).
FlowTone radarTone(RadarStatus status) => switch (status) {
  RadarStatus.critical => FlowTone.red,
  RadarStatus.attention => FlowTone.orange,
  RadarStatus.ok => FlowTone.green,
};

/// Attendance tone, same thresholds as the web `attendanceTone`.
FlowTone attendanceTone(int? percent) {
  if (percent == null) return FlowTone.gray;
  if (percent >= 80) return FlowTone.green;
  if (percent >= 60) return FlowTone.orange;
  return FlowTone.red;
}

final NumberFormat _money = NumberFormat('#,##0.##', 'ru');

/// `30 000 KGS`.
String formatDebt(double amount, String currency) =>
    '${_money.format(amount)} $currency';

/// One student of the radar: status, ML risk, attendance, debt, factors and
/// «Написать в чат».
class RadarStudentCard extends ConsumerWidget {
  const RadarStudentCard(this.student, {super.key});

  final RadarStudent student;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    final openingId = ref.watch(directChatProvider);
    final opening = openingId == student.studentId;
    final openingOther = openingId != null && !opening;
    final canOpen = student.studentId > 0 && !openingOther;
    final subtitle = [
      if (student.groupCode != null) student.groupCode!,
      if (student.email.isNotEmpty) student.email,
    ].join(' · ');

    return FlowCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      student.fullName,
                      style: text.titleSmall,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                    if (subtitle.isNotEmpty)
                      Text(
                        subtitle,
                        style: text.bodySmall?.copyWith(
                          color: AppColors.mutedForeground,
                        ),
                        maxLines: 1,
                        overflow: TextOverflow.ellipsis,
                      ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              FlowBadge(
                label: student.status.label,
                tone: radarTone(student.status),
              ),
            ],
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: _Metric(
                  label: 'ML-риск',
                  child: Text(
                    '${student.riskPercent}%',
                    style: text.titleSmall,
                  ),
                ),
              ),
              Expanded(
                child: _Metric(
                  label: 'Посещаемость',
                  child: FlowBadge(
                    label: student.attendancePercent == null
                        ? '—'
                        : '${student.attendancePercent}%',
                    tone: attendanceTone(student.attendancePercent),
                  ),
                ),
              ),
              Expanded(
                child: _Metric(
                  label: 'Долг',
                  child: Text(
                    student.hasDebt
                        ? formatDebt(student.tuitionDebt, student.currency)
                        : 'Нет',
                    style: text.titleSmall?.copyWith(
                      color: student.hasDebt ? AppColors.danger : null,
                    ),
                    maxLines: 1,
                    overflow: TextOverflow.ellipsis,
                  ),
                ),
              ),
            ],
          ),
          if (student.factors.isNotEmpty) ...[
            const SizedBox(height: 12),
            ReasonChips(student.factors, label: 'Факторы'),
          ],
          const SizedBox(height: 12),
          Align(
            alignment: Alignment.centerLeft,
            child: FlowButton(
              label: 'Написать в чат',
              icon: Icons.chat_bubble_outline,
              variant: FlowButtonVariant.soft,
              size: FlowButtonSize.sm,
              loading: opening,
              onPressed: canOpen ? () => _openChat(context, ref) : null,
            ),
          ),
        ],
      ),
    );
  }

  /// Creates (or finds) the direct chat, then opens «Сообщество», where it is
  /// in the list. The community screen belongs to another feature, so its
  /// conversation is not opened from here.
  Future<void> _openChat(BuildContext context, WidgetRef ref) async {
    final messenger = ScaffoldMessenger.maybeOf(context);
    try {
      final chatId = await ref
          .read(directChatProvider.notifier)
          .open(student.studentId);
      if (chatId != null && context.mounted) {
        await context.push(AppRoutes.community);
      }
    } on ApiException catch (e) {
      if (context.mounted) {
        messenger?.showSnackBar(SnackBar(content: Text(e.message)));
      }
    }
  }
}

class _Metric extends StatelessWidget {
  const _Metric({required this.label, required this.child});

  final String label;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(
          label,
          style: Theme.of(context).textTheme.labelSmall
              ?.copyWith(color: AppColors.mutedForeground),
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
        ),
        const SizedBox(height: 4),
        child,
      ],
    );
  }
}
