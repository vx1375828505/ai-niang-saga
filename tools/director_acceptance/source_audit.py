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

    # Auto-run on map/battle end is not the same as writing battle events into RunLog.
    writes_battle_events = bool(re.search(r"runLog|director-run|RunLog", game_text))
    add(
        "SRC_BATTLE_EVENTS_IN_RUNLOG",
        writes_battle_events,
        "game loop must write battle start/actions/hits/outcomes into the director run log",
    )

    story_ids = re.findall(r'id = "(story\.[^"]+)"', registry_text)
    add(
        "SRC_STORY_NODE_REGISTRY",
        any(item != "story.encounterIntensity" for item in story_ids) or "storyNodes" in registry_text,
        f"story registry entries={story_ids or ['<none>']}; future nodes/branches required",
    )

    status_entry = bool(re.search(r"directorStatus|playerStatusTalk|director\.statusTalk|异常查询", game_text))
    add(
        "SRC_PLAYER_STATUS_DIALOGUE",
        status_entry,
        "independent player status/exception query dialogue is required",
    )

    enemy_takeover = bool(re.search(r"enemyTalk|bossTalk|directorFoeTalk|battleTalk", game_text))
    add(
        "SRC_ENEMY_DIALOGUE_TAKEOVER",
        enemy_takeover,
        "current talk path is non-quest NPC flavour only; enemy/story battle dialogue takeover is missing",
    )

    enemy_templates = re.findall(r'id = "(enemy\.[^"]+)"', registry_text)
    covers_wild = bool(re.search(r"wild|ordinary|normalEnemy", registry_text))
    covers_named_boss = bool(re.search(r"altman|jensen|unitId = \"(?!\*)", registry_text))
    add(
        "SRC_ENEMY_REGISTRY_COVERAGE",
        covers_wild and covers_named_boss,
        f"enemy registry ids={enemy_templates}; ordinary enemies, named bosses and story foes are not listed",
    )

    battle_engine = _read(root / "core/src/main/kotlin/com/aitrainer/game/battle/BattleEngine.kt")
    move_weight_safe = (
        "enemy.moveWeight" in registry_text
        and "weightOf" in battle_engine
        and bool(re.search(r"moveWeight[\s\S]{0,400}(pw|movePower|skillPower)", registry_text))
    )
    add(
        "SRC_MOVE_WEIGHT_STRENGTH",
        move_weight_safe,
        "moveWeight can be raised for any move id; the registry does not check that the weighted move is stronger",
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
