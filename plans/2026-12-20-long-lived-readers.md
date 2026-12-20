# Long-lived readers: full support in the FFM bridge

Reference: [libmdbx restrictions, "MVCC and long-lived readers"](https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers)

## Problem

libmdbx cannot reuse a page while an older read snapshot still refers to it. A reader that stays open while
writers keep committing (a slow hot backup, a paused debugger, a reader waiting on user input) makes the
database grow and can end in `MDBX_MAP_FULL`. The page lists what libmdbx offers against this:

1. Parking read transactions (`mdbx_txn_park` / `mdbx_txn_unpark`). A parked reader stops holding back page
   reuse, and a writer may oust it.
2. The Handle-Slow-Readers callback (`mdbx_env_set_hsr`), called when the map is full because of a lagging
   reader.
3. `MDBX_LIFORECLAIM`.
4. Automatic eviction of parked readers before space runs out.
5. Diagnosing readers: the reader table (`mdbx_reader_list`, `mdbx_reader_check`) and the reader lag in
   `mdbx_txn_info`.

Related calls: `mdbx_txn_refresh`, `mdbx_thread_register` / `mdbx_thread_unregister`, the
`MDBX_CP_THROTTLE_MVCC` copy flag, and the `MDBX_OUSTED`, `MDBX_MVCC_RETARDED` and `MDBX_LAGGARD_READER`
error codes.

## Findings

The `JNI` facade declares all of these calls, but in `FfmDispatch` five of them threw
`UnsupportedOperationException`: `mdbx_txn_park`, `mdbx_txn_unpark`, `mdbx_env_set_hsr`,
`mdbx_reader_check` and `mdbx_reader_list`. So items 1, 2 and 5 above could not be used. Item 4 depends
on item 1.

The high-level API (`Env`, `Transaction`) exposed none of them, nor `mdbx_txn_refresh` or thread
registration. `MDBX_LAGGARD_READER` was missing from `JNI` and `MDBXException.Status`.

Already supported: `MDBX_LIFORECLAIM` (`EnvConfig.setLifoReclaim`), `TxnInfo.getReaderLag()`,
`Env.setMaxReaders`, the `MDBX_TXN_PARKED` / `AUTOUNPARK` / `OUSTED` flags, `MDBX_CP_THROTTLE_MVCC`, and
`MDBX_OUSTED` / `MDBX_MVCC_RETARDED`.

The jextract classes `MDBX_hsr_func` and `MDBX_reader_list_func` were generated from the Windows header,
where `mdbx_tid_t` is a 32-bit `DWORD`. On Linux and macOS it is a 64-bit `pthread_t`, so those classes
would cut the thread id short there.

## Plan

FFM layer (`src/ffm/java/.../ffm`):

- In `FfmCalls`, add the five downcalls. `mdbx_reader_check` writes the dead-slot count to an `int` in a
  confined arena.
- In `FfmDispatch`, replace the five throwing stubs with calls to `FfmCalls`.

Java API (`src/main/java/...`):

- `Transaction`:
  - `park(autoUnpark)`.
  - `unpark(restartIfOusted)`: returns true when the reader was ousted and restarted on a newer snapshot,
    and throws `OUSTED` otherwise.
  - `isParked()`, `isAutoUnpark()`, `isOusted()`.
  - `refresh()`: true if it moved to a newer snapshot.
- New `HandleSlowReaders` functional interface, with a `SlowReader` record (pid, tid, laggard txn id, gap,
  retained bytes, retry) and an `Action` enum that maps to the libmdbx return codes (-2 to 2).
- `Env`:
  - `setHandleSlowReaders` / `getHandleSlowReaders`. There is one upcall stub per `Env` in a shared arena,
    which forwards to a `volatile` handler. Replacing the handler never frees a stub a writer may be
    running. The arena is closed after `mdbx_env_close`. Any `Throwable` is logged and answered with
    `GIVE_UP`, because an exception leaving an upcall aborts the JVM.
  - `readerList()`: returns `List<ReaderInfo>`, built through a confined upcall stub, since the callback
    runs on the calling thread.
  - `readerCheck()`: returns the number of stale slots cleared.
  - `registerThread()` / `unregisterThread()`.
- Both upcalls use their own descriptors, with the thread id as `JAVA_INT` on Windows and `JAVA_LONG`
  elsewhere, instead of the generated classes.
- `EnvConfig.setHandleSlowReaders`, applied in `Env.open(path, config)`.
- `MDBX_LAGGARD_READER` in `JNI` (filled in by reflection like the other constants) and
  `MDBXException.Status.LAGGARD_READER`.

Test: `LongLivedReaderTest`. It uses a fixed 1 MiB map so a lagging reader fills it quickly, and runs reader
operations on a dedicated thread, because read transactions are bound to their thread.

## Out of scope

- `Transaction.commitWithLatency()` calls `mdbx_txn_commit_ex` twice, and the second call runs on a freed
  transaction. This bug was found during the review and left for a separate change.
- Regenerating the jextract callback classes per platform.

## Outcome

Done as planned.

Verified with `mvn -o test` on Windows 11, JDK 25.0.4 (Temurin), libmdbx 0.14.4. `LongLivedReaderTest`
passes 6 of 6:

- `readerList()` shows an open reader with the current pid, lag >= 3 and retained bytes > 0, and
  `readerCheck()` finds nothing stale.
- `refresh()` moves a reader to the latest data, and returns false when it already reads the latest.
- park / unpark, including auto-unpark on the next read.
- A parked reader is ousted by 200 rewriting commits instead of the map filling up. libmdbx logs
  `ousted-complete parked read-txn`. `unpark(false)` then throws `OUSTED`, and `renew()` moves it to a newer
  snapshot.
- With an unparked lagging reader, the HSR callback is called with the reader's snapshot and pid. With
  `GIVE_UP` the write fails with `MAP_FULL`. Once the reader is gone, writes go through again.
- Thread register and unregister return codes.

`FfmMissingCallTest` and `TransactionTest` still pass.

Not verified: Linux and macOS. The 64-bit thread-id descriptor is untested there.
