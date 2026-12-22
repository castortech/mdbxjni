# GC information and streamed copies

Step 1 of the IRIS plan `iris-new/com.castortech.iris/plans/2026-12-21-mdbx-reader-monitoring.md`: the IRIS store
must tell why its file grows, and should be able to back up a running database to a stream.

## Findings

- `mdbx_gc_info` works through FFM (`FfmCalls.mdbx_gc_info`, the `JNI.MDBX_gc_info` struct), but the high-level API
  has no method for it. It reports:
  - the pages in the GC, and the part of them that can be reused now;
  - the lengths of the runs of adjacent reusable pages;
  - the largest reader lag, and the most pages a reader keeps from reuse.

  These tell the three causes of growth apart: a reader holds a snapshot, there are no free pages, or no run is long
  enough for a large value. On `MDBX_NOTFOUND` (empty GC), `FfmCalls` does not copy the result.
- `FfmDispatch` throws `UnsupportedOperationException` for `mdbx_env_copy2fd`, `mdbx_txn_copy2fd`,
  `mdbx_txn_copy2pathname` and `mdbx_txn_copy2pathnameW`.
- The generated downcalls for the two `copy2fd` calls take the handle as a pointer, from the Windows header
  (`HANDLE`). On Linux and macOS `mdbx_filehandle_t` is an `int`. This is the same problem as the thread id in
  `2026-12-20-long-lived-readers.md`.
- Java gives no file descriptor for a stream. So "copy to a stream" needs an OS pipe: libmdbx writes into one end,
  and Java reads the other end and writes to the `OutputStream`.
- A read transaction belongs to its thread, so `mdbx_txn_copy2fd` must run on the thread that opened the transaction.

## Plan

FFM layer:

- `FfmCalls`:
  - `mdbx_env_copy2fd` and `mdbx_txn_copy2fd`, with their own descriptors: the handle as `ADDRESS` on Windows and
    `JAVA_INT` elsewhere.
  - `mdbx_txn_copy2pathname(W)`.
  - `mdbx_gc_info` also copies the result on `MDBX_NOTFOUND`.
- `FfmDispatch`: call them instead of throwing.

Java API:

- `GcInfo` record. It holds the page counts, `reclaimablePages`, `spanHistogram` and `pgnoDistribution` as
  `GcInfo.Histogram`, `maxReaderLag` and `maxRetainedPages`, plus `pageSize` so callers can work in bytes.
  `Env.gcInfo(Transaction)` returns it. An empty GC gives a valid result, not an exception.
- `Transaction.copy(String path, int flags)`, through `mdbx_txn_copy2pathname`. This copies exactly the snapshot of
  that transaction. `MDBX_CP_DISPOSE_TXN` ends the Java transaction too.
- `Env.copy(OutputStream, int flags)` and `Transaction.copy(OutputStream, int flags)`:
  - Package-private `PipeCopy`. It opens an OS pipe through FFM: `CreatePipe` / `ReadFile` / `CloseHandle` from
    `kernel32` on Windows, and `pipe` / `read` / `close` from the C runtime elsewhere.
  - The copy runs on the calling thread; a daemon thread drains the pipe into the stream.
  - If the stream fails, the reading end is closed, so libmdbx stops with a write error. The stream's
    `IOException` is then thrown.
  - libmdbx refuses a pipe when the database has leaked pages. That error comes back as an `MDBXException`.

Tests (`CopyTest`, `GcInfoTest`):

- The stream copy and the transaction copy give a database with the same content.
- The transaction copy contains its own snapshot, not later commits.
- A stream that fails stops the copy and its `IOException` is thrown.
- `gcInfo` on a new database (empty GC), and after deletes with an open reader: some GC pages are not reusable, and
  `maxRetainedPages` > 0. After the reader ends, they become reusable.

## Outcome

Done as planned on the branch `feature/gc-info-stream-copy` (from `ffm`), with these differences:

- `mdbx_txn_copy2pathnameW` and `mdbx_env_copyW` still throw. The narrow calls are used on every system, as
  `Env.copy` already did.
- `GcInfo.maxReaderLag` and `maxRetainedPages` are not the current state. libmdbx keeps them as all-time highs,
  updated by writers, and the library of `0.14.4-3` leaves them at zero. The current readers and what they hold come
  from `Env.readerList()`. The javadoc says so.
- Two bugs of the pinned library (libmdbx `e302152b`) were found and reproduced on Windows. Both are fixed in the
  0.14.5 `stable` library (`1b1fabad`), and listed in its ChangeLog:
  - **Issue 309.** A compacting copy to a pipe reports success, but the copy has a wrong root page: it opens, but
    records are missing. The copy to a file is correct. `Env.copy(OutputStream)` and `Transaction.copy(OutputStream)`
    refuse `MDBX_CP_COMPACT` with libraries before 0.14.4-253 (`PipeCopy.compactIsSafe`, from
    `VersionInfo.git_describe`).
  - **Issue 154.** On Windows, a commit that has to grow the file hangs forever while another thread holds a read
    transaction. `CopyAndGcInfoTest` uses a fixed map size for this reason. IRIS runs several builders on Windows
    for its experiment, so it must use the `stable` library there (see the IRIS plan, step 2).

Verified on Windows 11, JDK 25.0.4:

- `CopyAndGcInfoTest`, 7 of 7, with both libraries. With the pinned library, the compacting stream copy is refused;
  with the `stable` library, it is made and checked.
  - GC of a new database.
  - A reader keeps pages from reuse; they become reusable once it ends.
  - Stream copy of the environment.
  - Compacting stream copy.
  - The copies of a transaction to a file and to a stream contain its snapshot, not later commits.
  - `MDBX_CP_DISPOSE_TXN` ends the Java transaction.
  - A failing stream stops the copy with its `IOException`, and the environment stays usable.
- The whole suite, 91 of 91, with the pinned library.

On GitHub (run 50932963711, started by hand, since pushes of `feature/**` branches start no run), with the pinned
library:

- 91 of 91 on Ubuntu 24.04, Windows 2022, and macOS 15 on Intel and Apple silicon, including `CopyAndGcInfoTest`.
  This covers the POSIX pipe and the `int` file handle on Linux and macOS.
- The `all` jar works on all four systems.
- The Apple silicon test job needed a second try: no machine was free.
