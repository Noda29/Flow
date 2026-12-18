"""Train deadline-risk models, export the winner to ONNX, and write reports + golden test cases."""

from __future__ import annotations

import json
import sys
from pathlib import Path
from typing import Any

import numpy as np
import onnx
import onnxruntime as ort
import pandas as pd
from skl2onnx import convert_sklearn
from skl2onnx.common.data_types import FloatTensorType
from sklearn.ensemble import GradientBoostingClassifier, RandomForestClassifier
from sklearn.inspection import permutation_importance
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    brier_score_loss,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import StratifiedKFold, cross_validate, train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

RANDOM_SEED = 42
TEST_SIZE = 0.20
CV_FOLDS = 5
PARITY_TOLERANCE = 1e-5
# Winner: best test ROC-AUC; models within this distance of the best AUC are compared by Brier score instead
# (better-calibrated probabilities matter for the LOW / MEDIUM / HIGH thresholds in the UI).
AUC_TIE_TOLERANCE = 0.002
INPUT_NAME = "float_input"
PROBABILITY_OUTPUT = "output_probability"

ML_DIR = Path(__file__).resolve().parent
REPO_ROOT = ML_DIR.parent
FEATURES_PATH = ML_DIR / "features.json"
DATA_PATH = ML_DIR / "data" / "synthetic_tasks.csv"
REPORTS_DIR = ML_DIR / "reports"
METRICS_PATH = REPORTS_DIR / "metrics.json"
IMPORTANCE_PATH = REPORTS_DIR / "feature_importance.json"
GOLDEN_PATH = ML_DIR / "golden" / "golden.json"
MODEL_PATH = REPO_ROOT / "backend" / "src" / "main" / "resources" / "models" / "risk.onnx"


def load_features() -> list[str]:
    """Feature names in contract order. The count is not hard-coded: features.json is the contract (v2 has 15), and
    load_dataset() checks the CSV against it, while the ONNX input width is taken from len(features)."""
    features: list[str] = json.loads(FEATURES_PATH.read_text(encoding="utf-8"))
    if not features or not all(isinstance(name, str) and name for name in features):
        raise ValueError(f"{FEATURES_PATH} must be a non-empty list of feature names")
    duplicates = sorted({name for name in features if features.count(name) > 1})
    if duplicates:
        raise ValueError(f"Duplicate features in {FEATURES_PATH}: {duplicates}")
    return features


def load_dataset(feature_names: list[str]) -> tuple[np.ndarray, np.ndarray]:
    if not DATA_PATH.exists():
        print(f"{DATA_PATH} not found, generating synthetic dataset via generate.py...")
        if str(ML_DIR) not in sys.path:
            sys.path.insert(0, str(ML_DIR))
        import generate

        generate.main()

    df = pd.read_csv(DATA_PATH)
    expected_columns = [*feature_names, "missed_deadline"]
    if list(df.columns) != expected_columns:
        raise ValueError(
            f"CSV columns {list(df.columns)} do not match expected contract {expected_columns}"
        )

    X = df[feature_names].to_numpy(dtype=np.float32)
    y = df["missed_deadline"].to_numpy(dtype=np.int64)
    return X, y


def build_candidates() -> dict[str, Pipeline]:
    return {
        "LogisticRegression": Pipeline(
            [
                ("scaler", StandardScaler()),
                ("clf", LogisticRegression(max_iter=1000, random_state=RANDOM_SEED)),
            ]
        ),
        "RandomForestClassifier": Pipeline(
            [
                (
                    "clf",
                    RandomForestClassifier(
                        n_estimators=200,
                        max_depth=10,
                        min_samples_leaf=5,
                        random_state=RANDOM_SEED,
                    ),
                ),
            ]
        ),
        "GradientBoostingClassifier": Pipeline(
            [
                (
                    "clf",
                    GradientBoostingClassifier(
                        n_estimators=150,
                        learning_rate=0.05,
                        max_depth=3,
                        random_state=RANDOM_SEED,
                    ),
                ),
            ]
        ),
    }


