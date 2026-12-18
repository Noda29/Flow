# ML-модель оценки риска срыва дедлайна (FLOW)

Модуль обучает бинарный классификатор вероятности срыва дедлайна (`missed_deadline = 1`) по 15 признакам из [features.json](features.json) (v2; контракт совпадает с SQL-представлением `v_task_features` из миграции `V22` и `RiskFeatures.NAMES` в Java) и экспортирует модель в ONNX для инференса на бэкенде.

> **Важно:** модель обучена на **синтетических данных** (`synthetic: true`), сгенерированных скриптом [generate.py](generate.py) (`25 000` строк, `random_seed = 42`, доля просрочек `31.78%`). Базовые распределения откалиброваны по реальному открытому датасету **OULAD** (см. ниже), а сам пайплайн отдельно проверен на реальных данных OULAD скриптом [benchmark_oulad.py](benchmark_oulad.py). Данные студентов FLOW не использовались.

## Признаки (v2)

| № | Признак | Смысл |
| --- | --- | --- |
| 1 | `days_given` | `deadline − tasks.created_at`, дни |
| 2 | `hours_left` | `deadline − now()`, часы (`< 0` = просрочено) |
| 3 | `status_rank` | `TODO 0`, `IN_PROGRESS 1`, `SUBMITTED 2`, `DONE 3` |
| 4 | `hours_in_status` | часы с последней смены статуса |
| 5 | `is_group` | `1` для групповой работы |
| 6 | `is_graded` | `1`, если задан `max_score` |
| 7 | `weight` | вес задачи (`1` для личных) |
| 8 | `parallel_load` | другие открытые назначения студента с дедлайном в `±3` дня |
| 9 | `past_late_ratio` | доля прошлых назначений с просрочкой (`0` без истории) |
| 10 | `past_score_ratio` | средний `score / max_score` прошлых работ (`1` без истории) |
| 11 | `attendance_rate_30d` | `(PRESENT + LATE) / (все отметки − EXCUSED)` за 30 дней до среза (`1` без отметок) |
| 12 | `recent_absent_count` | число `ABSENT` за 14 дней до среза (`0` без отметок) |
| 13 | `rework_count` | возвраты `SUBMITTED → IN_PROGRESS` этого назначения до среза |
| 14 | `lessons_until_deadline` | занятия группы на `[now(), deadline]` (`0`, если дедлайн прошёл) |
| 15 | `course_past_score_ratio` | средний `score / max_score` по **этому курсу**; иначе `past_score_ratio`, иначе `1` |

«Срез» = `least(deadline, now())`: признаки обучающей строки не видят того, что случилось после её дедлайна.

## Быстрый старт (Windows PowerShell)

Требуется **64-битный Python 3.11+** (например, 3.12). Из папки `ml/`:

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt

# 1. Сгенерировать синтетический датасет (ml/data/synthetic_tasks.csv) и вывести сверку с OULAD
python generate.py

# 2. Обучить модели, сравнить метрики и экспортировать risk.onnx + golden.json
python train.py

