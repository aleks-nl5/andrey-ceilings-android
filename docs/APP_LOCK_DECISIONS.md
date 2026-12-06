# Libellaro — App Lock and Biometric Security

06.12.2026. **11/11 decisions approved.** New pre-release stage; Android-first; implementation not authorized yet.

1. Use Android system BiometricPrompt with strong biometric (fingerprint or eligible face) and device credential (PIN/password/pattern) fallback. Never collect/store own biometric data or PIN.
2. Off by default; voluntary activation requires successful system authentication.
3. Background timeout options immediate / 30 seconds / 1 minute (default) / 5 minutes / 15 minutes. Always reauthenticate after process death or reboot.
4. When enabled require fresh authentication for full data reset, DB restore, full backup/raw DB export, disabling lock and changing timeout. Normal CRUD, individual deletion, PDF exports and automatic backup do not require extra authentication.
5. Obscure recents when enabled; no sensitive content before authentication. Separate optional screenshot/recording block, off by default; do not restrict PDF export.
6. Block interactive UI/manual operations while locked, allow automatic backup, reminders, calendar sync and safe completion of admitted writes. Protect sensitive notification content.
7. If biometrics unavailable use device credential; if device security removed require setup, never silently disable lock, delete data or change DB encryption keys.
8. Preserve screen, scroll, draft, drawing/editor state, calculator and still-valid dialogs; hide rather than destroy; ordinary process-death restoration rules remain.
9. Settings → Security & privacy: App Lock, timeout, screenshot block and sensitive notification content; dependent controls shown when applicable. Coordinate Crashlytics consent in this category.
10. Shared KMP policy + CMP UI; Android adapter and physical acceptance. iOS/Windows adapters later, preserve existing shared compatibility. No SQLCipher/Keystore key model changes.
11. Unit tests for policy/time/admission; physical Xiaomi 12X, Redmi Pad 2 Pro and Redmi Note 9 Pro (verify actual model/API), biometric/credential/cancel/timeout, preserved state, background work and leaks. No artificial automation of system prompt.

Schedule before final audit and release matrix; align reset/restore/backup and Firebase privacy contracts. Exact order relative to DB cleanup, reset/demo and Firebase is not yet fixed. Validate OS capability and supported APIs before implementation; app lock is a UI access boundary, not a replacement for existing DB encryption.
