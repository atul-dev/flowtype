# 0001: Speech-to-text engine

Status: accepted

## Decision

Use Android's `SpeechRecognizer`, created on-device only unless the user opts in to online
recognition. Offer Vosk with downloadable small models as a second engine.

## Reasons

**Written in the repo**

- On-device only by default, because the default recognizer may send audio to a server.
  `app/src/main/kotlin/app/flowtype/stt/AndroidSpeechEngine.kt`, class comment, commit `3b4e075`.
- Vosk over Whisper.cpp: ready Android library, live partial results, about 40 MB models, no
  native build in this repo. `app/src/main/kotlin/app/flowtype/stt/VoskEngine.kt`, class
  comment, commit `3b4e075`.

**Inferred from the code**

- The system recognizer is the default because it needs no download and no bundled model.

## Consequences

- Android ends a session at each pause, so the engine restarts it until the user taps stop. Some
  phones beep at each restart.
- Vosk has no punctuation, and is usually less accurate than Whisper.
- Mixed-language switching depends on Android 14+ and on the phone's recognizer.

## Alternatives

| Option | Cost | Why not now |
| --- | --- | --- |
| Whisper.cpp (or sherpa-onnx with Whisper) | Free | Native build and slower, chunked output. Best next step for accuracy |
| Cloud speech APIs (Google, Deepgram, AssemblyAI) | Paid beyond free credit | Audio leaves the phone |
