# 0004: Storage

Status: accepted

## Decision

History in SQLite through `SQLiteOpenHelper` (last 500), settings in `SharedPreferences`, API
key encrypted with the Android Keystore. All of it excluded from backup.

## Reasons

**Written in the repo**

- `SQLiteOpenHelper` over Room: one table and a few queries do not justify an annotation
  processor. `app/.../data/HistoryStore.kt`, class comment, commit `0a3a809`.
- History and keys stay on this phone. `app/src/main/res/xml/data_extraction_rules.xml`, commit
  `0a3a809`.
- A key belongs to one provider and is cleared when the provider changes.
  `app/.../ui/SettingsScreen.kt`, comment in `AiSection`, commit `0a3a809`.

**Inferred from the code**

- `SharedPreferences` was enough: a few small values, read on the main thread.

## Consequences

- History is lost on uninstall.
- History text is not encrypted beyond Android's own storage encryption.

## Alternatives

Room (free, more build setup), DataStore (free, asynchronous), Firebase or Supabase sync (free
tiers, needs accounts and sends text off the phone).