def evaluate_candidate(
    pipeline: Pipeline,
    X_train: np.ndarray,
    y_train: np.ndarray,
    X_test: np.ndarray,
    y_test: np.ndarray,
) -> tuple[Pipeline, dict[str, Any]]:
    cv = StratifiedKFold(n_splits=CV_FOLDS, shuffle=True, random_state=RANDOM_SEED)
    cv_scores = cross_validate(
        pipeline,
        X_train,
        y_train,
        cv=cv,
        scoring={
            "roc_auc": "roc_auc",
            "f1": "f1",
            "brier": "neg_brier_score",
        },
        n_jobs=1,
    )

    pipeline.fit(X_train, y_train)
    assert list(pipeline.classes_) == [0, 1], f"Unexpected class order: {pipeline.classes_}"

    y_prob = pipeline.predict_proba(X_test)[:, 1]
    y_pred = (y_prob >= 0.5).astype(np.int64)
    tn, fp, fn, tp = confusion_matrix(y_test, y_pred).ravel()

    metrics = {
        "cv": {
            "folds": CV_FOLDS,
            "roc_auc_mean": round(float(np.mean(cv_scores["test_roc_auc"])), 4),
            "roc_auc_std": round(float(np.std(cv_scores["test_roc_auc"])), 4),
            "f1_mean": round(float(np.mean(cv_scores["test_f1"])), 4),
            "brier_score_mean": round(float(-np.mean(cv_scores["test_brier"])), 4),
        },
        "test": {
            "roc_auc": round(float(roc_auc_score(y_test, y_prob)), 4),
            "f1": round(float(f1_score(y_test, y_pred)), 4),
            "precision": round(float(precision_score(y_test, y_pred)), 4),
            "recall": round(float(recall_score(y_test, y_pred)), 4),
            "brier_score": round(float(brier_score_loss(y_test, y_prob)), 4),
            "confusion_matrix": {
                "tn": int(tn),
                "fp": int(fp),
                "fn": int(fn),
                "tp": int(tp),
            },
        },
    }
    return pipeline, metrics


def _rename_graph_tensor(onnx_model: onnx.ModelProto, old_name: str, new_name: str) -> None:
    """Rename a tensor across the ONNX graph so the probability output matches the Java contract."""
    if old_name == new_name:
        return
    for output in onnx_model.graph.output:
        if output.name == old_name:
            output.name = new_name
    for info in onnx_model.graph.value_info:
        if info.name == old_name:
            info.name = new_name
    for node in onnx_model.graph.node:
        for i, name in enumerate(node.input):
            if name == old_name:
                node.input[i] = new_name
        for i, name in enumerate(node.output):
            if name == old_name:
                node.output[i] = new_name


def export_to_onnx(pipeline: Pipeline, n_features: int) -> None:
    clf = pipeline.named_steps["clf"]
    initial_types = [(INPUT_NAME, FloatTensorType([None, n_features]))]
    options = {id(clf): {"zipmap": False}}

    onnx_model = convert_sklearn(
        pipeline,
        initial_types=initial_types,
        options=options,
    )

    # With zipmap=False skl2onnx names the 2D probability tensor "probabilities";
    # OnnxRiskScorer (application.yml & OnnxRiskScorerGoldenTest) expects "output_probability".
    output_names = [out.name for out in onnx_model.graph.output]
    if PROBABILITY_OUTPUT not in output_names and "probabilities" in output_names:
        _rename_graph_tensor(onnx_model, "probabilities", PROBABILITY_OUTPUT)

    onnx.checker.check_model(onnx_model)

    MODEL_PATH.parent.mkdir(parents=True, exist_ok=True)
    MODEL_PATH.write_bytes(onnx_model.SerializeToString())


