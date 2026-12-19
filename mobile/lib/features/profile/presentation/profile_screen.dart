import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/user.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_button.dart';
import '../../../core/widgets/flow_card.dart';
import '../application/profile_providers.dart';
import '../data/models/profile.dart';
import 'widgets/student_id_card.dart';

/// «Профиль» (web «Личная карточка»): name, role, e-mail, the student ID card
/// and group of a student, and «Выйти» with a confirmation.
class ProfileScreen extends ConsumerWidget {
  const ProfileScreen({super.key});

  static const Key logoutButton = Key('profile.logout');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Scaffold(
      appBar: AppBar(title: const Text('Профиль')),
      body: AsyncStateView<Profile>(
        value: ref.watch(profileProvider),
        onRetry: () => ref.invalidate(profileProvider),
        loading: const LoadingView(rows: 3, rowHeight: 72),
        data: (p) => ListView(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: [
            _Header(profile: p),
            const SizedBox(height: 16),
            if (p.role == UserRole.student) ...[
              StudentIdCard(
                userId: p.id,
                fullName: p.fullName,
                groupCode: p.groupCode,
              ),
              const SizedBox(height: 16),
            ],
            _Field(label: 'ФИО', value: p.fullName),
            _Field(label: 'Email', value: p.email),
            _Field(label: 'Роль', value: p.role.label),
            if (p.role == UserRole.student)
              _Field(label: 'Группа', value: p.groupCode ?? '—'),
            const SizedBox(height: 16),
            FlowButton(
              key: logoutButton,
              label: 'Выйти',
              icon: Icons.logout,
              variant: FlowButtonVariant.outline,
              expand: true,
              onPressed: () => _confirmLogout(context, ref),
            ),
          ],
        ),
      ),
    );
  }

  static Future<void> _confirmLogout(BuildContext context, WidgetRef ref) async {
    final yes = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Выйти из аккаунта?'),
        content: const Text('Чтобы вернуться, нужно будет снова ввести пароль.'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('Отмена'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: const Text('Выйти'),
          ),
        ],
      ),
    );
    // The router sends a signed-out user to /login.
    if (yes ?? false) await ref.read(authProvider.notifier).logout();
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.profile});

  final Profile profile;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return FlowCard(
      child: Row(
        children: [
          CircleAvatar(
            radius: 32,
            backgroundColor: AppColors.primarySoft,
            foregroundColor: AppColors.primary,
            child: Text(profile.initial, style: text.headlineSmall),
          ),
          const SizedBox(width: 16),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  profile.fullName,
                  style: text.titleLarge,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
                Text(profile.role.label, style: text.bodySmall),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _Field extends StatelessWidget {
  const _Field({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 8),
      child: FlowCard(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(label, style: text.bodySmall),
            const SizedBox(height: 4),
            Text(value.isEmpty ? '—' : value, style: text.bodyLarge),
          ],
        ),
      ),
    );
  }
}
