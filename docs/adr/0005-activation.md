# 0005: How dictation is started

Status: accepted

## Decision

A draggable bubble drawn by a microphone foreground service, and a small voice keyboard.

## Reasons

**Written in the repo**

- The service is started from the app's screen because Android does not let a microphone service
  start from the background. `app/.../bubble/BubbleService.kt`, class comment, commit `3b4e075`.
- An ordinary overlay, not an accessibility overlay, so the accessibility permission is used for
  typing and nothing else. Same comment.
- The keyboard needs no accessibility or overlay permission.
  `app/.../ime/FlowImeService.kt`, class comment, commit `3b4e075`.

**Inferred from the code**

- The bubble follows Wispr Flow's Android model: dictate without changing keyboards.

## Consequences

- Needs "Display over other apps".
- After a reboot, or if the phone kills the service, the user restarts it from the app.

## Alternatives

Accessibility overlay (one permission fewer, wider use of accessibility), Quick Settings tile
(free, not built), hardware button mapping (not built).
