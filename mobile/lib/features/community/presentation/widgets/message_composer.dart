import 'package:material_ui/material_ui.dart';

import '../../../../core/api/api_exception.dart';
import '../../../../core/theme/app_colors.dart';

/// The field under a conversation and the send button. The text is cleared
/// only when the server has accepted the message: after a failure it is
/// still there, with the reason above the field, to be sent again.
class MessageComposer extends StatefulWidget {
  const MessageComposer({super.key, required this.onSend});

  static const Key fieldKey = Key('composer.field');
  static const Key sendKey = Key('composer.send');

  /// The most characters the server accepts in a message.
  static const int maxLength = 2000;

  /// Sends the trimmed text; throws when the message was not sent.
  final Future<void> Function(String text) onSend;

  @override
  State<MessageComposer> createState() => _MessageComposerState();
}

class _MessageComposerState extends State<MessageComposer> {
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
      // The student may have kept typing while the message was on its way.
      if (_controller.text.trim() == text) _controller.clear();
      setState(() => _sending = false);
    } catch (error) {
      if (!mounted) return;
      setState(() {
        _sending = false;
        _error = ApiException.messageOf(
          error,
          fallback: 'Не удалось отправить сообщение',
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
    return DecoratedBox(
      decoration: const BoxDecoration(
        color: AppColors.surface,
        border: Border(top: BorderSide(color: AppColors.border)),
      ),
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(12, 8, 8, 8),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              if (_error != null)
                Padding(
                  padding: const EdgeInsets.only(bottom: 6),
                  child: Semantics(
                    liveRegion: true,
                    child: Text(
                      _error!,
                      style: Theme.of(context).textTheme.bodySmall
                          ?.copyWith(color: AppColors.danger),
                    ),
                  ),
                ),
              Row(
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  Expanded(
                    child: TextField(
                      key: MessageComposer.fieldKey,
                      controller: _controller,
                      minLines: 1,
                      maxLines: 5,
                      maxLength: MessageComposer.maxLength,
                      keyboardType: TextInputType.multiline,
                      textCapitalization: TextCapitalization.sentences,
                      onChanged: (_) => setState(() => _error = null),
                      decoration: const InputDecoration(
                        hintText: 'Написать сообщение',
                        counterText: '',
                        isDense: true,
                      ),
                    ),
                  ),
                  const SizedBox(width: 4),
                  IconButton.filled(
                    key: MessageComposer.sendKey,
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
            ],
          ),
        ),
      ),
    );
  }
}
