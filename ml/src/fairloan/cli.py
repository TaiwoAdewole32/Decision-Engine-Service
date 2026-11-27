"""Command line entry point: ``fairloan download`` and ``fairloan train``."""

from __future__ import annotations

import argparse
import json
from pathlib import Path

from fairloan import features, hmda
from fairloan.train import TrainConfig, log_to_mlflow, train

ML_ROOT = Path(__file__).resolve().parents[2]


def _common(p: argparse.ArgumentParser) -> None:
    p.add_argument("--state", default="DE", help="Two-letter state code (default: DE, a small file)")
    p.add_argument("--year", type=int, default=2023)
    p.add_argument("--data-dir", type=Path, default=ML_ROOT / "data")


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(prog="fairloan")
    sub = parser.add_subparsers(dest="command", required=True)

    _common(sub.add_parser("download", help="Download one state-year of HMDA decisions"))

    t = sub.add_parser("train", help="Train the baseline model and write the artifact")
    _common(t)
    t.add_argument("--out", type=Path, default=ML_ROOT / "artifacts" / "baseline")
    t.add_argument(
        "--mlflow-uri",
        help="Log the run to MLflow: a local store such as sqlite:///mlflow.db, or a server such as http://localhost:5000",
    )

    args = parser.parse_args(argv)
    raw_file = hmda.download(args.state, args.year, args.data_dir)
    if args.command == "download":
        print(raw_file)
        return 0

    table = features.build(hmda.load_raw(raw_file))
    bundle = train(table, dataset_name=f"hmda-{args.state.lower()}-{args.year}", config=TrainConfig())
    path = bundle.save(args.out)
    if args.mlflow_uri:
        print("mlflow run:", log_to_mlflow(bundle, args.mlflow_uri))
    print(f"saved {path}")
    print(json.dumps({"model_version": bundle.version, **bundle.metadata["metrics"]}, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
