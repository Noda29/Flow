"""Generate a synthetic dataset matching v_task_features (v2, 15 features) and ml/features.json.

The data is SYNTHETIC: FLOW has no real student history yet. To keep it realistic, the base distributions are
calibrated on the Open University Learning Analytics Dataset (OULAD, Kuzilek et al. 2017, Scientific Data 4:170171,
https://analyse.kmi.open.ac.uk/open_dataset, licence CC BY 4.0). The OULAD numbers below were computed with
ml/benchmark_oulad.py (section "calibration" of reports/oulad_benchmark.json) on Tutor Marked Assessments (TMA, the
closest analogue of a teacher-graded FLOW task) of students who never withdrew from the module:

    OULAD_TMA_MISSED_RATE        0.325   late OR never submitted by the deadline (banked results excluded)
    OULAD_PAST_LATE              mean 0.242, share of zeros 0.628 (strongly zero-inflated, U-shaped)
    OULAD_PAST_SCORE             Beta(4.64, 1.62), mean 0.741
    OULAD_TMA_WEIGHTS            weight / 10 binned to 0.5 in [1, 3.5] -> TMA_WEIGHT_PROBS
    OULAD_MISS_BY_PAST_LATE      0.17 / 0.38 / 0.56 / 0.79 / 0.87 for past_late in 0 / (0,.25] / ... / (.75,1]
    OULAD_ENGAGEMENT_ODDS_RATIO  6.6: odds of missing with < 25 % active VLE days in the 14 days before the deadline
                                 vs >= 50 %, all non-exam work (OULAD has no attendance; VLE activity is the proxy)

What OULAD cannot calibrate (no such data there) stays an explicit assumption: status_rank, hours_in_status,
rework_count (no review cycle), is_group, the college timetable (LESSONS_PER_DAY) and attendance marks themselves.
"""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path

import numpy as np
import pandas as pd

RANDOM_SEED = 42
N_ROWS = 25_000

ML_DIR = Path(__file__).resolve().parent
FEATURES_PATH = ML_DIR / "features.json"
OUTPUT_PATH = ML_DIR / "data" / "synthetic_tasks.csv"

# --- OULAD calibration targets (see the module docstring for the source) -------------------------------------------
OULAD_TMA_MISSED_RATE = 0.325
OULAD_PAST_LATE_MEAN = 0.242
OULAD_PAST_LATE_ZERO_SHARE = 0.628
OULAD_PAST_SCORE_MEAN = 0.741
OULAD_MISS_BY_PAST_LATE = (0.17, 0.38, 0.56, 0.79, 0.87)
OULAD_ENGAGEMENT_ODDS_RATIO = 6.6
TMA_WEIGHTS = (1.0, 1.5, 2.0, 2.5, 3.0, 3.5)
TMA_WEIGHT_PROBS = (0.34, 0.06, 0.34, 0.14, 0.10, 0.02)

# --- FLOW assumptions (no public source) ----------------------------------------------------------------------------
LESSONS_PER_DAY = 2.2  # ~3 pairs a day, 5 days a week: 3 * 5 / 7
MARKED_LESSONS_14D = 15.0  # lessons with an attendance mark in two weeks (not every pair is marked)
ABSENT_SHARE_OF_MISSED = 0.75  # the rest of "not present" marks are LATE / EXCUSED
NO_MARKS_SHARE = 0.08  # students without attendance marks in the window: the view returns the default 1.0
NO_COURSE_HISTORY_SHARE = 0.20  # first graded work in this course: course_past_score_ratio = past_score_ratio
# Intercept of the log-odds, tuned so the overall miss rate matches OULAD_TMA_MISSED_RATE (printed by main()).
LOGIT_INTERCEPT = -2.00


@dataclass(frozen=True)
class StudentProfile:
    name: str
    share: float
    past_late_zero: float  # probability of a clean record (past_late_ratio = 0), OULAD is zero-inflated
    past_late_alpha: float
    past_late_beta: float
    past_score_alpha: float
    past_score_beta: float
    attendance_alpha: float
    attendance_beta: float
    rework_lambda: float
    load_lambda: float
    status_probs: tuple[float, float, float, float]  # TODO, IN_PROGRESS, SUBMITTED, DONE
    progress_center: float  # fraction of days_given already elapsed
    progress_spread: float
    newcomer: bool = False


