import { defineMessages } from '../types'

/** Shared components: states, layout, logo, 404, «Скоро», date and status labels. */
export const common = defineMessages({
  ru: {
    'app.title': 'FLOW — знания в движении',
    'app.tagline': 'знания в движении',

    'state.loading': 'Загрузка',
    'state.loadError': 'Не удалось загрузить данные',
    'state.retry': 'Повторить',
    'state.empty': 'Здесь пока пусто',
    'state.serverDown': 'Сервер недоступен',
    'state.genericError': 'Что-то пошло не так',

    'action.cancel': 'Отмена',
    'action.save': 'Сохранить',
    'action.saving': 'Сохраняем…',
    'action.delete': 'Удалить',
    'action.edit': 'Изменить',
    'action.create': 'Создать',
    'action.add': 'Добавить',
    'action.close': 'Закрыть',
    'action.back': 'Назад',
    'action.send': 'Отправить',
    'action.search': 'Поиск',
    'action.download': 'Скачать',
    'action.open': 'Открыть',
    'action.prev': 'Назад',
    'action.next': 'Вперёд',
    'action.showMore': 'Показать ещё',

    'layout.menu': 'Меню',
    'layout.closeMenu': 'Закрыть меню',

    'notifications.title': 'Уведомления',
    'notifications.button': 'Уведомления: {n}',
    'notifications.readAll': 'Прочитать все',
    'notifications.empty': 'Уведомлений нет',
    'notifications.new': 'Новое',

    'lang.choose': 'Выберите язык',

    'notFound.title': 'Страница не найдена',
    'notFound.before': 'Адреса',
    'notFound.after': 'в FLOW нет. Возможно, ссылка устарела или в ней опечатка.',
    'notFound.home': 'На главную',

    'soon.title': 'Скоро',
    'soon.text': 'Этот раздел появится в одной из ближайших версий FLOW.',
    'soon.portfolio': 'Портфолио',

    'ics.export': 'Экспорт в календарь (.ics)',
    'ics.preparing': 'Готовим файл…',
    'ics.error': 'Не удалось скачать файл календаря',

    'overdue': 'Просрочено',
    'lesson.room': 'Аудитория {room}',
    'lesson.teacher': 'Преподаватель',

    'weekday.mon': 'Пн',
    'weekday.tue': 'Вт',
    'weekday.wed': 'Ср',
    'weekday.thu': 'Чт',
    'weekday.fri': 'Пт',
    'weekday.sat': 'Сб',
    'weekday.sun': 'Вс',

    'lessonType.LECTURE': 'Лекция',
    'lessonType.PRACTICE': 'Практика',
    'lessonType.LAB_WORK': 'Лабораторная',
    'lessonType.EXAM': 'Экзамен',

    'taskStatus.TODO': 'Не начато',
    'taskStatus.IN_PROGRESS': 'В процессе',
    'taskStatus.SUBMITTED': 'На проверке',
    'taskStatus.DONE': 'Готово',

    'attendance.PRESENT': 'Присутствовал',
    'attendance.LATE': 'Опоздал',
    'attendance.EXCUSED': 'Уважительная',
    'attendance.ABSENT': 'Отсутствовал',

    'eventType.PERSONAL': 'Личная задача',
    'eventType.TEACHER': 'От преподавателя',
    'eventType.GROUP': 'Групповая задача',
    'eventType.COLLEGE': 'Событие колледжа',

    'currency.KGS': 'сом',
  },
  en: {
    'app.title': 'FLOW — knowledge in motion',
    'app.tagline': 'knowledge in motion',

    'state.loading': 'Loading',
    'state.loadError': 'Could not load the data',
    'state.retry': 'Retry',
    'state.empty': 'Nothing here yet',
    'state.serverDown': 'The server is unavailable',
    'state.genericError': 'Something went wrong',

    'action.cancel': 'Cancel',
    'action.save': 'Save',
    'action.saving': 'Saving…',
    'action.delete': 'Delete',
    'action.edit': 'Edit',
    'action.create': 'Create',
    'action.add': 'Add',
    'action.close': 'Close',
    'action.back': 'Back',
    'action.send': 'Send',
    'action.search': 'Search',
    'action.download': 'Download',
    'action.open': 'Open',
    'action.prev': 'Previous',
    'action.next': 'Next',
    'action.showMore': 'Show more',

    'layout.menu': 'Menu',
    'layout.closeMenu': 'Close menu',

    'notifications.title': 'Notifications',
    'notifications.button': 'Notifications: {n}',
    'notifications.readAll': 'Mark all as read',
    'notifications.empty': 'No notifications',
    'notifications.new': 'New',

    'lang.choose': 'Choose a language',

    'notFound.title': 'Page not found',
    'notFound.before': 'There is no',
    'notFound.after': 'address in FLOW. The link may be outdated or contain a typo.',
    'notFound.home': 'Go home',

    'soon.title': 'Coming soon',
    'soon.text': 'This section will appear in one of the next FLOW versions.',
    'soon.portfolio': 'Portfolio',

    'ics.export': 'Export to calendar (.ics)',
    'ics.preparing': 'Preparing the file…',
    'ics.error': 'Could not download the calendar file',

    'overdue': 'Overdue',
    'lesson.room': 'Room {room}',
    'lesson.teacher': 'Teacher',

    'weekday.mon': 'Mon',
    'weekday.tue': 'Tue',
    'weekday.wed': 'Wed',
    'weekday.thu': 'Thu',
    'weekday.fri': 'Fri',
    'weekday.sat': 'Sat',
    'weekday.sun': 'Sun',

    'lessonType.LECTURE': 'Lecture',
    'lessonType.PRACTICE': 'Practice',
    'lessonType.LAB_WORK': 'Lab work',
    'lessonType.EXAM': 'Exam',

    'taskStatus.TODO': 'Not started',
    'taskStatus.IN_PROGRESS': 'In progress',
    'taskStatus.SUBMITTED': 'Under review',
    'taskStatus.DONE': 'Done',

    'attendance.PRESENT': 'Present',
    'attendance.LATE': 'Late',
    'attendance.EXCUSED': 'Excused',
    'attendance.ABSENT': 'Absent',

    'eventType.PERSONAL': 'Personal task',
    'eventType.TEACHER': 'From a teacher',
    'eventType.GROUP': 'Group task',
    'eventType.COLLEGE': 'College event',

    'currency.KGS': 'som',
  },
  ky: {
    'app.title': 'FLOW — кыймылдагы билим',
    'app.tagline': 'кыймылдагы билим',

    'state.loading': 'Жүктөлүүдө',
    'state.loadError': 'Маалыматты жүктөө мүмкүн болгон жок',
    'state.retry': 'Кайталоо',
    'state.empty': 'Азырынча бул жерде эч нерсе жок',
    'state.serverDown': 'Сервер жеткиликсиз',
    'state.genericError': 'Бир нерсе туура эмес болду',

    'action.cancel': 'Жокко чыгаруу',
    'action.save': 'Сактоо',
    'action.saving': 'Сакталууда…',
    'action.delete': 'Өчүрүү',
    'action.edit': 'Өзгөртүү',
    'action.create': 'Түзүү',
    'action.add': 'Кошуу',
    'action.close': 'Жабуу',
    'action.back': 'Артка',
    'action.send': 'Жөнөтүү',
    'action.search': 'Издөө',
    'action.download': 'Жүктөп алуу',
    'action.open': 'Ачуу',
    'action.prev': 'Артка',
    'action.next': 'Алдыга',
    'action.showMore': 'Дагы көрсөтүү',

    'layout.menu': 'Меню',
    'layout.closeMenu': 'Менюну жабуу',

    'notifications.title': 'Билдирмелер',
    'notifications.button': 'Билдирмелер: {n}',
    'notifications.readAll': 'Баарын окулду деп белгилөө',
    'notifications.empty': 'Билдирмелер жок',
    'notifications.new': 'Жаңы',

    'lang.choose': 'Тилди тандаңыз',

    'notFound.title': 'Барак табылган жок',
    'notFound.before': 'FLOW тутумунда',
    'notFound.after': 'дареги жок. Шилтеме эскирген же анда ката бар болушу мүмкүн.',
    'notFound.home': 'Башкы бетке',

    'soon.title': 'Жакында',
    'soon.text': 'Бул бөлүм FLOW тутумунун жакынкы версияларынын биринде пайда болот.',
    'soon.portfolio': 'Портфолио',

    'ics.export': 'Календарга экспорттоо (.ics)',
    'ics.preparing': 'Файл даярдалууда…',
    'ics.error': 'Календарь файлын жүктөп алуу мүмкүн болгон жок',

    'overdue': 'Мөөнөтү өттү',
    'lesson.room': '{room} аудитория',
    'lesson.teacher': 'Окутуучу',

    'weekday.mon': 'Дш',
    'weekday.tue': 'Шш',
    'weekday.wed': 'Шр',
    'weekday.thu': 'Бш',
    'weekday.fri': 'Жм',
    'weekday.sat': 'Иш',
    'weekday.sun': 'Жш',

    'lessonType.LECTURE': 'Лекция',
    'lessonType.PRACTICE': 'Практика',
    'lessonType.LAB_WORK': 'Лабораториялык иш',
    'lessonType.EXAM': 'Экзамен',

    'taskStatus.TODO': 'Башталган жок',
    'taskStatus.IN_PROGRESS': 'Аткарылууда',
    'taskStatus.SUBMITTED': 'Текшерүүдө',
    'taskStatus.DONE': 'Даяр',

    'attendance.PRESENT': 'Катышты',
    'attendance.LATE': 'Кечикти',
    'attendance.EXCUSED': 'Жүйөлүү себеп',
    'attendance.ABSENT': 'Катышкан жок',

    'eventType.PERSONAL': 'Жеке тапшырма',
    'eventType.TEACHER': 'Окутуучудан',
    'eventType.GROUP': 'Топтук тапшырма',
    'eventType.COLLEGE': 'Колледждин окуясы',

    'currency.KGS': 'сом',
  },
})
