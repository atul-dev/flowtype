# 0002: Cleanup approach

Status: accepted

## Decision

Clean with deterministic rules in a pure Kotlin module. A language model can polish the result,
through one OpenAI-compatible client, and is off by default.

## Reasons

**Written in the repo**

- Rules cost nothing and use no network. `core/.../TextCleaner.kt`, class comment, commit `0a3a809`.
- Corrections are rewritten only when both sides clearly belong together, because a wrong rewrite
  changes meaning while a missed one is easy to fix. `core/.../Corrections.kt`, class comment,
  commit `0a3a809`.
- Snippets run after the model, so addresses and numbers in them are not sent to it.
  `core/.../Pipeline.kt`, class comment, commit `0a3a809`.
- Only text is sent to the model, never audio. `app/.../llm/LlmClient.kt`, class comment,
  commit `0a3a809`.

**Inferred from the code**

- One OpenAI-style endpoint covers Gemini, Groq, a local server and custom providers with no
  provider SDK.
- The cleaner lives in its own module so it can be tested without an Android device.

## Consequences

- Rules are English-first. Other languages get spacing, capitals and end punctuation, and keep
  their words.
- Rules miss corrections that need understanding. The model step covers some of those.
- Gemini's free tier uses submitted text to improve Google's products. The app says so.

## Alternatives

| Option | Cost | Note |
| --- | --- | --- |
| Gemini Nano through ML Kit | Free | Only on some phones, and most of its APIs work only for the app in the foreground, which FlowType is not while you type elsewhere |
| A model bundled in the app (LiteRT-LM) | Free | Hundreds of MB and slow on mid-range phones |
| Paid model APIs | Paid | Not needed |
