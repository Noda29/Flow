# ML-модель оценки риска срыва дедлайна (FLOW)

Модуль обучает бинарный классификатор вероятности срыва дедлайна (`missed_deadline = 1`) по 10 признакам из [features.json](features.json) (контракт совпадает с SQL-представлением `v_task_features` и `RiskFeatures.NAMES` в Java) и экспортирует модель в ONNX для инференса на бэкенде.

> **Важно:** модель обучена на **синтетических данных** (`synthetic: true`), сгенерированных скриптом [generate.py](generate.py) (`4500` строк, `random_seed = 42`, доля просрочек `27.82%`). Реальные данные студентов на данном этапе не использовались.

## Быстрый старт (Windows PowerShell)

Требуется **64-битный Python 3.11+** (например, 3.12). Из папки `ml/`:

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt

# 1. Сгенерировать синтетический датасет (ml/data/synthetic_tasks.csv)
python generate.py

# 2. Обучить модели, сравнить метрики и экспортировать risk.onnx + golden.json
python train.py
```

Скрипт `train.py` автоматически вызывает `generate.py`, если `ml/data/synthetic_tasks.csv` отсутствует, и сохраняет:
- `../backend/src/main/resources/models/risk.onnx` — модель (`float32` вход `float_input [None, 10]`, выход `output_probability [None, 2]`, `zipmap=False`);
- `reports/metrics.json` — метрики всех моделей и проверку паритета ONNX;
- `reports/feature_importance.json` — важность 10 признаков;
- `golden/golden.json` — 18 эталонных кейсов для `OnnxRiskScorerGoldenTest` в Java.

## Сравнение моделей

Выборка делится стратифицированно `80/20` (`3600` train / `900` test), кросс-валидация 5 фолдов. Критерий выбора победителя — `test.roc_auc`.

| Модель | CV ROC-AUC | Test ROC-AUC | F1 | Precision | Recall | Brier score |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| `LogisticRegression` | 0.9314 | 0.9397 | 0.8025 | 0.8263 | 0.7800 | 0.0819 |
| `RandomForestClassifier` | 0.9342 | 0.9431 | 0.7851 | 0.8689 | 0.7160 | 0.0810 |
| **`GradientBoostingClassifier` (победитель)** | **0.9377** | **0.9485** | **0.8034** | **0.8520** | **0.7600** | **0.0759** |

Максимальное расхождение вероятностей между `scikit-learn` и `onnxruntime` на тесте: `1.11e-07` (батч) и `1.01e-07` (по одной строке).

## Топ-5 важных признаков (`GradientBoostingClassifier`)

| № | Признак | Важность (`gini_or_gain`) | Падение ROC-AUC при перестановке |
| --- | --- | ---: | ---: |
| 1 | `hours_left` | 0.7226 | 0.2715 |
| 2 | `status_rank` | 0.1249 | 0.0506 |
| 3 | `past_late_ratio` | 0.0796 | 0.0064 |
| 4 | `parallel_load` | 0.0327 | 0.0099 |
| 5 | `hours_in_status` | 0.0145 | -0.0003 |