def verify_onnx_parity(pipeline: Pipeline, X_test: np.ndarray) -> dict[str, Any]:
    session = ort.InferenceSession(str(MODEL_PATH), providers=["CPUExecutionProvider"])

    input_meta = session.get_inputs()[0]
    output_names = [out.name for out in session.get_outputs()]
    assert input_meta.name == INPUT_NAME, f"Expected input '{INPUT_NAME}', got '{input_meta.name}'"
    assert input_meta.type == "tensor(float)", f"Expected float32 input, got {input_meta.type}"
    assert input_meta.shape[-1] == X_test.shape[1], f"Unexpected input shape: {input_meta.shape}"
    assert PROBABILITY_OUTPUT in output_names, (
        f"Expected output '{PROBABILITY_OUTPUT}', got {output_names}"
    )

    sk_probs = pipeline.predict_proba(X_test)[:, 1]
    onnx_out = session.run([PROBABILITY_OUTPUT], {INPUT_NAME: X_test})[0]
    assert isinstance(onnx_out, np.ndarray), f"Expected ndarray (zipmap=False), got {type(onnx_out)}"
    assert onnx_out.dtype == np.float32, f"Expected float32 output, got {onnx_out.dtype}"
    assert onnx_out.shape == (len(X_test), 2), f"Unexpected output shape: {onnx_out.shape}"

    max_batch_diff = float(np.max(np.abs(onnx_out[:, 1] - sk_probs)))
    assert max_batch_diff < PARITY_TOLERANCE, (
        f"ONNX batch probabilities diverge from scikit-learn: max_diff={max_batch_diff:.2e}"
    )

    # Also check single-row inference, matching OnnxRiskScorer.score() in Java.
    single_diffs: list[float] = []
    for i in range(min(20, len(X_test))):
        row = X_test[i : i + 1]
        single_out = session.run([PROBABILITY_OUTPUT], {INPUT_NAME: row})[0]
        single_diffs.append(abs(float(single_out[0, 1]) - float(sk_probs[i])))
    max_single_diff = max(single_diffs)
    assert max_single_diff < PARITY_TOLERANCE, (
        f"ONNX single-row probabilities diverge from scikit-learn: max_diff={max_single_diff:.2e}"
    )

    return {
        "input_name": input_meta.name,
        "input_type": input_meta.type,
        "input_shape": [dim if isinstance(dim, int) else None for dim in input_meta.shape],
        "probability_output": PROBABILITY_OUTPUT,
        "output_type": str(onnx_out.dtype),
        "max_abs_diff_batch": float(f"{max_batch_diff:.2e}"),
        "max_abs_diff_single": float(f"{max_single_diff:.2e}"),
        "tolerance": PARITY_TOLERANCE,
    }


def compute_feature_importance(
    winner_name: str,
    pipeline: Pipeline,
    feature_names: list[str],
    X_test: np.ndarray,
    y_test: np.ndarray,
) -> dict[str, Any]:
    clf = pipeline.named_steps["clf"]
    if hasattr(clf, "feature_importances_"):
        raw = np.asarray(clf.feature_importances_, dtype=float)
        native_method = "gini_or_gain_importance"
    elif hasattr(clf, "coef_"):
        abs_coef = np.abs(np.asarray(clf.coef_[0], dtype=float))
        raw = abs_coef / float(np.sum(abs_coef))
        native_method = "normalized_abs_standardized_coef"
    else:
        raw = np.zeros(len(feature_names), dtype=float)
        native_method = "unavailable"

    perm = permutation_importance(
        pipeline,
        X_test,
        y_test,
        scoring="roc_auc",
        n_repeats=10,
        random_state=RANDOM_SEED,
        n_jobs=1,
    )

    items = []
    for idx, name in enumerate(feature_names):
        items.append(
            {
                "feature": name,
                "model_importance": round(float(raw[idx]), 6),
                "permutation_roc_auc_drop": round(float(perm.importances_mean[idx]), 6),
                "permutation_std": round(float(perm.importances_std[idx]), 6),
            }
        )

    items.sort(key=lambda item: item["model_importance"], reverse=True)
    return {
        "model": winner_name,
        "native_method": native_method,
        "features": items,
    }


