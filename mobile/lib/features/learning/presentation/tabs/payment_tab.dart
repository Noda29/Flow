import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/learning_providers.dart';
import '../../data/learning_api.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// «Оплата» (students only): balance, pay form while there is a debt, and the
/// journal of charges and payments. The payment is a study one: no money
/// moves, the server only adds an entry.
class PaymentTab extends ConsumerWidget {
  const PaymentTab({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    return AsyncStateView<MyPayments>(
      value: ref.watch(myPaymentsProvider),
      onRetry: () => ref.invalidate(myPaymentsProvider),
      data: (p) => RefreshIndicator(
        onRefresh: () async {
          ref.invalidate(myPaymentsProvider);
          try {
            await ref.read(myPaymentsProvider.future);
          } catch (_) {
            // AsyncStateView shows the error.
          }
        },
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 24),
          children: [
            _BalanceCards(balance: p.balance),
            if (p.balance.debt > 0) ...[
              const SizedBox(height: 16),
              // Keyed by the debt: after a payment the form starts over with
              // the new amount.
              PayForm(key: ValueKey(p.balance.debt), balance: p.balance),
            ],
            const SizedBox(height: 20),
            Text('Журнал', style: text.titleMedium),
            const SizedBox(height: 8),
            if (p.entries.isEmpty)
              // Not EmptyView: it centers itself in a scroll view and needs a
              // bounded height, which a ListView child does not have.
              Padding(
                padding: const EdgeInsets.symmetric(vertical: 16),
                child: Text(
                  'Начислений пока нет',
                  style: text.bodyMedium,
                  textAlign: TextAlign.center,
                ),
              )
            else
              for (final e in p.entries.items) ...[
                _EntryRow(entry: e),
                const SizedBox(height: 8),
              ],
            const SizedBox(height: 8),
            Text(
              'Оплата учебная: деньги не списываются, '
              'запись только появляется в журнале.',
              style: text.bodySmall,
            ),
          ],
        ),
      ),
    );
  }
}

class _BalanceCards extends StatelessWidget {
  const _BalanceCards({required this.balance});

  final Balance balance;

  @override
  Widget build(BuildContext context) {
    final hasDebt = balance.debt > 0;
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: [
        _BalanceCard(
          label: 'Начислено',
          value: formatMoney(balance.totalCharged, balance.currency),
          background: AppColors.surfaceMuted,
          foreground: AppColors.foreground,
        ),
        _BalanceCard(
          label: 'Оплачено',
          value: formatMoney(balance.totalPaid, balance.currency),
          background: AppColors.successSoft,
          foreground: AppColors.success,
        ),
        _BalanceCard(
          label: hasDebt ? 'К оплате' : 'Долга нет',
          value: formatMoney(balance.debt, balance.currency),
          background: hasDebt ? AppColors.dangerSoft : AppColors.successSoft,
          foreground: hasDebt ? AppColors.danger : AppColors.success,
        ),
      ],
    );
  }
}

class _BalanceCard extends StatelessWidget {
  const _BalanceCard({
    required this.label,
    required this.value,
    required this.background,
    required this.foreground,
  });

  final String label;
  final String value;
  final Color background;
  final Color foreground;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    // Two cards per row on a 360 px phone, the third below.
    return LayoutBuilder(
      builder: (context, constraints) => SizedBox(
        width: (constraints.maxWidth - 8) / 2,
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: background,
            borderRadius: AppRadii.cardRadius,
          ),
          child: Padding(
            padding: const EdgeInsets.all(12),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(label, style: text.bodySmall?.copyWith(color: foreground)),
                const SizedBox(height: 4),
                FittedBox(
                  fit: BoxFit.scaleDown,
                  alignment: Alignment.centerLeft,
                  child: Text(
                    value,
                    style: text.titleMedium?.copyWith(color: foreground),
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

/// Amount (prefilled with the debt, comma or dot) and «Оплатить».
/// Partial payments are allowed, more than the debt is not.
class PayForm extends ConsumerStatefulWidget {
  const PayForm({super.key, required this.balance});

  final Balance balance;

  static const Key amountField = Key('learning.payment.amount');
  static const Key payButton = Key('learning.payment.pay');

  @override
  ConsumerState<PayForm> createState() => _PayFormState();
}

class _PayFormState extends ConsumerState<PayForm> {
  late final TextEditingController _amount = TextEditingController(
    text: NumberFormat('0.##', 'en').format(widget.balance.debt),
  );
  bool _sending = false;
  String? _error;

  @override
  void dispose() {
    _amount.dispose();
    super.dispose();
  }

  double? get _value => double.tryParse(
    _amount.text.trim().replaceAll(' ', '').replaceAll(',', '.'),
  );

  bool get _valid {
    final v = _value;
    return v != null && v > 0 && v <= widget.balance.debt;
  }

  Future<void> _pay() async {
    final value = _value;
    if (value == null || !_valid || _sending) return;
    final messenger = ScaffoldMessenger.of(context);
    setState(() {
      _sending = true;
      _error = null;
    });
    try {
      await ref.read(learningApiProvider).pay(value);
      if (!mounted) return;
      messenger.showSnackBar(const SnackBar(content: Text('Оплата прошла')));
      ref.invalidate(myPaymentsProvider);
    } catch (e) {
      if (!mounted) return;
      setState(
        () => _error = ApiException.messageOf(
          e,
          fallback: 'Не удалось провести оплату',
        ),
      );
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final b = widget.balance;
    return DecoratedBox(
      decoration: const BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadii.cardRadius,
      ),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text('Оплатить', style: text.titleMedium),
            const SizedBox(height: 8),
            TextField(
              key: PayForm.amountField,
              controller: _amount,
              keyboardType: const TextInputType.numberWithOptions(
                decimal: true,
              ),
              onChanged: (_) => setState(() {}),
              decoration: InputDecoration(
                labelText: 'Сумма',
                suffixText: currencyLabel(b.currency),
                errorText: _error,
              ),
            ),
            const SizedBox(height: 4),
            Text(
              'Можно частично, не больше ${formatMoney(b.debt, b.currency)}',
              style: text.bodySmall,
            ),
            const SizedBox(height: 12),
            FlowButton(
              key: PayForm.payButton,
              label: 'Оплатить',
              expand: true,
              loading: _sending,
              onPressed: _valid ? _pay : null,
            ),
          ],
        ),
      ),
    );
  }
}

class _EntryRow extends StatelessWidget {
  const _EntryRow({required this.entry});

  final PaymentEntry entry;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final color = entry.isPayment ? AppColors.success : AppColors.primary;
    return LearningTile(
      child: Row(
        children: [
          Icon(
            entry.isPayment ? Icons.check_circle_outline : Icons.receipt_long,
            color: color,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  entry.description ??
                      (entry.isPayment ? 'Оплата' : 'Начисление'),
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                if (entry.createdAt != null)
                  Text(formatDayMonth(entry.createdAt), style: text.bodySmall),
              ],
            ),
          ),
          const SizedBox(width: 8),
          Text(
            formatMoney(entry.amount, entry.currency),
            style: text.titleSmall?.copyWith(color: color),
          ),
        ],
      ),
    );
  }
}
