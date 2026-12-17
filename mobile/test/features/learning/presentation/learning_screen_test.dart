import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/learning/data/learning_api.dart';
import 'package:flow_mobile/features/learning/data/models/learning_models.dart';
import 'package:flow_mobile/features/learning/presentation/learning_screen.dart';
import 'package:flow_mobile/features/learning/presentation/tabs/payment_tab.dart';
import 'package:flow_mobile/features/learning/presentation/tabs/schedule_tab.dart';
import 'package:flow_mobile/features/learning/presentation/widgets/learning_widgets.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_learning_api.dart';

class _Student extends AuthNotifier {
  @override
  AuthState build() => const Authenticated(
    User(
      id: 1,
      email: 'begaim@flow.edu',
      fullName: 'Бегайым',
      role: UserRole.student,
    ),
  );
}

class _Teacher extends AuthNotifier {
  @override
  AuthState build() => const Authenticated(
    User(
      id: 9,
      email: 'aidar@flow.edu',
      fullName: 'Айдар Асакеев',
      role: UserRole.teacher,
    ),
  );
}

const _courses = [
  Course(
    id: 1,
    subjectName: 'Объектно-ориентированное программирование на Java и Kotlin',
    groupCode: 'D-23-2',
    teacherName: 'Айдар Асакеев',
  ),
  Course(id: 2, subjectName: 'Английский язык', groupCode: 'D-23-2'),
];

final _lessons = Schedule(
  lessons: [
    Lesson(
      id: 1,
      type: 'LECTURE',
      subjectName: 'Базы данных: нормальные формы и индексы',
      startsAt: DateTime(2026, 12, 17, 10),
      endsAt: DateTime(2026, 12, 17, 11, 30),
      roomCode: '209',
      groupCode: 'D-23-2',
      teacherName: 'Кылычбекова Гузель Асановна',
    ),
  ],
);

MyPayments _payments({double debt = 37000}) => MyPayments(
  balance: Balance(
    totalCharged: 48500,
    totalPaid: 48500 - debt,
    debt: debt,
    currency: 'KGS',
  ),
  entries: PageResponse(
    items: [
      PaymentEntry(
        id: 1,
        kind: 'CHARGE',
        amount: 45000,
        currency: 'KGS',
        description: 'Обучение за осенний семестр 2026 года',
        createdAt: DateTime(2026, 9, 1),
      ),
    ],
    page: 0,
    size: 20,
    total: 1,
  ),
);

