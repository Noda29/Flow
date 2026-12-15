# FLOW Mobile

Flutter-клиент FLOW («знания в движении») для Android и iOS. Правила разработки: [CLAUDE.md](CLAUDE.md).

```
cd mobile
flutter pub get
flutter run                                                    # прод-бэкенд на Railway
flutter run --dart-define=API_BASE_URL=http://10.0.2.2:8080    # локальный бэкенд из эмулятора Android
flutter analyze && flutter test
```

Структура: `lib/core/` (API, авторизация, тема, роутер, общие виджеты) и `lib/features/<фича>/`.
