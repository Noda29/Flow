import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';
import '../../data/feed_api.dart';

/// The field under the comments of a post and the send button. The text is
/// cleared only when the server has accepted the comment: after a failure it
/// is still there, with the reason under the field, to be sent again.
class CommentComposer extends StatefulWidget {
  const CommentComposer({
    super.key,
    required this.postId,
    required this.onSend,
  });

  /// Keys of the field and of the button of the post [postId].
  static Key fieldKey(int postId) => Key('comments.$postId.field');
  static Key sendKey(int postId) => Key('comments.$postId.send');

  final int postId;

  /// Sends the trimmed text; throws when the comment was not saved.
  final Future<void> Function(String text) onSend;

  @override
  State<CommentComposer> createState() => _CommentComposerState();
}

class _CommentComposerState extends State<CommentComposer> {
  final TextEditingController _controller = TextEditingController();
  bool _sending = false;
  String? _error;

  bool get _canSend => !_sending && _controller.text.trim().isNotEmpty;

  Future<void> _send() async {
    final text = _controller.text.trim();
    if (text.isEmpty || _sending) return;
    setState(() {
      _sending = true;
      _error = null;
    });
    try {
      await widget.onSend(text);
      if (!mounted) return;
      // The student may have kept typing while the comment was on its way.
      if (_controller.text.trim() == text) _controller.clear();
      setState(() => _sending = false);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _sending = false;
        _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось отправить комментарий',
        );
      });
    }
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            Expanded(
              child: TextField(
                key: CommentComposer.fieldKey(widget.postId),
                controller: _controller,
                minLines: 1,
                maxLines: 4,
                maxLength: FeedApi.commentMaxLength,
                keyboardType: TextInputType.multiline,
                textCapitalization: TextCapitalization.sentences,
                onChanged: (_) => setState(() => _error = null),
                decoration: const InputDecoration(
                  hintText: 'Написать комментарий',
                  counterText: '',
                  isDense: true,
                ),
              ),
            ),
            const SizedBox(width: 4),
            IconButton.filled(
              key: CommentComposer.sendKey(widget.postId),
              tooltip: 'Отправить',
              onPressed: _canSend ? _send : null,
              icon: _sending
                  ? const SizedBox.square(
                      dimension: 18,
                      child: CircularProgressIndicator(strokeWidth: 2),
                    )
                  : const Icon(Icons.send),
            ),
          ],
        ),
        if (_error != null)
          Padding(
            padding: const EdgeInsets.only(top: 6),
            child: Semantics(
              liveRegion: true,
              child: Text(
                _error!,
                style: Theme.of(context).textTheme.bodySmall
                    ?.copyWith(color: AppColors.danger),
              ),
            ),
          ),
      ],
    );
  }
}
