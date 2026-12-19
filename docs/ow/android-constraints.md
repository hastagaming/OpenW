# Android constraints: binaries, subprocesses, background work

Research date: 2026-12-19. The upstream build targets API 37 (`OpenCodeBuild.TARGET_SDK`) with
`minSdk` 33, so the target-SDK dependent rules below all apply. Official sources are the Android
developer documentation. Items that come from community documentation are labelled.

## 1. Executing binaries

**Official.** Android 10 behavior changes for apps that target API 29 or higher: "Untrusted apps that
target Android 10 cannot invoke `execve()` directly on files within the app's home directory."
Executing files from the writable app home directory is a W^X violation, and apps "should load only the
binary code that's embedded within an app's APK file."
(https://developer.android.com/about/versions/10/behavior-changes-10)

Consequences for OW:

- Downloading an agent executable into `filesDir` and running it is not allowed for OW's target API.
- A bundled executable must come from the APK. The usual technique is to package it as
  `lib<name>.so` for `arm64-v8a` and run it from `ApplicationInfo.nativeLibraryDir`, which needs the
  libraries to be extracted at install (`packaging.jniLibs.useLegacyPackaging = true`). Android's
  documentation does not describe this as a supported way to run executables, so it is **unverified** and
  must be tested on a device before any adapter relies on it.
- Linux release binaries are not usable even when they can be executed. Reports show they fail on Android
  as non position-independent executables, with a glibc loader path, or with `unexpected e_type: 2`
  (see the OpenCode and Codex entries in `compatibility-matrix.md`). Android needs a Bionic, PIE build.
- `NATIVE_PROCESS` is therefore limited to agents for which a Bionic build exists or can be produced under
  a license that allows it. `EMBEDDED_RUNTIME` and `REMOTE_*` modes do not depend on this rule.

## 2. Subprocesses

**Community documentation** (Android-Docs by agnostic-apollo, summarised by others): since Android 12 the
activity manager tracks child processes that apps fork and kills them when more than 32 "phantom"
processes exist system-wide (the limit is shared by all apps, not per app) and when they use excessive
CPU. A killed process appears to its parent as an exit with signal 9, without warning. On Android 14 and
later, Developer options include a switch named "Disable child process restrictions".

The Android developer documentation was not found to describe this limit in the pages searched, so
treat the number as a reported default that can vary by vendor.

Consequences for OW:

- The Runtime Manager limits concurrent child processes (default 4, user adjustable, hard maximum 8) and
  uses one process per session only when needed.
- A child exit with signal 9 is classified as `INTERRUPTED`, not `FAILED`, and the task resumes from its
  last checkpoint.
- The app explains the "Disable child process restrictions" switch but never asks for ADB or root.

## 3. Foreground services and background execution

**Official, Android 15 (API 35) and higher targets.**

- `dataSync` and `mediaProcessing` foreground services may run for a total of 6 hours in a 24-hour
  period while the app is in the background. The system then calls `Service.onTimeout(int, int)`, and the
  service must call `stopSelf()` within a few seconds or the system raises a `RemoteServiceException`.
  If the budget is used up, starting another `dataSync` service throws
  `ForegroundServiceStartNotAllowedException` until the user brings the app to the foreground, which
  resets the timer. (https://developer.android.com/develop/background-work/services/fgs/timeout)
- `dataSync` foreground services cannot be started from a `BOOT_COMPLETED` receiver for apps that target
  Android 15 or higher.
- Apps holding `SYSTEM_ALERT_WINDOW` can no longer use it to start a foreground service from the
  background.
- The timeout documentation says the limit currently applies only to `dataSync` and `mediaProcessing`.
  Other types such as `specialUse` are not listed there. Their Google Play declaration requirements were
  not researched, so the foreground service type OW will use is **undecided** until they are.

Consequences for OW (applied to ADR-0006):

- The service implements `onTimeout`, checkpoints every running task, and stops cleanly within seconds.
- OW tracks its own foreground service budget and tells the user before the limit is reached.
- Auto-resume after reboot is not possible from a boot receiver. After boot the user opens the app, or
  WorkManager schedules resumable work that does not need a foreground service.
- Everything the service does can be lost at any moment, so state is persisted before it is needed.

## 4. 16 KB page size

**Official.** Android 15 supports devices with 16 KB memory pages. Apps that use native code must
ship libraries whose ELF segments are 16 KB aligned. Google's guidance states that apps targeting
Android 15 or higher must support 16 KB page sizes on 64-bit devices on Google Play. The date given in
the page revisions found differs (1 November 2025 in one, 1 February 2027 for updates in another), so
check the current Play Console message before release. (https://developer.android.com/guide/practices/page-sizes)

Consequences for OW:

- Every bundled native executable or library must pass `check_elf_alignment.sh` on the built APK.
- Third-party Bionic builds of agents are not accepted until they pass that check.

## 5. Device facts to collect

The maintainer's device is a Realme Note 50. Its Android version, ABI and page size are not known to
this project yet. Run in Termux:

```sh
getprop ro.build.version.release
getprop ro.build.version.sdk
getprop ro.product.cpu.abi
getconf PAGE_SIZE
```

The results are recorded in `compatibility-matrix.md` before any native execution test.

## 6. Required device tests before any `NATIVE_PROCESS` adapter

1. A test build packages a trivial arm64 Bionic executable as `lib<name>.so`, extracts it, and runs it
   with `ProcessBuilder` from `nativeLibraryDir` on the target device.
2. The same test starts 3 and then 10 child processes and records whether any exits with signal 9.
3. A foreground service runs for the shortened `dataSync` timeout set with the documented `adb shell
   device_config` command, to confirm `onTimeout` handling.

Until those tests run and are recorded, none of the rules above about `nativeLibraryDir` execution are
claimed to work.
