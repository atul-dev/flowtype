# 0003: How text is inserted

Status: accepted

## Decision

Android 13 and later: the accessibility service's input connection (`commitText`), then
`ACTION_SET_TEXT`, then `ACTION_PASTE`. Android 8 to 12: `ACTION_PASTE`, then
`ACTION_SET_TEXT`. In every case, clipboard with a toast if all fail. The voice keyboard uses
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

- Before Android 13 there is no input connection for the service, and pasting first keeps the
  field's formatting. Comment on `insert`, same file, commit `f7687d4`.
- The focused field is read afresh, because with no events subscribed the system's cached copy
  can be out of date. Comment on `focusedNode`, same file, commit `f7687d4`.

## Consequences

- `canRetrieveWindowContent` and `flagRetrieveInteractiveWindows` are on, for the fallbacks.
  Both are declared in `app/src/main/res/xml/accessibility_service.xml`, comment there, commit
  `e9ac721`. Without the window flag, the Android 12L emulator showed the service no window and
  nothing could be typed (seen in the cloud build's tests, not stated in the code).
- Android 13+ restricted settings and Android 17 Advanced Protection can block the service for a
  sideloaded app. The voice keyboard is the way around.

## Alternatives

| Option | Note |
| --- | --- |
| Keyboard only | No accessibility permission, but the user must switch keyboards |
| Clipboard and paste only | Fails in some apps and overwrites the clipboard |
