# الفرقة المجوقلة — AL-FIRQAH AL-MUJAWWALAH

Native Android 3D Real-Time Strategy (RTS) Game built in **Kotlin**, **LibGDX 3D**, **Scene2D**, **Gradle Kotlin DSL**, and **Jetpack DataStore**.

## Current Milestone: PHASES 6 & 8 Complete (Release Prep v1.0.0)

### Implemented Systems Across Phases 1–8
- **Native Android & LibGDX 3D**: `MainActivity` (`minSdk = 24`, `targetSdk = 35`) with OpenGL ES 3.0 detection + ES 2.0 fallback, Gradle Kotlin DSL, `copyAndroidNatives` (`arm64-v8a`, `armeabi-v7a`, `x86_64`), ProGuard release minification, and Arabic RTL (default) + English LTR localization (`ArabicTextShaper`).
- **Three Balanced Military Factions**:
  - **Regular Forces (`REGULAR_FORCES`)**: Balanced firepower, heavy armor, artillery, Quad AA, and `Attack Helicopter`.
  - **Dragon Forces (`DRAGON_FORCES`)**: Fast shock `Dragon Fast IFV`, `Dragon Battle Tank`, `Dragon Rocket Artillery`, `Dragon Flak Halftrack`, and `Dragon Strike Gunship`.
  - **Resistance Forces (`RESISTANCE_FORCES`)**: Agile ambush infantry, `Ambush RPG Team`, `Tactical Sniper`, `Armed Technical`, `Scorpion Light Tank`, `Mobile Mortar Truck`, and `Tactical Combat Drone`.
- **All Eight Maps & Modes (`TerrainManager` + `MapCatalog`)**:
  - `desert_conflict`, `coastal_port`, `mountain_pass`, `river_crossing`, `urban_outskirts`, `airbase_plateau`, `oil_refinery`, and `frozen_frontier`.
  - **Campaign (`CampaignScreen`)**: 6 progressive missions with DataStore-persisted mission unlocking.
  - **Skirmish (`SkirmishSetupScreen`)**: Faction vs Faction, 8 maps, 3 AI difficulties, and configurable starting funds.
  - **Training Mode (`TrainingTracker`)**: Interactive 5-step field training mission.
- **Save/Load, Settings & Original Audio (Phase 6)**:
  - **Local Match Save/Load (`SavedMatchState` + `SavedMatchCodec` + `SaveManager`)**: Save mid-match state (`MatchConfig`, resources, construction states, building HP/rally points, unit positions/HP, camera focus) to Android private storage (`saved_match.json`) from the Pause menu and resume directly from the Main Menu (`Load Saved Match`).
  - **Original Synthesized Audio (`AudioManager` + `assets/audio/*.wav`)**: 10 military SFX (`ui_click`, `unit_select`, `order_ack`, `rifle_fire`, `cannon_fire`, `explosion`, `build_complete`, `alert_low_power`, `victory`, `defeat`) plus seamless `ambient_battle.wav` loop with cooldown throttling, pause/resume handling, and live Master Audio slider.
- **Optimization & Profiling (Phase 6 & 8)**:
  - `PerformanceProfiler` tracking rolling FPS, avg/peak frame time, JVM heap utilization, and `GraphicsQuality`-scaled entity/fog budgets (`LOW` / `MEDIUM` / `HIGH`), plus GPU texture cleanup on language switch in `UiThemeFactory` and scratch vector reuse in `GameScreen`, `GameHUD`, `CombatManager`, `BuildingManager`, and `UnitManager`.

## Building & Installing on Android
Since this cloud sandbox provides Linux shell tools without JDK/Android SDK/Gradle, build and install the APK locally in Android Studio or via Gradle + ADB:

```bash
gradle wrapper --gradle-version 8.7
./gradlew testDebugUnitTest
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
