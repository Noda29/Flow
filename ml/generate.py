"""Generate a realistic synthetic dataset matching v_task_features and ml/features.json."""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import pandas as pd

RANDOM_SEED = 42
N_ROWS = 4500

ML_DIR = Path(__file__).resolve().parent
FEATURES_PATH = ML_DIR / "features.json"
OUTPUT_PATH = ML_DIR / "data" / "synthetic_tasks.csv"


@dataclass(frozen=True)
class StudentProfile:
    name: str
    share: float
    past_late_alpha: float
    past_late_beta: float
    past_score_alpha: float
    past_score_beta: float
    load_lambda: float
    status_probs: tuple[float, float, float, float]  # TODO, IN_PROGRESS, SUBMITTED, DONE
    progress_center: float  # fraction of days_given already elapsed
    progress_spread: float
    newcomer: bool = False


PROFILES: tuple[StudentProfile, ...] = (
    StudentProfile(
        name="disciplined",
        share=0.25,
        past_late_alpha=1.2,
        past_late_beta=14.0,
        past_score_alpha=12.0,
        past_score_beta=2.0,
        load_lambda=2.0,
        status_probs=(0.18, 0.34, 0.28, 0.20),
        progress_center=0.45,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="average",
        share=0.30,
        past_late_alpha=2.5,
        past_late_beta=8.0,
        past_score_alpha=7.0,
        past_score_beta=3.0,
        load_lambda=3.5,
        status_probs=(0.30, 0.36, 0.20, 0.14),
        progress_center=0.62,
        progress_spread=0.25,
    ),
    StudentProfile(
        name="procrastinator",
        share=0.20,
        past_late_alpha=6.0,
        past_late_beta=4.5,
        past_score_alpha=4.5,
        past_score_beta=4.0,
        load_lambda=3.8,
        status_probs=(0.48, 0.30, 0.12, 0.10),
        progress_center=0.88,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="overloaded",
        share=0.15,
        past_late_alpha=3.2,
        past_late_beta=6.8,
        past_score_alpha=7.5,
        past_score_beta=3.0,
        load_lambda=7.5,
        status_probs=(0.38, 0.35, 0.15, 0.12),
        progress_center=0.76,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="newcomer",
        share=0.10,
        past_late_alpha=1.0,
        past_late_beta=1.0,
        past_score_alpha=1.0,
        past_score_beta=1.0,
        load_lambda=3.0,
        status_probs=(0.32, 0.35, 0.19, 0.14),
        progress_center=0.60,
        progress_spread=0.25,
        newcomer=True,
    ),
)


def sigmoid(x: np.ndarray) -> np.ndarray:
    return 1.0 / (1.0 + np.exp(-np.clip(x, -30.0, 30.0)))