void main() {
  late FakeLearningApi api;

  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);

  setUp(() => api = FakeLearningApi());

  /// Phone of 360×740 logical px: any overflow fails the test.
  Future<void> pump(
    WidgetTester tester,
    Widget home, {
    AuthNotifier Function() auth = _Student.new,
  }) async {
    tester.view.devicePixelRatio = 2;
    tester.view.physicalSize = const Size(720, 1480);
    addTearDown(tester.view.reset);
    final container = ProviderContainer.test(
      overrides: [
        learningApiProvider.overrideWithValue(api),
        authProvider.overrideWith(auth),
      ],
    );
    await tester.pumpWidget(
      UncontrolledProviderScope(
        container: container,
        child: MaterialApp(
          theme: AppTheme.light(useGoogleFonts: false),
          home: home,
        ),
      ),
    );
    await tester.pump();
  }

  Future<void> openTab(WidgetTester tester, String label) async {
    final tab = find.widgetWithText(Tab, label);
    // The tab bar is scrollable: at 360 px the later tabs start off-screen.
    await tester.ensureVisible(tab);
    await tester.pump(const Duration(milliseconds: 300));
    await tester.tap(tab);
    // The TabBarView slide is a finite animation; skeletons may pulse, so
    // pump a fixed time instead of pumpAndSettle.
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));
    // Providers resolve after the frame that built them, and tabs chain
    // loads (courses → grade / materials of the selected course), so each
    // link of the chain needs its own frame to render.
    for (var i = 0; i < 4; i++) {
      await tester.pump();
    }
  }

  testWidgets('should_show_payment_tab_only_when_user_is_student', (
    tester,
  ) async {
    api.scheduleResult = _lessons;
    await pump(tester, const LearningScreen());

    for (final label in ['Расписание', 'Предметы', 'Оценки', 'Материалы']) {
      expect(find.widgetWithText(Tab, label), findsOneWidget);
    }
    await tester.scrollUntilVisible(
      find.widgetWithText(Tab, 'Оплата'),
      100,
      scrollable: find
          .descendant(
            of: find.byType(TabBar),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    expect(find.widgetWithText(Tab, 'Оплата'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_hide_payment_tab_when_user_is_teacher', (tester) async {
    await pump(tester, const LearningScreen(), auth: _Teacher.new);

    expect(find.widgetWithText(Tab, 'Оплата'), findsNothing);
  });

  testWidgets('should_show_lessons_of_the_day_without_overflow_when_loaded', (
    tester,
  ) async {
    api.scheduleResult = _lessons;
    await pump(tester, const LearningScreen());

    expect(find.text('Расписание на сегодня'), findsOneWidget);
    expect(find.text('10:00 – 11:30'), findsOneWidget);
    expect(find.text('Лекция'), findsOneWidget);
    expect(find.text('Кылычбекова Гузель Асановна'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets(
    'should_request_week_and_move_by_seven_days_when_week_is_chosen',
    (tester) async {
      await pump(
        tester,
        Scaffold(body: ScheduleTab(today: DateTime(2026, 12, 17))),
      );

      expect(find.text('Занятий нет'), findsOneWidget);
      expect(api.scheduleCalls.last.date, DateTime(2026, 12, 17));
      expect(api.scheduleCalls.last.period, SchedulePeriod.day);

      await tester.tap(find.byKey(ScheduleTab.weekButton));
      await tester.pump();
      expect(find.text('Расписание на неделю'), findsOneWidget);
      expect(api.scheduleCalls.last.period, SchedulePeriod.week);

      await tester.tap(find.byKey(ScheduleTab.nextButton));
      await tester.pump();
      expect(api.scheduleCalls.last.date, DateTime(2026, 12, 24));
    },
  );

  testWidgets('should_show_error_and_retry_when_schedule_fails', (
    tester,
  ) async {
    api.scheduleResult = const ApiException(message: 'Сервер не отвечает');
    await pump(
      tester,
      Scaffold(body: ScheduleTab(today: DateTime(2026, 12, 17))),
    );

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.scheduleResult = _lessons;
    await tester.tap(find.text('Повторить'));
    await tester.pump();
    await tester.pump();

    expect(
      find.text('Базы данных: нормальные формы и индексы'),
      findsOneWidget,
    );
  });

  testWidgets('should_show_skeleton_when_courses_are_loading', (tester) async {
    api.coursesResult = Completer<List<Course>>();
    await pump(tester, const LearningScreen());
    await openTab(tester, 'Предметы');

    expect(find.byType(Skeleton), findsWidgets);
  });

  testWidgets('should_show_courses_with_teacher_when_subjects_tab_is_open', (
    tester,
  ) async {
    api.coursesResult = _courses;
    await pump(tester, const LearningScreen());
    await openTab(tester, 'Предметы');

    expect(
      find.text('Объектно-ориентированное программирование на Java и Kotlin'),
      findsOneWidget,
    );
    expect(find.text('Айдар Асакеев'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_show_own_percent_when_student_opens_grades', (
    tester,
  ) async {
    api
      ..coursesResult = _courses
      ..gradeResult = const StudentGrade(
        studentName: 'Бегайым',
        gradedWorks: 4,
        finalPercent: 91.4,
      );
    await pump(tester, const LearningScreen());
    await openTab(tester, 'Оценки');

    expect(find.text('91%'), findsNWidgets(2));
    expect(find.text('Оценено работ: 4'), findsNWidgets(2));
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_show_group_list_when_teacher_opens_grades', (
    tester,
  ) async {
    api
      ..coursesResult = [_courses.first]
      ..groupGradesResult = const [
        StudentGrade(studentName: 'Даудбек', gradedWorks: 0),
        StudentGrade(studentName: 'Эльдар', gradedWorks: 2, finalPercent: 55),
      ];
    await pump(tester, const LearningScreen(), auth: _Teacher.new);
    await openTab(tester, 'Оценки');

    expect(find.text('Даудбек'), findsOneWidget);
    expect(find.text('нет оценок'), findsOneWidget);
    expect(find.text('55%'), findsOneWidget);
  });

  testWidgets('should_show_empty_state_when_course_has_no_materials', (
    tester,
  ) async {
    api.coursesResult = _courses;
    await pump(tester, const LearningScreen());
    await openTab(tester, 'Материалы');

    // The chip row is a lazy horizontal list: the second chip is built only
    // after scrolling to it at 360 px.
    expect(find.byType(ChoiceChip), findsOneWidget);
    await tester.scrollUntilVisible(
      find.widgetWithText(ChoiceChip, 'Английский язык'),
      100,
      scrollable: find
          .descendant(
            of: find.byType(ListView),
            matching: find.byType(Scrollable),
          )
          .first,
    );
    expect(find.byType(ChoiceChip), findsNWidgets(2));
    expect(find.text('Материалов пока нет'), findsOneWidget);
  });

  testWidgets('should_show_links_and_files_when_course_has_materials', (
    tester,
  ) async {
    api
      ..coursesResult = _courses
      ..materialsResult = const [
        CourseMaterial(
          id: 1,
          title: 'Конспект лекции',
          kind: 'LINK',
          url: 'https://example.org/lecture-1',
        ),
        CourseMaterial(
          id: 2,
          title: 'Учебник',
          kind: 'FILE',
          url: 'https://example.org/book.pdf',
        ),
      ];
    await pump(tester, const LearningScreen());
    await openTab(tester, 'Материалы');

    expect(find.text('Ссылка'), findsOneWidget);
    expect(find.text('Файл'), findsOneWidget);
    expect(tester.takeException(), isNull);
  });

  testWidgets('should_show_balance_and_pay_part_of_debt_when_amount_is_valid', (
    tester,
  ) async {
    api.paymentsResult = _payments();
    await pump(tester, const Scaffold(body: PaymentTab()));

    expect(find.text('К оплате'), findsOneWidget);
    expect(find.text(formatMoney(37000)), findsWidgets);
    expect(find.text('Обучение за осенний семестр 2026 года'), findsOneWidget);
    expect(tester.takeException(), isNull);

    await tester.enterText(find.byKey(PayForm.amountField), '1500,5');
    await tester.pump();
    await tester.tap(find.byKey(PayForm.payButton));
    await tester.pump();
    await tester.pump();

    expect(api.payments, [1500.5]);
    expect(find.text('Оплата прошла'), findsOneWidget);
  });

  testWidgets('should_block_payment_when_amount_is_more_than_debt', (
    tester,
  ) async {
    api.paymentsResult = _payments(debt: 500);
    await pump(tester, const Scaffold(body: PaymentTab()));

    await tester.enterText(find.byKey(PayForm.amountField), '600');
    await tester.pump();
    await tester.tap(find.byKey(PayForm.payButton));
    await tester.pump();

    expect(api.payments, isEmpty);
  });

  testWidgets('should_hide_pay_form_when_there_is_no_debt', (tester) async {
    api.paymentsResult = _payments(debt: 0);
    await pump(tester, const Scaffold(body: PaymentTab()));

    expect(find.text('Долга нет'), findsOneWidget);
    expect(find.byType(PayForm), findsNothing);
  });
}
