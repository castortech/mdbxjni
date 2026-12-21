# Implicit transactions and closed secondary databases

Two old bugs, found while checking the readme examples. The fix is for the release after `0.14.4-2`.

## Problem

- Calls without a transaction argument (`db.put(key, value)`, `env.openDatabase(name)` and so on) run in a transaction
  of their own, but committed it in a `finally` block. A call that threw still saved what it had done so far. For
  example, when a key creator threw, the primary record was saved without its index entry.
- Closing a secondary database, or deleting it with `drop(true)`, left it attached to its primary. Every later write to
  the primary then threw "Native object has been freed", and the first bug saved that write anyway.

## Change

- The ten such calls in `Database` and the five in `Env` commit only on success, and abort otherwise.
- `SecondaryDatabase.close()` and `drop(..., true)` detach it from its primary. If the commit of
  `openSecondaryDatabase` fails, the database is detached too.
- `Database.drop` ignored the result of `mdbx_drop`. It now throws when the drop fails, because the secondary may only be
  detached after a real drop. This can show errors that were silent before.

Records written while a secondary database is closed are not in it when it is opened again. The readme says so.

## Outcome

`ImplicitTransactionTest` has 7 tests. Before the fix 5 of them failed; two were guards that passed already. After it,
the 66 tests of the core pass on Windows, and so do the 15 of the slow `InsertTest`, run after the merge into `ffm`.
Linux was not run.
