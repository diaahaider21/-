# TEST_REPORT.md — AL-FIRQAH AL-MUJAWWALAH (Phases 6 & 8)

## Automated & Static Verification Status

| Check | Status | Notes |
| --- | --- | --- |
| Kotlin / Gradle Compilation (`./gradlew compileDebugKotlin`) | **Not Executed** | JDK 17, Gradle, and Android SDK are not installed in this container. |
| JUnit Test Execution (`./gradlew testDebugUnitTest`) | **Not Executed** | 7 test suites ready under `app/src/test/`: `ArabicTextShaperTest`, `PathfindingTest`, `DamageSystemTest`, `EconomyAndQueueTest`, `FogOfWarAndAITest`, `FactionAndModesTest`, `Phase6And8VerificationTest`. |
| Android Emulator Launch & Gameplay Verification | **Not Executed** | No `adb` or Android Emulator available in this container. |
| Synthesized PCM WAV Audio Verification (`python3 wave`) | **Verified** | All 11 audio assets in `app/src/main/assets/audio/` (`ui_click.wav`, `unit_select.wav`, `order_ack.wav`, `rifle_fire.wav`, `cannon_fire.wav`, `explosion.wav`, `build_complete.wav`, `alert_low_power.wav`, `victory.wav`, `defeat.wav`, `ambient_battle.wav`) verified as valid 22050 Hz 16-bit mono PCM WAV files. |
| JSON & Bilingual Localization Cross-Reference (`python3`) | **Verified** | `units.json` (28 units), all 8 map JSONs, 4 Noto Sans / Noto Sans Arabic TTF fonts, and all 143 AR/EN localization keys + 68 direct + 55 dynamic Kotlin/data key lookups verified with zero missing keys. |

## Phase 6 & 8 Device / Emulator Verification Checklist
1. **Match Save & Load**: Start a match, place a building and move units, open **Pause** -> tap **Save Match**, return to **Main Menu**, verify **Load Saved Match** appears, load the match, and confirm exact funds, buildings, units, and camera position restore.
2. **Original Audio & Settings**: Adjust the **Master Audio** slider in Settings (including muting at `0.0`), switch **Graphics Quality** (`LOW`/`MEDIUM`/`HIGH`), toggle **AR RTL <-> EN LTR** repeatedly, and verify audio playback, lighting/shadows, and crisp shaped Arabic layout without texture leaks.
3. **Frame-Rate & Pause Telemetry**: Open **Pause** mid-battle and inspect live FPS, JVM heap usage (`MB`), and active unit count.
