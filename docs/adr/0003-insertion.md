# 0003: How text is inserted

Status: accepted

## Decision

In order: the accessibility service's input connection (`commitText`), then
`ACTION_SET_TEXT`, then `ACTION_PASTE`, then clipboard with a toast. The voice keyboard uses
its own input connection.

## Reasons

**Written in the repo**

- The input connection types at the cursor like a keyboard, without replacing the field or
  touching the clipboard. `app/.../insert/FlowAccessibilityService.kt`, class comment,
  commit `0a3a809`.
- The service subscribes to no events, to keep the permission limited to typing. Same comment,
  and `app/src/main/res/xml/accessibility_service.xml`, commit `0a3a809`.
- After a commit that cannot be confirmed, no other method is tried, to avoid typing twice.
  Comment in `viaInputConnection`, same file, commit `0a3a809`.

**Inferred from the code**

- `minSdk 33` makes the input connection available on every supported phone.

## Consequences

- `canRetrieveWindowContent` is on, for the two fallbacks.
- Android 13+ restricted settings and Android 17 Advanced Protection can block the service for a
  sideloaded app. The voice keyboard is the way around.

## Alternatives

| Option | Note |
| --- | --- |
| Keyboard only | No accessibility permission, but the user must switch keyboards |
| Clipboard and paste only | Fails in some apps and overwrites the clipboard |
