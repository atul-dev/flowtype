# 0007: Minimum Android version

Status: accepted. Replaces the first release's minimum of Android 13.

## Decision

`minSdk` is 26 (Android 8.0). Newer features are used where the phone has them.

## Reasons

**Written in the repo**

- The first release needed Android 13, so it failed to install on older phones ("There is a
  problem parsing the package"). Message of commit `f7687d4`.
- Newer features are used where the phone has them, each behind a check.
  `app/build.gradle.kts`, comment on `minSdk`, commit `f7687d4`.

**Inferred from the code**

- 8.0 and not lower: adaptive icons, notification channels and the overlay window type all start
  there, so no second code path or bitmap icons are needed.

## What differs by version

| Feature | Android 8 to 11 | Android 12, 12L | Android 13 and later |
| --- | --- | --- | --- |
| Speech to text | Vosk, or online if allowed | On-device if the phone has it, else Vosk or online | Same as 12 |
| Typing into apps | Paste, then set text | Paste, then set text | Input connection, then set text, then paste |
| Bubble only while typing | Not available | Not available | Available |
| Notification permission | None needed | None needed | Asked |

## Consequences

- Lint's `NewApi` check runs in the cloud build, and emulator tests cover Android 8, 12, 12L, 13
  and 16.
- Before Android 13, typing by paste replaces what was on the clipboard.
