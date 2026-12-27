#!/usr/bin/env python3
"""Independent APK / source acceptance runner for the AI director release candidate."""

from __future__ import annotations

import argparse
import json
import os
import subprocess
from datetime import datetime, timezone
from pathlib import Path

from emulator_flow import run_emulator_cases
from inspect_apk import FIXED_RELEASE_CERT_SHA256, inspect_apk
from source_audit import audit_source

SECRET_MARKERS = ("api_key", "apikey", "authorization", "bearer ", "sk-")


def redact(text: str) -> str:
    lowered = text.lower()
    if any(marker in lowered for marker in SECRET_MARKERS):
        return "[redacted-possible-secret]"
    return text


def case(case_id: str, status: str, detail: str, **extra) -> dict:
    row = {"id": case_id, "status": status, "detail": redact(detail)}
    row.update(extra)
    return row


def apk_cases(prefix: str, info: dict, expect_director: bool, expect_energy4: bool) -> list[dict]:
    rows = []
    rows.append(
        case(
            f"{prefix}_APK_PRESENT",
            "PASS" if info.get("exists") and not info.get("errors") else "FAIL",
            f"sha256={info.get('sha256')} size={info.get('size')} errors={info.get('errors')}",
        )
    )
    rows.append(
        case(
            f"{prefix}_PACKAGE_VERSION",
            "PASS"
            if info.get("package") == "com.aitrainer.game"
            and info.get("versionName") == "1.6.1"
            and str(info.get("versionCode")) == "23"
            else "FAIL",
            f"package={info.get('package')} versionName={info.get('versionName')} versionCode={info.get('versionCode')}",
        )
    )
    rows.append(
        case(
            f"{prefix}_FIXED_SIGNATURE",
            "PASS" if info.get("fixedReleaseCert") else "FAIL",
            f"certSha256={info.get('certSha256')} expected={FIXED_RELEASE_CERT_SHA256}",
        )
    )
    rows.append(
        case(
            f"{prefix}_ENERGY4",
            "PASS" if bool(info.get("hasEnergy4")) == expect_energy4 else "FAIL",
            f"hasEnergy4={info.get('hasEnergy4')} expected={expect_energy4}",
        )
    )
    rows.append(
        case(
            f"{prefix}_DIRECTOR_PAYLOAD",
            "PASS" if bool(info.get("hasDirectorClasses")) == expect_director else "FAIL",
            f"hasDirectorClasses={info.get('hasDirectorClasses')} expected={expect_director}",
        )
    )
    internet = "android.permission.INTERNET" in (info.get("permissions") or [])
    rows.append(
        case(
            f"{prefix}_INTERNET_PERMISSION",
            "PASS" if internet == expect_director else "FAIL",
            f"internet={internet} expected={expect_director}",
        )
    )
    return rows


