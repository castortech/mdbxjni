# Changelog

## 0.14.5-1 (not released)

**Update all programs that open the same database together,** also the libmdbx tools. The lock file has a new format, and
while one version has a database open, the other one gets `MDBX_VERSION_MISMATCH`. The database file has the same format.

### Fixed

libmdbx fixed several bugs in tables with duplicate values (`DUPSORT`). The releases 0.14.4-1 to 0.14.4-3 have them:

- A cursor is on a value, another call or cursor adds a value to the same key, and the cursor then deletes. This damaged the
  database.
- After the last value of a key was deleted through a cursor, a second delete removed all values of the next key, or
  crashed Java.

A cursor that finds a value and deletes it, with nothing in between, was not affected in our tests.

libmdbx also fixed two bugs that the releases 0.14.4-1 to 0.14.4-3 have:

- A compacting copy to a pipe lost records, but reported success (libmdbx issue 309). A compacting copy to a file was
  correct. `MDBX_CP_COMPACT` to a stream is refused with the older libraries.
- On Windows, a commit that had to grow the file hung forever while another thread held a read transaction (libmdbx
  issue 154).

### New

- `Env.gcInfo(txn)` returns a `GcInfo`: the free pages inside the file, how many of them can be reused now, and the
  runs of adjacent free pages. Together with `Env.readerList()`, it tells why the file grows: a reader holds old pages,
  there are no free pages, or no run is long enough.
- `Env.copy(OutputStream, flags)` and `Transaction.copy(OutputStream, flags)` copy a database to a stream, for example
  to compress it or send it elsewhere while it stays in use. `Transaction.copy(String, flags)` copies the snapshot of a
  read transaction to a file.
- `JNI.mdbx_env_copy2fd`, `mdbx_txn_copy2fd` and `mdbx_txn_copy2pathname` work. They threw
  `UnsupportedOperationException`.
- `EnvOptions`: `OPT_SHRINK_RETRY_PERIOD`, `OPT_SPLIT_RESERVE` and `OPT_PRESYNC_THRESHOLD`.
- `DebugFlags.ERR` logs the errors that libmdbx functions return.

## 0.14.4-3 (2026-12-21)

The native libraries are now built on GitHub for each release, and every release is tested on Windows, Linux and macOS.
They are built from the same libmdbx commit as in 0.14.4-2 (`e302152b`, libmdbx 0.14.4).

### New

- macOS 13 and later, on Intel and Apple silicon: `mdbx-ffm-osx64`, also included in `mdbx-ffm-all`.
- The Linux library needs glibc 2.28 or later. In 0.14.4-2 it needed glibc 2.38.
- The Windows library no longer needs the Visual C++ runtime for C++ (`MSVCP140.dll`).
- The [GitHub release](https://github.com/castortech/mdbxjni/releases) has the libmdbx tools for each system
  (`mdbx_chk`, `mdbx_copy`, `mdbx_dump`, `mdbx_load`, `mdbx_stat` and others).

### Fixed

- Calls without a transaction argument, such as `db.put(key, value)`, run in a transaction of their own. When such a call
  failed, what it had done so far was still committed. It is now aborted.
- Closing a secondary database, or deleting it with `drop(true)`, left it attached to its primary, and later writes to the
  primary failed with "Native object has been freed". Records written while a secondary database is closed are not added
  to it.
- On Linux, `JNI.mdbx_env_defrag` returned wrong values in `obstructor_pid`, `rough_estimation_cycle_progress_permille`,
  `cycles`, `stopping_reasons` and `spent_time_dot16`.

### Changed

- `Database.drop` throws when libmdbx reports an error. Before, the error was ignored.

## 0.14.4-2 (2026-12-21)

- First release on Maven Central, as `com.castortech.mdbx:mdbx-ffm` and the artifacts next to it.
