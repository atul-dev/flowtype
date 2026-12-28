# Architecture decision records

Each record labels where its reasons come from:

- **Written in the repo**: the reason is stated in a file, cited with the commit that holds it.
- **Inferred from the code**: the reason is not stated in the code. It is read off what the code does.

Each citation names the commit that holds the reason.

| # | Decision |
| --- | --- |
| [0001](0001-speech-engine.md) | Android on-device recognizer first, Vosk as the offline option |
| [0002](0002-cleanup.md) | Rule-based cleanup first, language model optional and off |
| [0003](0003-insertion.md) | Insert through the accessibility input connection, with fallbacks |
| [0004](0004-storage.md) | SQLite and preferences on the phone, no backup |
| [0005](0005-activation.md) | Overlay bubble in a foreground service, plus a voice keyboard |
| [0006](0006-no-backend-and-build.md) | No backend, cloud build, APK as a release asset |
| [0007](0007-minimum-android-version.md) | Run on Android 8.0 and later |