def build_golden_cases(pipeline: Pipeline, X_test: np.ndarray) -> list[dict[str, Any]]:
    # Curated edge cases covering LOW, MEDIUM, HIGH, newcomer, DONE, overdue and v2-only scenarios
    # in strict ml/features.json order.
    curated_rows: list[list[float]] = [
        # 1. Disciplined student, plenty of time, already IN_PROGRESS, attends everything (clear LOW)
        [14.0, 260.0, 1.0, 10.0, 0.0, 1.0, 1.0, 1.0, 0.02, 0.96, 0.97, 0.0, 0.0, 24.0, 0.95],
        # 2. Submitted task well ahead of deadline (clear LOW)
        [10.0, 96.0, 2.0, 6.0, 0.0, 1.0, 2.0, 2.0, 0.05, 0.90, 0.92, 1.0, 0.0, 9.0, 0.88],
        # 3. Completed on time (DONE with positive hours_left -> clear LOW)
        [7.0, 36.0, 3.0, 4.0, 0.0, 1.0, 1.5, 2.0, 0.10, 0.85, 0.90, 1.0, 0.0, 3.0, 0.85],
        # 4. Newcomer without history or marks (view defaults: 0 / 1 / 1 / 0 / 0 / 1), comfortable window
        [12.0, 144.0, 1.0, 18.0, 0.0, 1.0, 1.5, 3.0, 0.0, 1.0, 1.0, 0.0, 0.0, 13.0, 1.0],
        # 5. Newcomer without history, stuck in TODO close to deadline (borderline/MEDIUM)
        [7.0, 24.0, 0.0, 120.0, 0.0, 1.0, 2.0, 5.0, 0.0, 1.0, 1.0, 0.0, 0.0, 2.0, 1.0],
        # 6. Average student, personal ungraded task, moderate urgency (borderline)
        [5.0, 30.0, 1.0, 24.0, 0.0, 0.0, 1.0, 3.0, 0.22, 0.72, 0.85, 2.0, 0.0, 3.0, 0.72],
        # 7. Overloaded exam week, heavy group task in TODO (MEDIUM/HIGH)
        [10.0, 40.0, 0.0, 150.0, 1.0, 1.0, 3.0, 10.0, 0.30, 0.70, 0.80, 2.0, 0.0, 6.0, 0.66],
        # 8. Procrastinator, 6 hours left, still TODO, skips lessons (clear HIGH)
        [14.0, 6.0, 0.0, 300.0, 1.0, 1.0, 3.0, 6.0, 0.72, 0.45, 0.55, 5.0, 0.0, 1.0, 0.40],
        # 9. Open task already overdue by 18 hours (clear HIGH)
        [7.0, -18.0, 1.0, 72.0, 0.0, 1.0, 2.0, 5.0, 0.55, 0.58, 0.70, 3.0, 1.0, 0.0, 0.55],
        # 10. Completed after deadline (DONE with negative hours_left -> clear HIGH)
        [10.0, -12.0, 3.0, 8.0, 0.0, 1.0, 2.0, 4.0, 0.40, 0.65, 0.75, 2.0, 1.0, 0.0, 0.62],
        # 11. Good history, but stopped attending and the work came back twice (v2 signals only)
        [12.0, 60.0, 1.0, 30.0, 0.0, 1.0, 2.0, 2.0, 0.05, 0.85, 0.45, 6.0, 2.0, 5.0, 0.80],
        # 12. Strong overall, weak in this course, dense timetable before the deadline
        [9.0, 48.0, 1.0, 20.0, 0.0, 1.0, 2.5, 3.0, 0.10, 0.88, 0.90, 1.0, 0.0, 9.0, 0.45],
    ]

    # Add 8 stratified quantile rows from X_test to cover the full probability curve.
    test_probs = pipeline.predict_proba(X_test)[:, 1]
    order = np.argsort(test_probs)
    quantiles = np.linspace(0.05, 0.95, 8)
    sampled_rows = [
        [round(float(v), 4) for v in X_test[order[int(q * (len(order) - 1))]]]
        for q in quantiles
    ]

    # Round before predicting: golden.json stores 4-decimal features, so probabilities must be
    # computed from exactly those values (tree models can flip on a threshold otherwise).
    all_rows = np.round(np.asarray(curated_rows + sampled_rows, dtype=np.float32), 4).astype(np.float32)

    # Verify ONNX and scikit-learn agree on every single golden row.
    session = ort.InferenceSession(str(MODEL_PATH), providers=["CPUExecutionProvider"])
    sk_probs = pipeline.predict_proba(all_rows)[:, 1]
    onnx_probs = session.run([PROBABILITY_OUTPUT], {INPUT_NAME: all_rows})[0][:, 1]
    max_diff = float(np.max(np.abs(sk_probs - onnx_probs)))
    assert max_diff < PARITY_TOLERANCE, f"Golden row mismatch: {max_diff:.2e}"

    golden: list[dict[str, Any]] = []
    for row, prob in zip(all_rows, sk_probs):
        golden.append(
            {
                "features": [round(float(v), 4) for v in row],
                "probability": round(float(prob), 6),
            }
        )
    return golden


def select_winner(results: dict[str, dict[str, Any]]) -> str:
    """Best test ROC-AUC; near-ties (within AUC_TIE_TOLERANCE) are broken by the lower test Brier score."""
    best_auc = max(m["test"]["roc_auc"] for m in results.values())
    contenders = [name for name, m in results.items() if best_auc - m["test"]["roc_auc"] <= AUC_TIE_TOLERANCE]
    return min(contenders, key=lambda name: (results[name]["test"]["brier_score"], -results[name]["test"]["roc_auc"]))


