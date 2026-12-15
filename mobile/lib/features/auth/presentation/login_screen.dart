import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/auth_state.dart';
import '../../../core/theme/app_colors.dart';
import '../../../core/widgets/flow_button.dart';
import '../../../core/widgets/flow_card.dart';
import '../../../core/widgets/flow_logo.dart';

/// docs/design/login.jpg — «С возвращением!».
///
/// On success the auth state becomes [Authenticated] and the router's redirect
/// opens the home screen; this widget does not navigate by itself.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});

  static const Key emailField = Key('login.email');
  static const Key passwordField = Key('login.password');
  static const Key submitButton = Key('login.submit');

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  static final RegExp _emailPattern = RegExp(r'^[^@\s]+@[^@\s]+$');

  final _formKey = GlobalKey<FormState>();
  final _email = TextEditingController();
  final _password = TextEditingController();

  bool _remember = true;
  bool _obscure = true;
  bool _submitting = false;
  String? _error;
  Map<String, String> _fieldErrors = const {};

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    FocusScope.of(context).unfocus();
    setState(() {
      _error = null;
      _fieldErrors = const {};
    });
    if (!(_formKey.currentState?.validate() ?? false)) return;

    setState(() => _submitting = true);
    try {
      await ref
          .read(authProvider.notifier)
          .login(
            email: _email.text.trim(),
            password: _password.text,
            rememberMe: _remember,
          );
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _error = e.isUnauthorized ? 'Неверный логин или пароль' : e.message;
        _fieldErrors = e.fieldErrors;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _error = 'Не удалось войти. Попробуйте ещё раз');
    } finally {
      if (mounted) setState(() => _submitting = false);
    }
  }

  String? _validateEmail(String? value) {
    final email = value?.trim() ?? '';
    if (email.isEmpty) return 'Введите email';
    if (!_emailPattern.hasMatch(email)) return 'Некорректный email';
    return null;
  }

  String? _validatePassword(String? value) =>
      (value ?? '').isEmpty ? 'Введите пароль' : null;

  void _showForgotPassword() {
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(
        content: Text('Пароль восстанавливает куратор или администратор'),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final auth = ref.watch(authProvider);
    final notice = auth is Unauthenticated ? auth.message : null;
    final error = _error ?? notice;

    return Scaffold(
      body: SafeArea(
        child: Center(
          child: SingleChildScrollView(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 440),
              child: FlowCard(
                padding: const EdgeInsets.all(24),
                child: Form(
                  key: _formKey,
                  child: AutofillGroup(
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.stretch,
                      children: [
                        const Align(
                          alignment: Alignment.centerLeft,
                          child: FlowLogo(),
                        ),
                        const SizedBox(height: 24),
                        Semantics(
                          header: true,
                          child: Text(
                            'С возвращением!',
                            style: text.headlineMedium,
                          ),
                        ),
                        const SizedBox(height: 12),
                        Text(
                          'Войдите в своё пространство, чтобы продолжить '
                          'обучение, работу с проектами и учебными материалами.',
                          style: text.bodyMedium?.copyWith(
                            color: AppColors.mutedForeground,
                          ),
                        ),
                        const SizedBox(height: 24),
                        TextFormField(
                          key: LoginScreen.emailField,
                          controller: _email,
                          enabled: !_submitting,
                          keyboardType: TextInputType.emailAddress,
                          textInputAction: TextInputAction.next,
                          autofillHints: const [
                            AutofillHints.username,
                            AutofillHints.email,
                          ],
                          autocorrect: false,
                          maxLength: 255,
                          decoration: InputDecoration(
                            hintText: 'Логин (email)',
                            prefixIcon: const Icon(Icons.mail_outline),
                            counterText: '',
                            errorText: _fieldErrors['email'],
                          ),
                          validator: _validateEmail,
                        ),
                        const SizedBox(height: 16),
                        TextFormField(
                          key: LoginScreen.passwordField,
                          controller: _password,
                          enabled: !_submitting,
                          obscureText: _obscure,
                          textInputAction: TextInputAction.done,
                          autofillHints: const [AutofillHints.password],
                          maxLength: 128,
                          onFieldSubmitted: (_) => _submit(),
                          decoration: InputDecoration(
                            hintText: 'Пароль',
                            prefixIcon: const Icon(Icons.lock_outline),
                            counterText: '',
                            errorText: _fieldErrors['password'],
                            suffixIcon: IconButton(
                              tooltip: _obscure
                                  ? 'Показать пароль'
                                  : 'Скрыть пароль',
                              icon: Icon(
                                _obscure
                                    ? Icons.visibility_outlined
                                    : Icons.visibility_off_outlined,
                              ),
                              onPressed: () =>
                                  setState(() => _obscure = !_obscure),
                            ),
                          ),
                          validator: _validatePassword,
                        ),
                        const SizedBox(height: 8),
                        // Wrap: on a narrow phone «Забыли пароль?» moves
                        // to the next line instead of overflowing.
                        Wrap(
                          alignment: WrapAlignment.spaceBetween,
                          crossAxisAlignment: WrapCrossAlignment.center,
                          children: [
                            InkWell(
                              borderRadius: AppRadii.controlRadius,
                              onTap: _submitting
                                  ? null
                                  : () =>
                                        setState(() => _remember = !_remember),
                              child: Padding(
                                padding: const EdgeInsets.only(right: 8),
                                child: Row(
                                  mainAxisSize: MainAxisSize.min,
                                  children: [
                                    Checkbox(
                                      value: _remember,
                                      onChanged: _submitting
                                          ? null
                                          : (v) => setState(
                                              () => _remember = v ?? true,
                                            ),
                                    ),
                                    Flexible(
                                      child: Text(
                                        'Запомнить меня',
                                        style: text.bodyMedium,
                                        overflow: TextOverflow.ellipsis,
                                      ),
                                    ),
                                  ],
                                ),
                              ),
                            ),
                            TextButton(
                              onPressed: _showForgotPassword,
                              child: const Text('Забыли пароль?'),
                            ),
                          ],
                        ),
                        if (error != null) ...[
                          const SizedBox(height: 8),
                          _ErrorBanner(message: error),
                        ],
                        const SizedBox(height: 16),
                        FlowButton(
                          key: LoginScreen.submitButton,
                          label: _submitting ? 'Входим…' : 'Войти в Flow',
                          trailingIcon: _submitting
                              ? null
                              : Icons.arrow_forward,
                          size: FlowButtonSize.lg,
                          loading: _submitting,
                          expand: true,
                          onPressed: _submit,
                        ),
                        const SizedBox(height: 24),
                        Row(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            const Icon(
                              Icons.headset_mic_outlined,
                              color: AppColors.primary,
                            ),
                            const SizedBox(width: 12),
                            Expanded(
                              child: Text.rich(
                                TextSpan(
                                  children: [
                                    TextSpan(
                                      text: 'Проблемы со входом?\n',
                                      style: text.titleSmall,
                                    ),
                                    TextSpan(
                                      text:
                                          'Свяжитесь с куратором или '
                                          'администрацией колледжа.',
                                      style: text.bodySmall,
                                    ),
                                  ],
                                ),
                              ),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

class _ErrorBanner extends StatelessWidget {
  const _ErrorBanner({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      liveRegion: true,
      child: DecoratedBox(
        decoration: const BoxDecoration(
          color: AppColors.dangerSoft,
          borderRadius: AppRadii.controlRadius,
        ),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 10),
          child: Text(
            message,
            style: Theme.of(context).textTheme.bodyMedium
                ?.copyWith(color: AppColors.danger),
          ),
        ),
      ),
    );
  }
}
