# Long-lived readers: close the test gaps

Follows `2026-12-20-long-lived-readers.md`. That change was tested by `LongLivedReaderTest` (6 tests), which
left the gaps below untested.

## Gaps and how each is tested

Easy, in one process:

1. **`unpark(true)` after an oust.** Park a reader and churn until it is ousted. `unpark(true)` returns true,
   and the reader then sees data committed after it parked.
2. **HSR installed through `EnvConfig`.** Open with `Env.open(path, EnvConfig)` with a handler set and a fixed
   geometry, then check the handler is called.
3. **A handler that throws.** The JVM survives, the write fails with `MAP_FULL` (the throw counts as
   `GIVE_UP`), and the environment can still be used.
4. **A handler that returns `null`.** It behaves like `GIVE_UP`.
5. **`RETRY` and the closing call.** On the first call the handler asks the reader thread to abort its
   transaction and waits for it, then returns `RETRY`. libmdbx scans again, the write succeeds, and the
   handler gets one more call with a negative retry (`isFinalNotification()`).
6. **`ReaderInfo` fields and thread ids.** `num` starts at 1, `slot` >= 0, `bytesUsed` > 0. The thread id that
   `readerList()` reports for a reader equals the `tid` the HSR callback reports for it, and is not 0.
7. **`MDBX_LAGGARD_READER`.** The `JNI` constant is -30409, and `MDBXException.Status.fromStatusCode` maps it
   to `LAGGARD_READER`.

Harder:

8. **Swapping handlers.** Install handler A, replace it with B. Only B is called. One upcall stub serves both,
   so this checks the `volatile` forwarding.
9. **`READER_ABORTED` and `FAILED`.** See what libmdbx does with each answer for a live in-process reader, and
   pin that behaviour down. Expected: `READER_ABORTED` clears the slot so the write succeeds, and `FAILED`
   makes the write fail. Whether the reader's own handle can still be aborted safely afterwards is to be
   found out; libmdbx says the reader must not touch it again.
10. **A reader process that dies (stale reader).** Start a child JVM (test helper `StaleReaderChild`) that opens
    the same database, starts a read transaction and reports its pid and snapshot. Kill it forcibly, then:
    `readerList()` still shows the child's pid, `readerCheck()` clears at least one slot, and afterwards the
    child's pid is no longer listed. Also check what the HSR callback sees for such a reader, and whether
    libmdbx clears it before asking. `READER_KILLED` is only meaningful here.
11. **Linux and macOS (64-bit `pthread_t`).** Needs a native `libmdbx` build and a JDK 25 on those platforms,
    and neither is available on this machine (WSL has no distribution). The tests are written to be
    platform-neutral so they can run there unchanged.

All new tests go in `LongLivedReaderTest`, apart from the child process helper.

## Outcome

`LongLivedReaderTest` now has 18 tests (12 new) plus the `StaleReaderChild` helper. All 18 pass on Windows 11,
JDK 25.0.4, against the **debug** `mdbx.dll`, whose assertions are on (`mvn -o test -Dtest=LongLivedReaderTest`).
Gaps 1 to 10 are covered. Gap 11 (Linux, macOS) is not: no native build or JDK for those platforms here.

What the runs showed, now pinned by the tests:

- **`READER_ABORTED` must not be used for a reader in the same process.** The first version of the test
  returned it for an in-process reader and then aborted that reader's handle. The debug build stopped on the
  assertion `txn->txnid >= env->lck->cached_oldest_txnid.weak` in `ro_slot_clean`. libmdbx means it: after
  that answer the owner must never touch the transaction again, and an in-process handle cannot be freed any
  other way. The test now uses a reader in a child process, which is killed afterwards without using its
  transaction. After the answer, libmdbx keeps the slot registered to the child's pid but releases its
  snapshot (txnId 0, nothing retained), and the write succeeds.
- **`FAILED`** makes the write fail with `MAP_FULL`, like `GIVE_UP`.
- **A reader whose process died** is cleared by libmdbx itself before the HSR handler is asked: the handler
  was never called, and 200 commits succeeded. So `READER_KILLED` is not needed for a reader that is already
  dead. `readerList()` keeps listing the dead reader until `readerCheck()` clears it, and `readerCheck()`
  reports at least one slot cleared.
- **`RETRY`**: after the handler made the reader finish and answered `RETRY`, the write succeeded, and the
  handler got the closing call with a negative retry.
- **A throwing handler** and a **`null` answer** both behave like `GIVE_UP`. The JVM survives the throw, and the
  environment stays usable.
- **Thread ids:** the HSR `tid` and the reader table's `thread` agree for the same reader and are not 0.
- **Swapping handlers** through the shared upcall stub calls only the current handler, in both directions.

The `READER_ABORTED` javadoc in `HandleSlowReaders` now warns against using it for an in-process reader.

Not covered: `READER_KILLED` itself (libmdbx never asked, since it cleans dead readers first), and Linux / macOS.