PROFILES: tuple[StudentProfile, ...] = (
    StudentProfile(
        name="disciplined",
        share=0.25,
        past_late_zero=0.90,
        past_late_alpha=1.0,
        past_late_beta=4.0,
        past_score_alpha=9.0,
        past_score_beta=1.8,
        attendance_alpha=20.0,
        attendance_beta=1.2,
        rework_lambda=0.10,
        load_lambda=2.0,
        status_probs=(0.18, 0.34, 0.28, 0.20),
        progress_center=0.45,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="average",
        share=0.30,
        past_late_zero=0.70,
        past_late_alpha=2.0,
        past_late_beta=1.8,
        past_score_alpha=5.0,
        past_score_beta=1.8,
        attendance_alpha=9.0,
        attendance_beta=1.6,
        rework_lambda=0.25,
        load_lambda=3.5,
        status_probs=(0.30, 0.36, 0.20, 0.14),
        progress_center=0.62,
        progress_spread=0.25,
    ),
    StudentProfile(
        name="procrastinator",
        share=0.20,
        past_late_zero=0.15,
        past_late_alpha=3.5,
        past_late_beta=1.3,
        past_score_alpha=3.2,
        past_score_beta=1.9,
        attendance_alpha=4.5,
        attendance_beta=2.2,
        rework_lambda=0.45,
        load_lambda=3.8,
        status_probs=(0.48, 0.30, 0.12, 0.10),
        progress_center=0.88,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="overloaded",
        share=0.15,
        past_late_zero=0.50,
        past_late_alpha=2.4,
        past_late_beta=2.0,
        past_score_alpha=4.6,
        past_score_beta=1.7,
        attendance_alpha=7.0,
        attendance_beta=1.8,
        rework_lambda=0.35,
        load_lambda=7.5,
        status_probs=(0.38, 0.35, 0.15, 0.12),
        progress_center=0.76,
        progress_spread=0.22,
    ),
    StudentProfile(
        name="newcomer",
        share=0.10,
        past_late_zero=1.0,
        past_late_alpha=1.0,
        past_late_beta=1.0,
        past_score_alpha=1.0,
        past_score_beta=1.0,
        attendance_alpha=8.0,
        attendance_beta=1.5,
        rework_lambda=0.25,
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
    # OULAD TMA weights (weight / 10, binned); ungraded and personal tasks have weight 1 in the view.
    graded_weights = rng.choice(TMA_WEIGHTS, size=count, p=TMA_WEIGHT_PROBS)
    weight = np.where(is_graded == 1.0, graded_weights, 1.0)

    parallel_load = np.clip(rng.poisson(profile.load_lambda, size=count), 0, 14).astype(float)

    if profile.newcomer:
        # Matches v_task_features defaults: coalesce(..., 0) and coalesce(..., 1) without history.
        past_late_ratio = np.zeros(count, dtype=float)
        past_score_ratio = np.ones(count, dtype=float)
        course_past_score_ratio = np.ones(count, dtype=float)
    else:
        clean = rng.random(count) < profile.past_late_zero
        late = rng.beta(profile.past_late_alpha, profile.past_late_beta, size=count)
        past_late_ratio = np.round(np.where(clean, 0.0, late), 4)
        past_score_ratio = np.round(rng.beta(profile.past_score_alpha, profile.past_score_beta, size=count), 4)
        # The same student in this course: close to the overall ratio, but some subjects are harder than others.
        in_course = np.clip(past_score_ratio + rng.normal(0.0, 0.10, size=count), 0.0, 1.0)
        no_course_history = rng.random(count) < NO_COURSE_HISTORY_SHARE
        course_past_score_ratio = np.round(np.where(no_course_history, past_score_ratio, in_course), 4)

    # Attendance (V20 marks). Without marks in the window the view returns 1.0 and no absences.
    no_marks = rng.random(count) < (0.5 if profile.newcomer else NO_MARKS_SHARE)
    attendance = rng.beta(profile.attendance_alpha, profile.attendance_beta, size=count)
    attendance_rate_30d = np.round(np.where(no_marks, 1.0, attendance), 4)
    marked_14d = rng.poisson(MARKED_LESSONS_14D, size=count)
    absent_p = np.clip((1.0 - attendance_rate_30d) * ABSENT_SHARE_OF_MISSED, 0.0, 1.0)
    recent_absent_count = np.where(no_marks, 0, rng.binomial(marked_14d, absent_p)).astype(float)

    # Work sent back by the teacher: only reviewed work that has been started can come back.
    reviewed = (is_graded == 1.0) | (is_group == 1.0)
    rework_count = np.where(
        reviewed & (status_rank >= 1.0),
        np.clip(rng.poisson(profile.rework_lambda, size=count), 0, 4),
        0,
    ).astype(float)

    # Lessons of the group until the deadline (0 once it has passed).
    days_left = np.maximum(hours_left, 0.0) / 24.0
    lessons_until_deadline = np.where(
        hours_left > 0.0, rng.poisson(LESSONS_PER_DAY * days_left), 0
    ).astype(float)
    lesson_density = np.where(days_left > 0.5, lessons_until_deadline / np.maximum(days_left, 0.5), LESSONS_PER_DAY)

    # Smooth log-odds of missing the deadline.
    urgency = np.clip((48.0 - hours_left) / 24.0, -4.0, 4.0)
    stuck_penalty = np.where(status_rank <= 1.0, np.log1p(hours_in_status) * 0.22, 0.0)
    open_work = status_rank <= 2.0

    logit = (
        LOGIT_INTERCEPT
        + 0.72 * urgency
        - 0.85 * status_rank
        + stuck_penalty
        + 0.22 * (parallel_load - 3.0)
        # OULAD: miss rate climbs from 0.17 to 0.87 across past_late_ratio bins (~+3.4 log-odds over [0, 1]);
        # the coefficient is larger here because status and time effects already absorb part of the spread.
        + 4.60 * past_late_ratio
        - 0.50 * (past_score_ratio - OULAD_PAST_SCORE_MEAN)
        - 1.40 * (course_past_score_ratio - OULAD_PAST_SCORE_MEAN)
        # Engagement: attendance 0.6 vs 0.95 plus the matching absences gives an odds ratio of ~5, the same order
        # as OULAD_ENGAGEMENT_ODDS_RATIO (OULAD's 6.6 also contains students drifting towards withdrawal).
        + 2.40 * (0.88 - attendance_rate_30d)
        + 0.15 * np.minimum(recent_absent_count, 8.0)
        + 0.45 * rework_count * open_work
        + 0.25 * np.clip(lesson_density - LESSONS_PER_DAY, -2.0, 3.0)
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
            "attendance_rate_30d": attendance_rate_30d,
            "recent_absent_count": recent_absent_count,
            "rework_count": rework_count,
            "lessons_until_deadline": lessons_until_deadline,
            "course_past_score_ratio": course_past_score_ratio,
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
    extra = [col for col in df.columns if col not in expected_columns and not col.startswith("_")]
    if extra:
        raise ValueError(f"Generated dataset has columns that are not in features.json: {extra}")

    return df


def calibration_report(df: pd.DataFrame) -> dict[str, dict[str, float]]:
    """Synthetic vs OULAD on the statistics the generator is calibrated to."""
    history = df[df["_profile"] != "newcomer"]
    graded = df[df["is_graded"] == 1.0]
    bins = pd.cut(history["past_late_ratio"], [-0.01, 0.0, 0.25, 0.5, 0.75, 1.0])
    miss_by_late = history.groupby(bins, observed=False)["missed_deadline"].mean().tolist()
    low = df[df["attendance_rate_30d"] < 0.75]["missed_deadline"].mean()
    high = df[df["attendance_rate_30d"] >= 0.9]["missed_deadline"].mean()
    odds_ratio = (low / (1 - low)) / (high / (1 - high))
    weights = graded["weight"].value_counts(normalize=True).reindex(TMA_WEIGHTS, fill_value=0.0)
    return {
        "missed_rate": {"synthetic": df["missed_deadline"].mean(), "oulad": OULAD_TMA_MISSED_RATE},
        "past_late_mean": {"synthetic": history["past_late_ratio"].mean(), "oulad": OULAD_PAST_LATE_MEAN},
        "past_late_zero_share": {
            "synthetic": (history["past_late_ratio"] == 0).mean(),
            "oulad": OULAD_PAST_LATE_ZERO_SHARE,
        },
        "past_score_mean": {"synthetic": history["past_score_ratio"].mean(), "oulad": OULAD_PAST_SCORE_MEAN},
        **{
            f"miss_by_past_late_bin_{i}": {"synthetic": s, "oulad": o}
            for i, (s, o) in enumerate(zip(miss_by_late, OULAD_MISS_BY_PAST_LATE))
        },
        "engagement_odds_ratio": {"synthetic": odds_ratio, "oulad": OULAD_ENGAGEMENT_ODDS_RATIO},
        **{
            f"weight_share_{w}": {"synthetic": weights[w], "oulad": p}
            for w, p in zip(TMA_WEIGHTS, TMA_WEIGHT_PROBS)
        },
    }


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

    print("\nCalibration vs OULAD (synthetic / oulad):")
    for name, pair in calibration_report(df).items():
        print(f"  {name:<28} {pair['synthetic']:7.3f} / {pair['oulad']:7.3f}")

    print("\nFeature summary (min / mean / max):")
    summary = out_df[feature_names].agg(["min", "mean", "max"]).T
    print(summary.to_string(float_format=lambda v: f"{v:8.2f}"))


if __name__ == "__main__":
    main()
