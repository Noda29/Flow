import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/calendar_item.dart';
import 'models/event_input.dart';

/// «Календарь»: lessons, task deadlines and events. Contract:
/// frontend/src/api/generated/calendar/calendar.ts and backend
/// `app.flow.calendar.api.CalendarController`.
class CalendarApi {
  const CalendarApi(this._client);

  final ApiClient _client;

  /// The longest title the server takes.
  static const int titleMaxLength = 200;

  /// The longest description the server takes.
  static const int descriptionMaxLength = 1000;

  /// `GET /api/calendar?from&to`: what is on from the day [from] to the day
  /// [to], both included (the server takes up to 62 days), the earliest first.
  /// Only the date of the arguments counts.
  Future<List<CalendarItem>> items({
    required DateTime from,
    required DateTime to,
  }) async {
    final json = await _client.get(
      '/api/calendar',
      query: {'from': isoDate(from), 'to': isoDate(to)},
    );
    if (json is List) {
      return json
          .whereType<Map<String, dynamic>>()
          .map(CalendarItem.fromJson)
          .toList(growable: false);
    }
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  /// `POST /api/calendar/events` (201) with `scope: PERSONAL`: the id of the
  /// new event. The server refuses a blank title, a title over 200 characters,
  /// a description over 1000 and an end before the start.
  Future<int> createPersonalEvent(EventInput event) async {
    final json = await _client.post(
      '/api/calendar/events',
      body: {'scope': 'PERSONAL', ...event.toJson()},
    );
    final id = json is Map<String, dynamic> ? json['id'] : null;
    if (id is num) return id.toInt();
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  /// `PUT /api/calendar/events/{id}`: replaces the title, the description and
  /// the time. Only the owner may (others get 403); 404 when it is gone.
  Future<void> updateEvent(int eventId, EventInput event) async {
    await _client.put('/api/calendar/events/$eventId', body: event.toJson());
  }

  /// `DELETE /api/calendar/events/{id}` (204): only the owner may; 404 when
  /// it is gone.
  Future<void> deleteEvent(int eventId) async {
    await _client.delete('/api/calendar/events/$eventId');
  }

  /// The day as `2026-12-16`, the way the server wants `from` and `to`.
  static String isoDate(DateTime day) {
    final month = day.month.toString().padLeft(2, '0');
    final date = day.day.toString().padLeft(2, '0');
    return '${day.year.toString().padLeft(4, '0')}-$month-$date';
  }
}

final calendarApiProvider = Provider<CalendarApi>(
  (ref) => CalendarApi(ref.watch(apiClientProvider)),
);
