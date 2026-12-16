import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/feed_providers.dart';
import '../../data/feed_api.dart';

/// Opens the «Новый пост» form. True when a post was published.
Future<bool> showPostComposerSheet(BuildContext context) async {
  final published = await showModalBottomSheet<bool>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    backgroundColor: AppColors.surface,
    shape: const RoundedRectangleBorder(
      borderRadius: BorderRadius.vertical(top: Radius.circular(AppRadii.card)),
    ),
    builder: (_) => const PostComposerSheet(),
  );
  return published ?? false;
}

/// A field for the text of the post. On success the sheet closes (with
/// `true`) and the feed starts again from the newest post.
class PostComposerSheet extends ConsumerStatefulWidget {
  const PostComposerSheet({super.key});

  static const Key bodyField = Key('composePost.body');
  static const Key submitButton = Key('composePost.submit');

  @override
  ConsumerState<PostComposerSheet> createState() => _PostComposerSheetState();
}

class _PostComposerSheetState extends ConsumerState<PostComposerSheet> {
  final GlobalKey<FormState> _formKey = GlobalKey<FormState>();
  final TextEditingController _body = TextEditingController();
  bool _submitting = false;
  String? _error;
  String? _bodyError;

  @override
  void dispose() {
    _body.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!(_formKey.currentState?.validate() ?? false)) return;
    final navigator = Navigator.of(context);
    setState(() {
      _submitting = true;
      _error = null;
      _bodyError = null;
    });
    try {
      await ref.read(feedActionsProvider).publish(_body.text.trim());
      navigator.pop(true);
    } on ApiException catch (error) {
      if (!mounted) return;
      // An error of the text goes under the field; anything else goes into
      // one line above the buttons.
      final underField = error.fieldErrors.keys.every((key) => key == 'body');
      setState(() {
        _submitting = false;
        _bodyError = error.fieldErrors['body'];
        _error = error.fieldErrors.isNotEmpty && underField
            ? null
            : error.message;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _submitting = false;
        _error = 'Не удалось опубликовать пост';
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: EdgeInsets.only(bottom: MediaQuery.viewInsetsOf(context).bottom),
      child: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(16, 20, 16, 16),
        child: Form(
          key: _formKey,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            mainAxisSize: MainAxisSize.min,
            children: [
              Text('Новый пост', style: text.titleLarge),
              const SizedBox(height: 16),
              TextFormField(
                key: PostComposerSheet.bodyField,
                controller: _body,
                enabled: !_submitting,
                autofocus: true,
                minLines: 4,
                maxLines: 10,
                maxLength: FeedApi.postMaxLength,
                keyboardType: TextInputType.multiline,
                textCapitalization: TextCapitalization.sentences,
                decoration: InputDecoration(
                  hintText: 'Поделитесь новостью, проектом или идеей…',
                  errorText: _bodyError,
                ),
                onChanged: (_) {
                  if (_bodyError != null) setState(() => _bodyError = null);
                },
                validator: (value) => (value ?? '').trim().isEmpty
                    ? 'Напишите текст поста'
                    : null,
              ),
              if (_error != null) ...[
                const SizedBox(height: 8),
                Semantics(
                  liveRegion: true,
                  child: Text(
                    _error!,
                    style: text.bodySmall?.copyWith(color: AppColors.danger),
                  ),
                ),
              ],
              const SizedBox(height: 16),
              Row(
                children: [
                  Expanded(
                    child: FlowButton(
                      key: PostComposerSheet.submitButton,
                      label: 'Опубликовать',
                      loading: _submitting,
                      expand: true,
                      onPressed: _submit,
                    ),
                  ),
                  const SizedBox(width: 8),
                  FlowButton(
                    label: 'Отмена',
                    variant: FlowButtonVariant.ghost,
                    onPressed: _submitting
                        ? null
                        : () => Navigator.of(context).pop(false),
                  ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