def run_gradle_tests(root: Path, tests: str, log_path: Path) -> dict:
    gradle = os.environ.get("GRADLE_BIN", "gradle")
    java_home = os.environ.get("JAVA_HOME", "")
    env = os.environ.copy()
    if java_home:
        env["JAVA_HOME"] = java_home
        env["PATH"] = f"{java_home}/bin:" + env.get("PATH", "")
    cmd = [gradle, ":core:test", "-q"]
    if tests != "*":
        cmd.extend(["--tests", tests])
    proc = subprocess.run(cmd, cwd=root, text=True, capture_output=True, env=env)
    log_path.write_text((proc.stdout or "") + (proc.stderr or ""), encoding="utf-8")
    return {
        "cmd": cmd,
        "cwd": str(root),
        "returncode": proc.returncode,
        "log": str(log_path),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--legacy-apk", type=Path, required=True)
    parser.add_argument("--baseline-apk", type=Path, required=True)
    parser.add_argument("--candidate-apk", type=Path, required=True)
    parser.add_argument("--baseline-src", type=Path, required=True)
    parser.add_argument("--candidate-src", type=Path, required=True)
    parser.add_argument("--baseline-sha", required=True)
    parser.add_argument("--candidate-sha", required=True)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--run-unit-tests", action="store_true")
    parser.add_argument("--run-emulator", action="store_true")
    args = parser.parse_args()

    out = args.out
    out.mkdir(parents=True, exist_ok=True)
    matrix: list[dict] = []

    legacy = inspect_apk(args.legacy_apk)
    baseline = inspect_apk(args.baseline_apk)
    candidate = inspect_apk(args.candidate_apk)
    (out / "apk-legacy.json").write_text(json.dumps(legacy, indent=2), encoding="utf-8")
    (out / "apk-baseline.json").write_text(json.dumps(baseline, indent=2), encoding="utf-8")
    (out / "apk-candidate.json").write_text(json.dumps(candidate, indent=2), encoding="utf-8")

    matrix.extend(apk_cases("LEGACY_161", legacy, expect_director=False, expect_energy4=False))
    matrix.extend(apk_cases("BASELINE_88", baseline, expect_director=False, expect_energy4=True))
    matrix.extend(apk_cases("CANDIDATE_91", candidate, expect_director=True, expect_energy4=True))

    same_version = (
        legacy.get("versionName") == candidate.get("versionName")
        and str(legacy.get("versionCode")) == str(candidate.get("versionCode"))
    )
    matrix.append(
        case(
            "RELEASE_VERSION_BUMP",
            "FAIL" if same_version else "PASS",
            "candidate still ships versionName 1.6.1 / versionCode 23, same as the published release",
        )
    )
    matrix.append(
        case(
            "RELEASE_ATTACHMENT",
            "FAIL",
            "no new GitHub Release attachment for the director candidate; latest published asset remains v1.6.1",
        )
    )

    baseline_audit = audit_source(args.baseline_src, expect_director=False)
    candidate_audit = audit_source(args.candidate_src, expect_director=True)
    (out / "source-baseline.json").write_text(json.dumps(baseline_audit, indent=2), encoding="utf-8")
    (out / "source-candidate.json").write_text(json.dumps(candidate_audit, indent=2), encoding="utf-8")
    for row in baseline_audit["checks"]:
        matrix.append(case(f"BASELINE_{row['id']}", row["status"], row["detail"]))
    for row in candidate_audit["checks"]:
        matrix.append(case(f"CANDIDATE_{row['id']}", row["status"], row["detail"]))

    if args.run_unit_tests:
        base_test = run_gradle_tests(args.baseline_src, "*", out / "unit-baseline-core.log")
        matrix.append(
            case(
                "UNIT_BASELINE_CORE",
                "PASS" if base_test["returncode"] == 0 else "FAIL",
                f"gradle :core:test rc={base_test['returncode']} log={base_test['log']}",
            )
        )
        cand_test = run_gradle_tests(args.candidate_src, "*", out / "unit-candidate-core.log")
        matrix.append(
            case(
                "UNIT_CANDIDATE_CORE",
                "PASS" if cand_test["returncode"] == 0 else "FAIL",
                f"gradle :core:test rc={cand_test['returncode']} log={cand_test['log']}",
            )
        )
    else:
        matrix.append(case("UNIT_BASELINE_CORE", "BLOCKED", "unit tests not requested"))
        matrix.append(case("UNIT_CANDIDATE_CORE", "BLOCKED", "unit tests not requested"))

    if args.run_emulator:
        for row in run_emulator_cases(args.baseline_apk, out / "emu-baseline", "baseline"):
            matrix.append(case(f"BASELINE_{row['id']}", row["status"], row["detail"]))
        for row in run_emulator_cases(args.candidate_apk, out / "emu-candidate", "candidate"):
            matrix.append(case(f"CANDIDATE_{row['id']}", row["status"], row["detail"]))
    else:
        matrix.append(case("EMU_API33_API35", "BLOCKED", "emulator run not requested"))

    matrix.append(
        case(
            "TRUE_DEVICE",
            "NOT_RUN",
            "physical device install, overlay upgrade, frame rate and touch were not tested",
        )
    )
    matrix.append(
        case(
            "DIRECTOR_FAULT_RUNTIME",
            "BLOCKED",
            "offline / bad model / dialogue privilege cases need a live emulator or device plus the mock API",
        )
    )

    summary = {
        "generatedAt": datetime.now(timezone.utc).isoformat(),
        "baselineSha": args.baseline_sha,
        "candidateSha": args.candidate_sha,
        "counts": {},
        "matrix": matrix,
    }
    for row in matrix:
        summary["counts"][row["status"]] = summary["counts"].get(row["status"], 0) + 1

    (out / "matrix.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8")
    lines = [
        "# Director acceptance matrix",
        "",
        f"- baseline SHA: `{args.baseline_sha}`",
        f"- candidate SHA: `{args.candidate_sha}`",
        f"- generated: {summary['generatedAt']}",
        "",
        "| case | status | detail |",
        "|---|---|---|",
    ]
    for row in matrix:
        detail = row["detail"].replace("|", "/")
        lines.append(f"| {row['id']} | {row['status']} | {detail} |")
    (out / "matrix.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(json.dumps(summary["counts"], ensure_ascii=False))
    failed = summary["counts"].get("FAIL", 0)
    raise SystemExit(1 if failed else 0)


if __name__ == "__main__":
    main()
