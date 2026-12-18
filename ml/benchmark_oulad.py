"""Benchmark the FLOW risk models on REAL data: the Open University Learning Analytics Dataset (OULAD).

The production model (risk.onnx) is trained on calibrated synthetic data, because no public dataset has the full FLOW
feature set (kanban status, review cycle, college timetable, attendance marks). This script is the honest check of the
pipeline on real students: the same model classes with the same hyperparameters (train.build_candidates) are trained on
the FLOW features that OULAD can actually provide, and ROC-AUC / F1 / Brier go to reports/oulad_benchmark.json.
It also recomputes the statistics generate.py is calibrated to (section "calibration").

Data: OULAD, Kuzilek J., Hlosta M., Zdrahal Z. (2017) Open University Learning Analytics dataset. Scientific Data 4,
170171. https://analyse.kmi.open.ac.uk/open_dataset (also UCI ML Repository #349). Licence CC BY 4.0.
The raw CSV files are NOT part of the repository: download and unzip them anywhere and pass the folder:

    python benchmark_oulad.py --data-dir C:/data/oulad              # all features incl. the VLE engagement proxy
    python benchmark_oulad.py --data-dir C:/data/oulad --skip-vle   # without studentVle.csv (433 MB), faster

One row = one (student, non-exam assessment) of a student still registered at the assessment deadline.
Label missed_deadline = 1 if nothing was submitted by the deadline (late or never), like v_task_features.

FLOW feature -> OULAD analogue ("strict" = same meaning, "proxy" = engagement stand-in, needs studentVle.csv):
    days_given               strict  days since the previous assessment deadline of the module (or module start)
    weight                   strict  assessment weight / 10 (OULAD weights are percentages, FLOW uses ~1..5)
    parallel_load            strict  the student's other assessments (any module) due within +-3 days
    past_late_ratio          strict  share of the student's earlier assessments (deadline before this one) missed
    past_score_ratio         strict  mean score / 100 of earlier submitted assessments (1 without history)
    course_past_score_ratio  strict  the same within the same module, falling back to past_score_ratio
    attendance_rate_30d      proxy   share of days with VLE activity in the 30 days before the deadline
    recent_absent_count      proxy   days WITHOUT VLE activity in the 14 days before the deadline
Not available in OULAD (so not benchmarked): hours_left, status_rank, hours_in_status, is_group, is_graded (always 1),
rework_count, lessons_until_deadline. Known limitation: OULAD has no timestamp of when a score was published, so a
score of an earlier assessment may in reality have become known slightly after this deadline.

Split: by time, as in production: train on presentations 2013B, 2013J, 2014B; test on the latest one, 2014J.
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any

import numpy as np
import pandas as pd
from sklearn.metrics import brier_score_loss, f1_score, precision_score, recall_score, roc_auc_score

ML_DIR = Path(__file__).resolve().parent
if str(ML_DIR) not in sys.path:
    sys.path.insert(0, str(ML_DIR))

from train import RANDOM_SEED, build_candidates  # noqa: E402  (same models and hyperparameters as production)

DEFAULT_OUTPUT = ML_DIR / "reports" / "oulad_benchmark.json"
TEST_PRESENTATION = "2014J"
KEYS = ["code_module", "code_presentation", "id_student"]
STRICT_FEATURES = [
    "days_given",
    "weight",
    "parallel_load",
    "past_late_ratio",
    "past_score_ratio",
    "course_past_score_ratio",
]
PROXY_FEATURES = ["attendance_rate_30d", "recent_absent_count"]
UNAVAILABLE_FEATURES = [
    "hours_left",
    "status_rank",
    "hours_in_status",
    "is_group",
    "is_graded",
    "rework_count",
    "lessons_until_deadline",
]


def read_csv(data_dir: Path, name: str, **kwargs: Any) -> pd.DataFrame:
    path = data_dir / name
    if not path.exists():
        raise FileNotFoundError(f"{path} not found: pass the folder with the unzipped OULAD CSV files")
    # OULAD writes missing values as "?".
    return pd.read_csv(path, na_values=["?"], **kwargs)


def presentation_offset(code_presentation: pd.Series) -> pd.Series:
    """Days from 2013-01-01 to the start of a presentation: 'B' starts in February, 'J' in October."""
    year = code_presentation.str[:4].astype(int)
    start = code_presentation.str[4].map({"B": 31, "J": 273})
    return (year - 2013) * 365 + start


def build_roster(data_dir: Path) -> pd.DataFrame:
    """One row per (student, non-exam assessment) of students still registered at the deadline, with the label."""
    assessments = read_csv(data_dir, "assessments.csv")
    submissions = read_csv(data_dir, "studentAssessment.csv")
    registrations = read_csv(data_dir, "studentRegistration.csv")

    assessments = assessments[(assessments["assessment_type"] != "Exam") & assessments["date"].notna()].copy()
    assessments = assessments.sort_values(["code_module", "code_presentation", "date"])
    previous = assessments.groupby(["code_module", "code_presentation"])["date"].shift().fillna(0.0)
    assessments["days_given"] = (assessments["date"] - previous).clip(lower=1.0)

    roster = registrations.merge(assessments, on=["code_module", "code_presentation"])
    still_registered = roster["date_unregistration"].isna() | (roster["date_unregistration"] > roster["date"])
    roster = roster[still_registered]

    # Banked results were carried over from an earlier presentation: no real submission behaviour, drop them.
    banked = submissions.loc[submissions["is_banked"] == 1, ["id_assessment", "id_student"]]
    roster = roster.merge(banked.assign(_banked=1), on=["id_assessment", "id_student"], how="left")
    roster = roster[roster["_banked"].isna()].drop(columns="_banked")

    submitted = submissions.loc[submissions["is_banked"] == 0, ["id_assessment", "id_student", "date_submitted", "score"]]
    roster = roster.merge(submitted, on=["id_assessment", "id_student"], how="left")
    roster["missed_deadline"] = (
        roster["date_submitted"].isna() | (roster["date_submitted"] > roster["date"])
    ).astype(int)
    roster["score_ratio"] = roster["score"] / 100.0
    roster["abs_date"] = presentation_offset(roster["code_presentation"]) + roster["date"]
    roster["weight"] = roster["weight"] / 10.0
    return roster.reset_index(drop=True)


def _history(roster: pd.DataFrame, by: list[str], prefix: str) -> pd.DataFrame:
    """Means of missed_deadline and score_ratio over the rows of the same `by` group with an EARLIER deadline."""
    per_day = (
        roster.assign(_scored=roster["score_ratio"].notna().astype(int), _score=roster["score_ratio"].fillna(0.0))
        .groupby([*by, "abs_date"], as_index=False)
        .agg(n=("missed_deadline", "size"), missed=("missed_deadline", "sum"), scored=("_scored", "sum"),
             score=("_score", "sum"))
        .sort_values([*by, "abs_date"])
    )
    cumulative = per_day.groupby(by)[["n", "missed", "scored", "score"]].cumsum()
    # Shift by one deadline date: only strictly earlier deadlines count (same as o.deadline < cutoff in the view).
    earlier = cumulative.groupby([per_day[col] for col in by]).shift().fillna(0.0)
    out = per_day[[*by, "abs_date"]].copy()
    out[f"{prefix}late_ratio"] = (earlier["missed"] / earlier["n"]).where(earlier["n"] > 0)
    out[f"{prefix}score_ratio"] = (earlier["score"] / earlier["scored"]).where(earlier["scored"] > 0)
    return out


def add_strict_features(roster: pd.DataFrame) -> pd.DataFrame:
    overall = _history(roster, ["id_student"], "past_")
    course = _history(roster, ["id_student", "code_module"], "course_")
    roster = roster.merge(overall, on=["id_student", "abs_date"], how="left")
    roster = roster.merge(course[["id_student", "code_module", "abs_date", "course_score_ratio"]],
                          on=["id_student", "code_module", "abs_date"], how="left")
    roster["past_late_ratio"] = roster["past_late_ratio"].fillna(0.0)
    roster["course_past_score_ratio"] = (
        roster["course_score_ratio"].fillna(roster["past_score_ratio"]).fillna(1.0)
    )
    roster["past_score_ratio"] = roster["past_score_ratio"].fillna(1.0)

    # parallel_load: the student's other assessments due within +-3 days (self-join on the student).
    pairs = roster[["id_student", "id_assessment", "abs_date"]].merge(
        roster[["id_student", "id_assessment", "abs_date"]], on="id_student", suffixes=("", "_o")
    )
    near = pairs[(pairs["id_assessment"] != pairs["id_assessment_o"])
                 & ((pairs["abs_date_o"] - pairs["abs_date"]).abs() <= 3)]
    load = near.groupby(["id_student", "id_assessment"]).size().rename("parallel_load")
    roster = roster.merge(load, on=["id_student", "id_assessment"], how="left")
    roster["parallel_load"] = roster["parallel_load"].fillna(0.0)
    return roster


def _active_days_before(days: pd.DataFrame, queries: pd.DataFrame, column: str) -> pd.Series:
    """Number of active VLE days strictly before queries[column], per student and presentation."""
    q = queries[[*KEYS, column]].reset_index().sort_values(column)
    q[column] = q[column].astype(float)
    found = pd.merge_asof(q, days, left_on=column, right_on="date", by=KEYS, allow_exact_matches=False,
                          direction="backward")
    return found.set_index("index")["active_cum"].fillna(0.0).sort_index()


def add_engagement_proxy(roster: pd.DataFrame, data_dir: Path) -> pd.DataFrame:
    vle = read_csv(data_dir, "studentVle.csv", usecols=[*KEYS, "date"])
    days = vle.drop_duplicates().sort_values("date")
    days["active_cum"] = days.groupby(KEYS).cumcount() + 1.0
    days["date"] = days["date"].astype(float)

    q = roster[KEYS].copy()
    q["t"] = roster["date"]
    q["t30"] = roster["date"] - 30
    q["t14"] = roster["date"] - 14
    before_t = _active_days_before(days, q, "t")
    active_30 = before_t - _active_days_before(days, q, "t30")
    active_14 = before_t - _active_days_before(days, q, "t14")
    roster["attendance_rate_30d"] = (active_30 / 30.0).to_numpy()
    roster["recent_absent_count"] = (14.0 - active_14).to_numpy()
    return roster


def calibration_stats(roster: pd.DataFrame) -> dict[str, Any]:
    """Statistics generate.py is calibrated to: TMA of students who never withdrew, history within a presentation."""
    tma = roster[(roster["assessment_type"] == "TMA") & roster["date_unregistration"].isna()].copy()
    tma = tma.sort_values([*KEYS, "date"])
    grouped = tma.groupby(KEYS)
    tma["pl"] = grouped["missed_deadline"].transform(lambda s: s.shift().expanding().mean())
    tma["ps"] = grouped["score_ratio"].transform(lambda s: s.shift().expanding().mean())
    hist = tma.dropna(subset=["pl"])
    scores = np.clip(hist["ps"].dropna().to_numpy(), 1e-3, 1 - 1e-3)
    mean, var = float(scores.mean()), float(scores.var())
    k = mean * (1 - mean) / var - 1
    bins = pd.cut(hist["pl"], [-0.01, 0.0, 0.25, 0.5, 0.75, 1.0])
    weights = (np.round(tma.drop_duplicates("id_assessment")["weight"].clip(1.0, 3.5) * 2) / 2)
    stats: dict[str, Any] = {
        "scope": "TMA, students who never withdrew, history within the same module presentation",
        "rows": int(len(tma)),
        "missed_rate": round(float(tma["missed_deadline"].mean()), 4),
        "past_late_mean": round(float(hist["pl"].mean()), 4),
        "past_late_zero_share": round(float((hist["pl"] == 0).mean()), 4),
        "past_score_beta": {"alpha": round(mean * k, 3), "beta": round((1 - mean) * k, 3), "mean": round(mean, 4)},
        "miss_rate_by_past_late_bin": [round(float(v), 4) for v in hist.groupby(bins, observed=False)["missed_deadline"].mean()],
        "tma_weight_share": {str(w): round(float(p), 4) for w, p in weights.value_counts(normalize=True).sort_index().items()},
    }
    if "recent_absent_count" in roster.columns:
        # All non-exam work (incl. students who later withdrew), activity in the 14 days before the deadline.
        active_rate = (14.0 - roster["recent_absent_count"]) / 14.0
        low = roster.loc[active_rate < 0.25, "missed_deadline"].mean()
        high = roster.loc[active_rate >= 0.5, "missed_deadline"].mean()
        stats["engagement_odds_ratio"] = round(float((low / (1 - low)) / (high / (1 - high))), 3)
    return stats


def evaluate(roster: pd.DataFrame, features: list[str]) -> dict[str, Any]:
    train = roster[roster["code_presentation"] != TEST_PRESENTATION]
    test = roster[roster["code_presentation"] == TEST_PRESENTATION]
    X_train = train[features].to_numpy(dtype=np.float32)
    X_test = test[features].to_numpy(dtype=np.float32)
    y_train = train["missed_deadline"].to_numpy(dtype=np.int64)
    y_test = test["missed_deadline"].to_numpy(dtype=np.int64)

    models: dict[str, Any] = {}
    for name, pipeline in build_candidates().items():
        pipeline.fit(X_train, y_train)
        prob = pipeline.predict_proba(X_test)[:, 1]
        pred = (prob >= 0.5).astype(np.int64)
        models[name] = {
            "roc_auc": round(float(roc_auc_score(y_test, prob)), 4),
            "f1": round(float(f1_score(y_test, pred)), 4),
            "precision": round(float(precision_score(y_test, pred)), 4),
            "recall": round(float(recall_score(y_test, pred)), 4),
            "brier_score": round(float(brier_score_loss(y_test, prob)), 4),
        }
    # Reference: always predicting the training miss rate.
    base_rate = float(y_train.mean())
    return {
        "features": features,
        "rows_train": int(len(y_train)),
        "rows_test": int(len(y_test)),
        "missed_rate_test": round(float(y_test.mean()), 4),
        "brier_score_constant_baseline": round(float(brier_score_loss(y_test, np.full(len(y_test), base_rate))), 4),
        "models": models,
    }


def print_table(results: dict[str, Any]) -> None:
    for set_name, result in results.items():
        print(f"\nFeature set '{set_name}' ({len(result['features'])} features), "
              f"train {result['rows_train']} / test {result['rows_test']} rows, "
              f"Brier of a constant: {result['brier_score_constant_baseline']:.4f}")
        print(f"{'Model':<28} {'ROC-AUC':>8} {'F1':>7} {'Brier':>7}")
        for name, m in result["models"].items():
            print(f"{name:<28} {m['roc_auc']:>8.4f} {m['f1']:>7.4f} {m['brier_score']:>7.4f}")


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--data-dir", type=Path, required=True, help="folder with the unzipped OULAD CSV files")
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="where to write the JSON report")
    parser.add_argument("--skip-vle", action="store_true", help="do not read studentVle.csv (no engagement proxy)")
    args = parser.parse_args(argv)

    roster = add_strict_features(build_roster(args.data_dir))
    feature_sets = {"strict": STRICT_FEATURES}
    if not args.skip_vle:
        roster = add_engagement_proxy(roster, args.data_dir)
        feature_sets["strict_plus_engagement_proxy"] = STRICT_FEATURES + PROXY_FEATURES

    results = {name: evaluate(roster, features) for name, features in feature_sets.items()}
    report = {
        "dataset": {
            "name": "OULAD (Open University Learning Analytics Dataset)",
            "source": "https://analyse.kmi.open.ac.uk/open_dataset",
            "citation": "Kuzilek J., Hlosta M., Zdrahal Z. (2017). Scientific Data 4, 170171.",
            "licence": "CC BY 4.0",
            "synthetic": False,
            "rows": int(len(roster)),
            "missed_rate": round(float(roster["missed_deadline"].mean()), 4),
            "split": f"train: presentations before {TEST_PRESENTATION}; test: {TEST_PRESENTATION}",
            "random_seed": RANDOM_SEED,
        },
        "unavailable_flow_features": UNAVAILABLE_FEATURES,
        "note": "Same model classes and hyperparameters as ml/train.py, trained on the FLOW features OULAD provides. "
        "Validates the pipeline on real students; the production risk.onnx is trained on calibrated synthetic data "
        "with all 15 features.",
        "feature_sets": results,
        "calibration": calibration_stats(roster),
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")

    print_table(results)
    print("\nCalibration statistics:", json.dumps(report["calibration"], indent=2))
    print(f"\nSaved report: {args.output}")


if __name__ == "__main__":
    main()
