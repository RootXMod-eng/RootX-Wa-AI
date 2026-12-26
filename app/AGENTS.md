# AGENTS.md — ROOTX WA AI

## Project Overview
**ROOTX WA AI** (`applicationId = "com.aistudio.rootxwaai.kxqzmv"`, `namespace = "com.example"`) is a real Android (Kotlin + Jetpack Compose + Material 3) AI assistant & WhatsApp / WA Business auto-reply studio with a **3D Claymorphism** light theme and **HUD Cyan** dark theme.

- **Locked Official Identity**: App Name = `ROOTX WA AI`, Creator Team = `RootXMod team`, Developer = `PRANAV PATEL`. Never make these editable or overwrite them.

## Key Files
- `app/src/main/java/com/example/MainActivity.kt` — App shell, `ClayBackdrop`, floating 3D clay bottom dock, edge-to-edge insets, dialogs (`MediaCreatorDialog`, `FilesVaultDialog`, `DirectMessageDialog`, `SmartToolsDialog`, `MemoriesDialog`).
- `app/src/main/java/com/example/service/WhatsAppNotificationListenerService.kt` — Real WhatsApp (`com.whatsapp`) & WA Business (`com.whatsapp.w4b`) notification listener with FIFO zero-skip queue, self-echo guard, and real file/photo/PDF delivery.
- `app/src/main/java/com/example/service/RootxAccessibilityService.kt` — Opt-in flag-gated `AccessibilityService` for WhatsApp auto-Send (10s flag) and YouTube first real video auto-play (15s flag, skips Ad/Sponsored/Promoted/Shorts). Never clicks without an active flag.
- `app/src/main/java/com/example/ai/DeviceActionsEngine.kt` — Real device tool engine: `set_torch`, `get_time`, `get_battery`, `open_app`, `set_volume`, `whatsapp_message`, `play_youtube`, `remember`, `forget`, `list_memories`, plus `[[TOOL: ...]]` parser.
- `app/src/main/java/com/example/ai/DeviceMemoryStore.kt` — Atomic JSON memory diary (`filesDir/memory.json`, max 50 entries) injected into Gemini's system prompt on every turn.
- `app/src/main/java/com/example/voice/RootxVoiceEngine.kt` — Real TTS engine with `USAGE_VOICE_COMMUNICATION`, speakerphone/communication routing helper, and smooth live `audioLevel` flow for orb animations.
- `app/src/main/java/com/example/ui/components/ClayComponents.kt` — Reusable 3D Claymorphism `ClayBackdrop`, `claySurface`, `ClayCard`, `ClayCircleButton`, and `ClayToolChip`.
- `app/src/main/java/com/example/ui/components/LivingAiOrb.kt` — Puffy 3D clay ball orb (light mode, squash-and-stretch on `audioLevel`, dynamic ground shadow) and glowing HUD orb (dark mode, rotating rings).

## Build Command & Output
- Build/verify in AI Studio: `compile_applet`
- Local Gradle debug APK: `./gradlew :app:assembleDebug`
- Output APK: `app/build/outputs/apk/debug/app-debug.apk`

## Rules
1. Run a build check after every code change.
2. Bump `versionName` cleanly when preparing a release.
3. Never hardcode, commit, or log API keys anywhere (user keys stay encrypted inside `ApiKeyVault` and display only the last 4 characters masked by default).
4. Never click UI elements inside `RootxAccessibilityService` unless an explicit timed tool flag is armed.
5. Never claim a device action succeeded (torch, WhatsApp send, YouTube play, battery, time, memory) unless the real tool actually executed and returned confirmation.