def print_metrics_table(results: dict[str, dict[str, Any]], winner: str) -> None:
    header = (
        f"{'Model':<28} {'CV AUC':>8} {'Test AUC':>9} {'F1':>7} "
        f"{'Prec':>7} {'Rec':>7} {'Brier':>7}"
    )
    print("\n" + header)
    print("-" * len(header))
    for name, m in results.items():
        mark = " *" if name == winner else ""
        cv_auc = m["cv"]["roc_auc_mean"]
        t = m["test"]
        print(
            f"{name + mark:<28} {cv_auc:>8.4f} {t['roc_auc']:>9.4f} {t['f1']:>7.4f} "
            f"{t['precision']:>7.4f} {t['recall']:>7.4f} {t['brier_score']:>7.4f}"
        )
    print(f"* winner by test ROC-AUC (ties within {AUC_TIE_TOLERANCE} broken by Brier score)")


def main() -> None:
    feature_names = load_features()
    X, y = load_dataset(feature_names)

    X_train, X_test, y_train, y_test = train_test_split(
        X,
        y,
        test_size=TEST_SIZE,
        stratify=y,
        random_state=RANDOM_SEED,
    )

    candidates = build_candidates()
    fitted: dict[str, Pipeline] = {}
    results: dict[str, dict[str, Any]] = {}

    for name, pipeline in candidates.items():
        model, metrics = evaluate_candidate(pipeline, X_train, y_train, X_test, y_test)
        fitted[name] = model
        results[name] = metrics

    winner_name = select_winner(results)
    winner_pipeline = fitted[winner_name]

    export_to_onnx(winner_pipeline, n_features=len(feature_names))
    onnx_check = verify_onnx_parity(winner_pipeline, X_test)

    importance = compute_feature_importance(
        winner_name, winner_pipeline, feature_names, X_test, y_test
    )
    golden = build_golden_cases(winner_pipeline, X_test)

    REPORTS_DIR.mkdir(parents=True, exist_ok=True)
    GOLDEN_PATH.parent.mkdir(parents=True, exist_ok=True)

    metrics_payload = {
        "dataset": {
            "synthetic": True,
            "note": "Synthetic dataset generated by ml/generate.py matching the v_task_features v2 contract "
            "(15 features). Base distributions calibrated on OULAD (CC BY 4.0), see ml/README.md.",
            "rows_total": int(len(y)),
            "rows_train": int(len(y_train)),
            "rows_test": int(len(y_test)),
            "missed_deadline_rate": round(float(np.mean(y)), 4),
            "random_seed": RANDOM_SEED,
        },
        "features": feature_names,
        "selection_metric": "test.roc_auc, ties within AUC_TIE_TOLERANCE broken by test.brier_score",
        "auc_tie_tolerance": AUC_TIE_TOLERANCE,
        "winner": winner_name,
        "onnx_verification": onnx_check,
        "models": results,
    }

    METRICS_PATH.write_text(json.dumps(metrics_payload, indent=2) + "\n", encoding="utf-8")
    IMPORTANCE_PATH.write_text(json.dumps(importance, indent=2) + "\n", encoding="utf-8")
    GOLDEN_PATH.write_text(json.dumps(golden, indent=2) + "\n", encoding="utf-8")

    print_metrics_table(results, winner_name)
    print(f"\nWinner: {winner_name} (test ROC-AUC={results[winner_name]['test']['roc_auc']:.4f}, "
          f"Brier={results[winner_name]['test']['brier_score']:.4f})")
    print(
        f"ONNX parity OK: max_abs_diff_batch={onnx_check['max_abs_diff_batch']:.2e}, "
        f"max_abs_diff_single={onnx_check['max_abs_diff_single']:.2e} (< {PARITY_TOLERANCE:.0e})"
    )
    print(f"Saved model:      {MODEL_PATH}")
    print(f"Saved metrics:    {METRICS_PATH}")
    print(f"Saved importance: {IMPORTANCE_PATH}")
    print(f"Saved golden:     {GOLDEN_PATH} ({len(golden)} cases)")


if __name__ == "__main__":
    main()
