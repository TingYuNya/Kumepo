# Mobile Integrations, Predictive Back, Foldables & ASR (`docs/mobile-integrations.md`)

## 1. Android Native (`apps/android`)

- **Predictive Back (`UI-01`, Section 16.3)**:
  - `AndroidManifest.xml` enables `android:enableOnBackInvokedCallback="true"`.
  - Navigation Compose `2.8.9` `NavHost` handles in-app predictive back transitions natively without a global swallowing `BackHandler`.
  - Quick Capture screen uses `PredictiveBackHandler` collecting real-time `event.progress` (`scale` + `translationX`) and handles `CancellationException` to restore state without losing drafts or interrupting active recordings.
- **Foldables & Multi-Window (`Section 16.4`)**:
  - Uses `WindowWidthSizeClass` + `androidx.window:window` (no hardcoded device model checks like Find N6) to switch cleanly between narrow single-pane and expanded list-detail two-pane layouts while preserving `rememberSaveable` drafts/selection and respecting `imePadding()` / edge-to-edge insets.
- **On-Device Offline ASR (`CAP-02`, Section 6)**:
  - `SpeechTranscriber` pluggable abstraction with `WhisperModelManager` (SHA-256 verified catalog for MIT-licensed `ggml-tiny-q5_1` ~31MB and `ggml-base-q5_1` ~57MB), off-UI-thread 16 kHz PCM WAV recorder, `WhisperNativeBridge` JNI hook for `whisper.cpp`, and `OsOnDeviceCapabilityChecker` (`isOnDeviceRecognitionAvailable`).
- **System Entries (`SYS-01`, Section 17)**:
  - Jetpack Glance Widgets (`QuickCaptureWidget`, `TodayTodoWidget`, `AgentMonitorWidget`)
  - Quick Settings `TileService` (`KumepoQuickCaptureTileService`)
  - App Shortcuts (`res/xml/shortcuts.xml`) & Share Sheet (`text/plain`, `image/*`)
  - Honest OEM Assistant Adapter Registry (`Xiaomi XiaoAi`, `OPPO Breeno`, `vivo BlueLM`, `Huawei Celia`) falling back to standard Android shortcuts until vendor SDK approval.

## 2. iOS Native (`apps/ios`)

- SwiftUI `NavigationStack` preserving native iOS interactive edge-back gesture
- Keychain token vault (`KeychainVault`), pluggable `SpeechTranscriberProtocol` + `WhisperCppTranscriberStub`
- `AppIntents` / `AppShortcutsProvider` (`CaptureIdeaIntent`, `QueryTodayTodosIntent`)
- **Verification Status**: Full SwiftUI source & XcodeGen `project.yml` / `Package.swift` delivered; macOS Xcode compilation, Apple Developer signing, physical Siri phrase validation, and WidgetKit device testing remain pending macOS build host availability.
