# Flow

## ML (оценка риска срыва дедлайна)

Обучение модели выполняется офлайн в Python (`scikit-learn` + `skl2onnx`), а инференс на продакшене работает внутри Java-бэкенда через ONNX Runtime (`backend/src/main/resources/models/risk.onnx`, при отсутствии модели включается rule-based fallback). **Модель обучена на синтетических данных**, воспроизводящих схему признаков `v_task_features`. Подробности по запуску, метрикам и важным признакам — в [ml/README.md](ml/README.md).
