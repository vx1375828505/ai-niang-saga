#!/usr/bin/env python3
"""Read-only source audit for director release acceptance. Missing features fail closed."""

from __future__ import annotations

import json
import re
from pathlib import Path


def _read(path: Path) -> str:
    return path.read_text(encoding="utf-8") if path.is_file() else ""


def _exists(root: Path, rel: str) -> bool:
    return (root / rel).is_file()


def audit_source(root: Path, expect_director: bool) -> dict:
    root = root.resolve()
    game = root / "core/src/main/kotlin/com/aitrainer/game/AiTrainerGame.kt"
    registry = root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorRegistry.kt"
    runtime = root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorRuntime.kt"
    manifest = root / "android/src/main/AndroidManifest.xml"
    zh = root / "content/lang/zh-Hans.json"
    gradle = root / "android/build.gradle"

    game_text = _read(game)
    registry_text = _read(registry)
    runtime_text = _read(runtime)
    manifest_text = _read(manifest)
    zh_text = _read(zh)
    gradle_text = _read(gradle)

    version_name = None
    version_code = None
    match = re.search(r"versionName\s+'([^']+)'", gradle_text)
    if match:
        version_name = match.group(1)
    match = re.search(r"versionCode\s+(\d+)", gradle_text)
    if match:
        version_code = int(match.group(1))

    director_present = _exists(root, "core/src/main/kotlin/com/aitrainer/game/director/DirectorEngine.kt")
    checks = []

    def add(case_id: str, ok: bool, detail: str, required: bool = True) -> None:
        if not required:
            status = "PASS" if ok else "INFO"
        elif ok:
            status = "PASS"
        else:
            status = "FAIL"
        checks.append({"id": case_id, "status": status, "detail": detail})

    add(
        "SRC_VERSION_PIN",
        version_name is not None and version_code is not None,
        f"versionName={version_name} versionCode={version_code}",
    )

    if not expect_director:
        add(
            "SRC_BASELINE_NO_DIRECTOR",
            not director_present and "INTERNET" not in manifest_text,
            "baseline must stay on presets: no director package and no INTERNET permission",
        )
        add(
            "SRC_BASELINE_ENERGY4",
            _exists(root, "art/vfx/energy4.png"),
            "merged #88 baseline must ship art/vfx/energy4.png",
        )
        return {"root": str(root), "expectDirector": False, "checks": checks}

    add("SRC_DIRECTOR_PACKAGE", director_present, "director sources present on candidate SHA")
    add(
        "SRC_DEFAULT_OFF",
        "val enabled: Boolean = false" in _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorConfig.kt"),
        "DirectorConfig.enabled defaults to false",
    )
    add(
        "SRC_COST_WARNING",
        "director.costWarn" in zh_text and "Your own API pays" in _read(root / "content/lang/en.json"),
        "settings copy warns that the player pays for their own API",
    )
    add(
        "SRC_INTERNET_PERMISSION",
        "android.permission.INTERNET" in manifest_text,
        "candidate declares INTERNET for player API and market lookup",
    )
    add(
        "SRC_DUAL_LOG_FILES",
        'RUN_LOG_FILE = "director-run.jsonl"' in runtime_text
        and 'ERROR_LOG_FILE = "director-error.jsonl"' in runtime_text,
        "run log and error log use separate files",
    )
    add(
        "SRC_DIALOGUE_NO_ENGINE",
        "class DirectorDialogue" in runtime_text and "applyChangeSet" not in runtime_text.split("class DirectorDialogue", 1)[-1][:2500],
        "dialogue channel has no registry write path",
    )
    add(
        "SRC_PLAYER_FIELD_REJECT",
        "PLAYER_FIELD_FORBIDDEN" in _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorEngine.kt"),
        "engine rejects player field writes",
    )

    events_text = _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorEvents.kt")
    writes_battle_events = (
        "recordBattleStarted" in game_text
        and "recordBattleTurn" in game_text
        and "recordBattleEnded" in game_text
        and "BATTLE_STARTED" in events_text
        and "BATTLE_ACTION" in events_text
        and "BATTLE_ENDED" in events_text
    )
    add(
        "SRC_BATTLE_EVENTS_IN_RUNLOG",
        writes_battle_events,
        "game loop must write battle start/actions/hits/outcomes into the director run log",
    )

    story_text = _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorStory.kt")
    add(
        "SRC_STORY_NODE_REGISTRY",
        "data class StoryNode" in story_text
        and "requiredModules" in story_text
        and "storyNodeById" in game_text
        and "STORY_MODULE_MISSING" in _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorLogs.kt"),
        "future story nodes need trigger/lines/branches and missing-module error logging",
    )

    add(
        "SRC_PLAYER_STATUS_DIALOGUE",
        "fun directorAsk" in game_text and "playerQueryAsync" in game_text and "statusSummary" in game_text,
        "independent player status/exception query dialogue is required",
    )

    add(
        "SRC_ENEMY_DIALOGUE_TAKEOVER",
        "hostileDialogueAsync" in game_text,
        "enemy/story battle dialogue takeover is required",
    )

    catalog_text = _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorEnemyCatalog.kt")
    add(
        "SRC_ENEMY_REGISTRY_COVERAGE",
        "normal:" in catalog_text and "wild:" in catalog_text and "boss:" in catalog_text and "story:" in catalog_text,
        "enemy catalog must cover normal, wild, boss and story foes",
    )

    engine_text = _read(root / "core/src/main/kotlin/com/aitrainer/game/director/DirectorEngine.kt")
    add(
        "SRC_MOVE_WEIGHT_STRENGTH",
        "expectedPower" in engine_text and "WEAKENING_FORBIDDEN" in engine_text and "UNKNOWN_MOVE" in engine_text,
        "raising moveWeight must be rejected when it lowers the pool expected power",
    )

    add(
        "SRC_CLEARTEXT_FLAG",
        'usesCleartextTraffic="true"' not in manifest_text,
        "candidate currently allows cleartext HTTP; report as a release risk if present",
        required=False,
    )
    if 'usesCleartextTraffic="true"' in manifest_text:
        checks[-1]["status"] = "WARN"
        checks[-1]["detail"] = "usesCleartextTraffic=true; settings warn on remote plaintext HTTP"

    return {
        "root": str(root),
        "expectDirector": True,
        "versionName": version_name,
        "versionCode": version_code,
        "checks": checks,
    }


def main() -> None:
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--expect-director", action="store_true")
    args = parser.parse_args()
    print(json.dumps(audit_source(args.root, args.expect_director), ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
