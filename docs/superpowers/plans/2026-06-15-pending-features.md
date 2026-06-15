# Pending Features Implementation Plan

> **For agentic workers:** Use parallel execution for tasks 1 and (2+3 combined), then verify.

**Goal:** Complete 3 remaining features: Recorder UI, Export, Rules Persistence

**Architecture:** All three touch only Android UI + repository layer. No core engine changes.

**Tech Stack:** Compose Multiplatform, kotlinx.serialization, Android MediaStore

---

### Task 1: RecorderScreen (录制回放页面)

**Files:**
- Create: `androidApp/.../ui/recorder/RecorderScreen.kt`
- Create: `androidApp/.../ui/recorder/RecorderViewModel.kt`
- Modify: `androidApp/.../ui/NetMonitorNavigation.kt` (add route + bottom nav item)

### Task 2: Export HAR/JSON

**Files:**
- Modify: `shared/.../repository/CaptureRepository.kt` (add export method)
- Modify: `shared/.../android/db/AndroidCaptureRepository.kt` (implement export)
- Modify: `androidApp/.../ui/settings/SettingsViewModel.kt` (add export action)

### Task 3: Rules Persistence

**Files:**
- Modify: `shared/.../android/db/AndroidCaptureRepository.kt` (save/load rules)
- Modify: `androidApp/.../NetMonitorApp.kt` (pass cacheDir to repository)
