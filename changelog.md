# Changelog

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