def sample_profile_rows(profile: StudentProfile, count: int, rng: np.random.Generator) -> pd.DataFrame:
    days_given = np.round(rng.uniform(1.0, 30.0, size=count), 2)
    total_hours = days_given * 24.0

    # Fraction of the deadline window already elapsed (> 1.0 means overdue).
    elapsed_fraction = rng.normal(profile.progress_center, profile.progress_spread, size=count)
    elapsed_fraction = np.clip(elapsed_fraction, 0.02, 1.35)

    hours_left = total_hours * (1.0 - elapsed_fraction)
    hours_left = np.round(np.clip(hours_left, -48.0, np.minimum(720.0, total_hours)), 2)

    status_rank = rng.choice([0.0, 1.0, 2.0, 3.0], size=count, p=profile.status_probs)

    # Time in current status cannot exceed elapsed time since task creation.
    elapsed_hours = np.maximum(0.5, total_hours - hours_left)
    status_share = rng.beta(1.8, 2.6, size=count)
    # Tasks sitting in TODO tend to have stayed in TODO since creation.
    status_share = np.where(status_rank == 0.0, rng.uniform(0.65, 1.0, size=count), status_share)
    hours_in_status = np.round(np.maximum(0.0, elapsed_hours * status_share), 2)

    is_graded = rng.binomial(1, 0.80 if profile.name == "overloaded" else 0.72, size=count).astype(float)
    is_group = np.where(
        is_graded == 1.0,
        rng.binomial(1, 0.32, size=count).astype(float),
        0.0,
    )
    graded_weights = rng.choice([1.0, 1.5, 2.0, 3.0, 4.0, 5.0], size=count, p=[0.20, 0.20, 0.25, 0.20, 0.10, 0.05])
    weight = np.where(is_graded == 1.0, graded_weights, 1.0)

    parallel_load = np.clip(rng.poisson(profile.load_lambda, size=count), 0, 14).astype(float)

    if profile.newcomer:
        # Matches v_task_features defaults: coalesce(..., 0) and coalesce(..., 1) without history.
        past_late_ratio = np.zeros(count, dtype=float)
        past_score_ratio = np.ones(count, dtype=float)
    else:
        past_late_ratio = np.round(rng.beta(profile.past_late_alpha, profile.past_late_beta, size=count), 4)
        past_score_ratio = np.round(rng.beta(profile.past_score_alpha, profile.past_score_beta, size=count), 4)

    # Smooth log-odds of missing the deadline.
    urgency = np.clip((48.0 - hours_left) / 24.0, -4.0, 4.0)
    stuck_penalty = np.where(status_rank <= 1.0, np.log1p(hours_in_status) * 0.22, 0.0)

    logit = (
        -1.80
        + 0.72 * urgency
        - 0.85 * status_rank
        + stuck_penalty
        + 0.22 * (parallel_load - 3.0)
        + 2.35 * past_late_ratio
        - 0.90 * (past_score_ratio - 0.75)
        + 0.35 * is_group
        + 0.16 * (weight - 1.5) * is_graded
        - 0.025 * (days_given - 10.0)
        + rng.normal(0.0, 0.45, size=count)
    )

    # Already overdue open tasks have very high miss probability;
    # completed tasks (DONE) reflect whether they finished before or after the deadline.
    open_overdue = (status_rank < 3.0) & (hours_left < 0.0)
    done_on_time = (status_rank == 3.0) & (hours_left >= 0.0)
    done_late = (status_rank == 3.0) & (hours_left < 0.0)

    logit = np.where(open_overdue, logit + 2.8, logit)
    logit = np.where(done_on_time, -4.5 + rng.normal(0.0, 0.3, size=count), logit)
    logit = np.where(done_late, 3.2 + rng.normal(0.0, 0.4, size=count), logit)

    prob = sigmoid(logit)
    missed_deadline = rng.binomial(1, prob).astype(int)

    return pd.DataFrame(
        {
            "days_given": days_given,
            "hours_left": hours_left,
            "status_rank": status_rank,
            "hours_in_status": hours_in_status,
            "is_group": is_group,
            "is_graded": is_graded,
            "weight": weight,
            "parallel_load": parallel_load,
            "past_late_ratio": past_late_ratio,
            "past_score_ratio": past_score_ratio,
            "missed_deadline": missed_deadline,
            "_profile": profile.name,
        }
    )


def generate_dataset(n_rows: int = N_ROWS, seed: int = RANDOM_SEED) -> pd.DataFrame:
    feature_names: list[str] = json.loads(FEATURES_PATH.read_text(encoding="utf-8"))
    rng = np.random.default_rng(seed)

    frames: list[pd.DataFrame] = []
    allocated = 0
    for idx, profile in enumerate(PROFILES):
        if idx == len(PROFILES) - 1:
            count = n_rows - allocated
        else:
            count = int(round(n_rows * profile.share))
            allocated += count
        frames.append(sample_profile_rows(profile, count, rng))

    df = pd.concat(frames, ignore_index=True)
    df = df.sample(frac=1.0, random_state=seed).reset_index(drop=True)

    # Validate strict column contract against ml/features.json.
    expected_columns = [*feature_names, "missed_deadline"]
    missing = [col for col in expected_columns if col not in df.columns]
    if missing:
        raise ValueError(f"Generated dataset is missing columns from features.json: {missing}")

    return df


def main() -> None:
    feature_names: list[str] = json.loads(FEATURES_PATH.read_text(encoding="utf-8"))
    df = generate_dataset(N_ROWS, RANDOM_SEED)

    OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    out_df = df[[*feature_names, "missed_deadline"]]
    out_df.to_csv(OUTPUT_PATH, index=False)

    total = len(out_df)
    missed = int(out_df["missed_deadline"].sum())
    on_time = total - missed

    print(f"Saved {total} rows to {OUTPUT_PATH}")
    print(f"Columns ({len(out_df.columns)}): {list(out_df.columns)}")
    print(f"Class balance: on_time(0)={on_time} ({on_time / total:.1%}), missed(1)={missed} ({missed / total:.1%})")
    print("\nMiss rate by student profile:")
    profile_stats = df.groupby("_profile")["missed_deadline"].agg(["count", "mean"])
    for name, row in profile_stats.iterrows():
        print(f"  {name:<15} n={int(row['count']):>4}  missed={row['mean']:.1%}")

    print("\nFeature summary (min / mean / max):")
    summary = out_df[feature_names].agg(["min", "mean", "max"]).T
    print(summary.to_string(float_format=lambda v: f"{v:8.2f}"))


if __name__ == "__main__":
    main()
