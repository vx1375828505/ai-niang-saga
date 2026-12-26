# Director acceptance matrix

- baseline SHA: `984836431e62ce2ae7199c4e426f01c10cbaea6b`
- candidate SHA: `2a8d7354e03139ae7c2217e264cdd4fba97df3d4`
- generated: 2026-12-25T12:33:32.339225+00:00

| case | status | detail |
|---|---|---|
| LEGACY_161_APK_PRESENT | PASS | sha256=41772e229ce9a5b7d160f8b11d2085852547085fd6cbf32e9e7c9e21483e9e23 size=124616955 errors=[] |
| LEGACY_161_PACKAGE_VERSION | PASS | package=com.aitrainer.game versionName=1.6.1 versionCode=23 |
| LEGACY_161_FIXED_SIGNATURE | PASS | certSha256=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 expected=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 |
| LEGACY_161_ENERGY4 | PASS | hasEnergy4=False expected=False |
| LEGACY_161_DIRECTOR_PAYLOAD | PASS | hasDirectorClasses=False expected=False |
| LEGACY_161_INTERNET_PERMISSION | PASS | internet=False expected=False |
| BASELINE_88_APK_PRESENT | PASS | sha256=4ce8deff7a2e15e90c14ddcde30dcac33f9b32cb487868b83df497759fbfd1ef size=124869340 errors=[] |
| BASELINE_88_PACKAGE_VERSION | PASS | package=com.aitrainer.game versionName=1.6.1 versionCode=23 |
| BASELINE_88_FIXED_SIGNATURE | PASS | certSha256=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 expected=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 |
| BASELINE_88_ENERGY4 | PASS | hasEnergy4=True expected=True |
| BASELINE_88_DIRECTOR_PAYLOAD | PASS | hasDirectorClasses=False expected=False |
| BASELINE_88_INTERNET_PERMISSION | PASS | internet=False expected=False |
| CANDIDATE_91_APK_PRESENT | PASS | sha256=5df0ee5a9c4eff0c7bc000bc780b7e592cd3dad9740d11a09897af44c58f652c size=125003932 errors=[] |
| CANDIDATE_91_PACKAGE_VERSION | PASS | package=com.aitrainer.game versionName=1.6.1 versionCode=23 |
| CANDIDATE_91_FIXED_SIGNATURE | PASS | certSha256=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 expected=3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649 |
| CANDIDATE_91_ENERGY4 | PASS | hasEnergy4=True expected=True |
| CANDIDATE_91_DIRECTOR_PAYLOAD | PASS | hasDirectorClasses=True expected=True |
| CANDIDATE_91_INTERNET_PERMISSION | PASS | internet=True expected=True |
| RELEASE_VERSION_BUMP | FAIL | candidate still ships versionName 1.6.1 / versionCode 23, same as the published release |
| RELEASE_ATTACHMENT | FAIL | no new GitHub Release attachment for the director candidate; latest published asset remains v1.6.1 |
| BASELINE_SRC_VERSION_PIN | PASS | versionName=1.6.1 versionCode=23 |
| BASELINE_SRC_BASELINE_NO_DIRECTOR | PASS | baseline must stay on presets: no director package and no INTERNET permission |
| BASELINE_SRC_BASELINE_ENERGY4 | PASS | merged #88 baseline must ship art/vfx/energy4.png |
| CANDIDATE_SRC_VERSION_PIN | PASS | versionName=1.6.1 versionCode=23 |
| CANDIDATE_SRC_DIRECTOR_PACKAGE | PASS | director sources present on candidate SHA |
| CANDIDATE_SRC_DEFAULT_OFF | PASS | DirectorConfig.enabled defaults to false |
| CANDIDATE_SRC_COST_WARNING | PASS | settings copy warns that the player pays for their own API |
| CANDIDATE_SRC_INTERNET_PERMISSION | PASS | candidate declares INTERNET for player API and market lookup |
| CANDIDATE_SRC_DUAL_LOG_FILES | PASS | run log and error log use separate files |
| CANDIDATE_SRC_DIALOGUE_NO_ENGINE | PASS | dialogue channel has no registry write path |
| CANDIDATE_SRC_PLAYER_FIELD_REJECT | PASS | engine rejects player field writes |
| CANDIDATE_SRC_BATTLE_EVENTS_IN_RUNLOG | PASS | game loop must write battle start/actions/hits/outcomes into the director run log |
| CANDIDATE_SRC_STORY_NODE_REGISTRY | PASS | future story nodes need trigger/lines/branches and missing-module error logging |
| CANDIDATE_SRC_PLAYER_STATUS_DIALOGUE | PASS | independent player status/exception query dialogue is required |
| CANDIDATE_SRC_ENEMY_DIALOGUE_TAKEOVER | PASS | enemy/story battle dialogue takeover is required |
| CANDIDATE_SRC_ENEMY_REGISTRY_COVERAGE | PASS | enemy catalog must cover normal, wild, boss and story foes |
| CANDIDATE_SRC_MOVE_WEIGHT_STRENGTH | PASS | raising moveWeight must be rejected when it lowers the pool expected power |
| CANDIDATE_SRC_CLEARTEXT_FLAG | WARN | usesCleartextTraffic=true; settings warn on remote plaintext HTTP |
| UNIT_BASELINE_CORE | BLOCKED | unit tests not requested |
| UNIT_CANDIDATE_CORE | BLOCKED | unit tests not requested |
| BASELINE_EMU_DEVICE | BLOCKED | no adb device; /dev/kvm=missing |
| BASELINE_EMU_INSTALL | BLOCKED | no adb device; /dev/kvm=missing |
| BASELINE_EMU_LAUNCH_SKIP | BLOCKED | no adb device; /dev/kvm=missing |
| BASELINE_EMU_SETTINGS | BLOCKED | no adb device; /dev/kvm=missing |
| BASELINE_EMU_SAVE_LOAD | BLOCKED | no adb device; /dev/kvm=missing |
| BASELINE_EMU_DIRECTOR_DEFAULT_OFF | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_DEVICE | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_INSTALL | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_LAUNCH_SKIP | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_SETTINGS | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_SAVE_LOAD | BLOCKED | no adb device; /dev/kvm=missing |
| CANDIDATE_EMU_DIRECTOR_DEFAULT_OFF | BLOCKED | no adb device; /dev/kvm=missing |
| TRUE_DEVICE | NOT_RUN | physical device install, overlay upgrade, frame rate and touch were not tested |
| DIRECTOR_FAULT_RUNTIME | BLOCKED | offline / bad model / dialogue privilege cases need a live emulator or device plus the mock API |
