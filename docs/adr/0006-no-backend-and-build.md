# 0006: No backend, and how it is built

Status: accepted

## Decision

No server. GitHub Actions runs the tests and builds a debug APK, and attaches it to a
`debug-latest` release.

## Reasons

**Written in the repo**

- Release assets do not count against Actions artifact storage.
  `.github/workflows/build.yml`, comment on the publish step, commit `0a3a809`.

**Inferred from the code**

- Nothing in the features needs a server: recognition, cleanup and history all run on the phone,
  and the optional model call goes straight from the phone with the user's own key.
- A cloud build means nobody needs Android Studio on their own computer.

## Consequences

- No sync, no usage dashboard, nothing to pay for or run.
- On a public repository, anyone can download the release APK.
- Without a stored debug key, each CI build is signed with a new one, so an update needs an
  uninstall first.

## Alternatives

Firebase Spark, Supabase free or Cloudflare Workers free (useful later for sync), Play Store
distribution (one-time 25 USD).