# 3. (необязательно) Проверить те же модели на реальном OULAD
python benchmark_oulad.py --data-dir C:\data\oulad
```

Скрипт `train.py` автоматически вызывает `generate.py`, если `ml/data/synthetic_tasks.csv` отсутствует, и сохраняет:
- `../backend/src/main/resources/models/risk.onnx`: модель (вход `float_input [None, 15]` типа `float32`, выход `output_probability [None, 2]`, `zipmap=False`);
- `reports/metrics.json`: метрики всех моделей и проверка паритета ONNX;
- `reports/feature_importance.json`: важность 15 признаков;
- `golden/golden.json`: 20 эталонных кейсов для `OnnxRiskScorerGoldenTest` в Java (12 вручную подобранных сценариев, включая два, где риск виден только по признакам v2, и 8 квантилей тестовой выборки).

Число признаков в `train.py` не зашито: контракт задаёт `features.json`, а скрипт проверяет, что колонки CSV совпадают с ним по составу и порядку.

## Калибровка синтетики по OULAD

**Источник:** Open University Learning Analytics Dataset, Kuzilek J., Hlosta M., Zdrahal Z. (2017), *Scientific Data* 4, 170171, <https://analyse.kmi.open.ac.uk/open_dataset>, лицензия **CC BY 4.0**. 32 593 студента, 22 запуска 7 модулей.

Цифры посчитаны скриптом `benchmark_oulad.py` (раздел `calibration` в [reports/oulad_benchmark.json](reports/oulad_benchmark.json)) по работам с проверкой преподавателем (TMA, ближайший аналог задачи FLOW от преподавателя) студентов, которые не отчислились. Параметры заданы константами в начале `generate.py`; `python generate.py` печатает сверку «синтетика / OULAD»:

| Статистика | OULAD | Синтетика |
| --- | ---: | ---: |
| Доля срывов (опоздал или не сдал) | 0.325 | 0.318 |
| `past_late_ratio`: среднее | 0.242 | 0.242 |
| `past_late_ratio`: доля нулей | 0.628 | 0.600 |
| `past_score_ratio`: среднее (OULAD ≈ Beta(4.64, 1.62)) | 0.741 | 0.739 |
| Срывы по корзинам `past_late_ratio` (0 / ≤.25 / ≤.5 / ≤.75 / ≤1) | .17 / .38 / .56 / .79 / .87 | .16 / .21 / .48 / .65 / .78 |
| Отношение шансов срыва: низкая vs высокая вовлечённость | 6.6 | 8.2 |
| Доли весов `1 / 1.5 / 2 / 2.5 / 3 / 3.5` (вес OULAD / 10) | .34 / .06 / .34 / .14 / .10 / .02 | .34 / .06 / .34 / .14 / .10 / .02 |

В OULAD нет посещаемости, поэтому связь «вовлечённость → срыв» взята по активности в VLE (доля дней с кликами за 14 дней до дедлайна). **Не калибруются** (в OULAD таких данных нет, это явные допущения в `generate.py`): `status_rank`, `hours_in_status`, `rework_count`, `is_group`, расписание пар (`LESSONS_PER_DAY = 2.2`) и сами отметки посещаемости.

## Сравнение моделей (синтетика, 15 признаков)

Выборка делится стратифицированно `80/20` (`20 000` train / `5 000` test, EPV ≈ 424), кросс-валидация 5 фолдов. Победитель: лучший `test.roc_auc`; если модели ближе `0.002` по ROC-AUC, выбирается меньший Brier score.

| Модель | CV ROC-AUC | Test ROC-AUC | F1 | Precision | Recall | Brier score |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `LogisticRegression` | 0.9449 | 0.9434 | 0.8176 | 0.8592 | 0.7797 | 0.0832 |
| `RandomForestClassifier` | 0.9576 | 0.9572 | 0.8339 | 0.8832 | 0.7898 | 0.0749 |
| **`GradientBoostingClassifier` (победитель)** | **0.9613** | **0.9591** | **0.8400** | **0.8790** | **0.8043** | **0.0711** |

Максимальное расхождение вероятностей между `scikit-learn` и `onnxruntime` на тесте: `1.08e-07` (батч) и `8.15e-08` (по одной строке).

### Обоснование размера выборки (кривая обучения)

Размер `N_ROWS = 25 000` (`20 000` в train) выбран по кривой обучения `GradientBoostingClassifier` на общем отложенном тесте (`10 000` строк, `seed = 9999`):

| `n_train` | EPV (`ev/15`) | Train AUC | Test AUC | Gap (`Tr−Te`) | Test Brier | Brier (`rework≥1 OR absent≥2`) |
| ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 2 000 | 44.2 | 0.9802 | 0.9548 | 0.0254 | 0.0730 | 0.0849 |
| 4 800 | 100.0 | 0.9746 | 0.9598 | 0.0148 | 0.0685 | 0.0789 |
| **20 000** | **433.1** | **0.9661** | **0.9613** | **0.0048** | **0.0666** | **0.0759** |
| 30 000 | 646.8 | 0.9668 | 0.9619 | 0.0049 | 0.0660 | 0.0755 |

При переходе с `4 800` к `20 000` разрыв переобучения `Train − Test AUC` падает в 3 раза (`0.0148 → 0.0048`) и выходит на плато, а Brier на редком срезе новых признаков снижается на `0.0030` (`0.0789 → 0.0759`).

## Важность признаков (`GradientBoostingClassifier`)

| № | Признак | Важность (`gini_or_gain`) | Падение ROC-AUC при перестановке |
| --- | --- | ---: | ---: |
| 1 | `hours_left` | 0.5284 | 0.1784 |
| 2 | `past_late_ratio` | 0.2472 | 0.0730 |
| 3 | `status_rank` | 0.1511 | 0.0576 |
| 4 | `attendance_rate_30d` | 0.0325 | 0.0060 |
| 5 | `parallel_load` | 0.0192 | 0.0054 |

Остальные признаки v2: `course_past_score_ratio` 0.0075, `recent_absent_count` 0.0037, `lessons_until_deadline` 0.0003, `rework_count` 0.0002 (полный список в [reports/feature_importance.json](reports/feature_importance.json)). Высокий ROC-AUC на синтетике отчасти объясняется устройством генератора: для завершённых работ метка почти однозначно задаётся знаком `hours_left`.

## Бенчмарк на реальных данных OULAD

`benchmark_oulad.py` обучает **те же** классы моделей с **теми же** гиперпараметрами (`train.build_candidates`) на реальных студентах OULAD по признакам FLOW, которые там есть. Сырые CSV в репозиторий не кладутся: скачайте архив с <https://analyse.kmi.open.ac.uk/open_dataset> (или UCI ML Repository, датасет №349), распакуйте в любую папку и передайте её через `--data-dir`. Флаг `--skip-vle` пропускает `studentVle.csv` (433 МБ) и прокси вовлечённости.

- Строка = (студент, работа не-экзамен), если студент ещё числится на дату дедлайна; метка `1` = не сдал к дедлайну (опоздал или не сдал).
- Разбиение по времени, как в проде: обучение на запусках `2013B`, `2013J`, `2014B`; тест на `2014J`.
- Строгие аналоги: `days_given`, `weight`, `parallel_load`, `past_late_ratio`, `past_score_ratio`, `course_past_score_ratio`. Прокси: `attendance_rate_30d` и `recent_absent_count` по активности в VLE.
- Недоступны в OULAD: `hours_left`, `status_rank`, `hours_in_status`, `is_group`, `is_graded`, `rework_count`, `lessons_until_deadline`.

Результат ([reports/oulad_benchmark.json](reports/oulad_benchmark.json), тест: `60 107` строк, Brier константы `0.2478`):

| Набор признаков | Модель | ROC-AUC | F1 | Brier |
| --- | --- | ---: | ---: | ---: |
| строгие (6) | `LogisticRegression` | 0.7969 | 0.6487 | 0.1766 |
| строгие (6) | `RandomForestClassifier` | 0.8627 | 0.7439 | 0.1363 |
| строгие (6) | `GradientBoostingClassifier` | 0.8569 | 0.7393 | 0.1407 |
| строгие + прокси (8) | `LogisticRegression` | 0.8264 | 0.6917 | 0.1658 |
| строгие + прокси (8) | `RandomForestClassifier` | 0.9068 | 0.8027 | 0.1105 |
| строгие + прокси (8) | `GradientBoostingClassifier` | 0.9062 | 0.7970 | 0.1115 |

Вывод для защиты: на реальных данных пайплайн даёт ROC-AUC 0.86–0.91 без самых сильных «временных» признаков FLOW (`hours_left`, `status_rank`), а признаки вовлечённости заметно улучшают и ранжирование, и калибровку. Это подтверждает выбор признаков v2. Цифры синтетики (0.96) не равны качеству на реальном колледже.

Ограничение: в OULAD нет даты публикации оценки, поэтому оценка прошлой работы теоретически могла стать известна чуть позже дедлайна текущей.
