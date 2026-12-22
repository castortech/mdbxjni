# A trial branch for the IRIS reader monitoring

Date: 2026-12-22

## Why

The IRIS plan `com.castortech.iris/plans/2026-12-21-mdbx-reader-monitoring.md` measures the database growth with more
than one builder thread, overnight on a Windows development machine. It needs two things that no release has together:

- `Env.gcInfo` and the stream copies, on `ffm` since 2026-12-21 (`plans/2026-12-21-gc-info-stream-copy.md`).
- The libmdbx stable branch (`1b1fabad`, v0.14.4-253), on `ci/libmdbx-0.14.5`. The library of 0.14.4-3 hangs on Windows
  when a commit has to grow the file while another thread reads (libmdbx issue 154). That is exactly what the
  experiment does.

The decision of 2026-12-21 stands: no release before the v0.14.5 tag. This branch is for local jars only.

## Steps

```mermaid
flowchart LR
    ffm[ffm: gcInfo, stream copies] --> trial[feature/iris-trial]
    ci[ci/libmdbx-0.14.5: stable libmdbx] --> trial
    trial --> tests[full suite on the stable mdbx.dll]
    tests --> jars[local jars: mdbx-ffm + mdbx-ffm-win64]
    jars --> iris[IRIS overnight runs]
```

1. Branch `feature/iris-trial` from `ffm` and merge `ci/libmdbx-0.14.5`.
2. Merge the two changelog sections ("Not released" and "0.14.5-1 (not released)") into one 0.14.5-1 section. The
   known problems of 0.14.4 become fixes.
3. Run the full suite on the stable `mdbx.dll`.
4. Build the jars locally: `mdbx-ffm` and `mdbx-ffm-win64` with `-P win64 -Dmdbx.native.dir=<folder of the stable dll>`.
   No version change, no tag, nothing uploaded.

When v0.14.5 is tagged, the release work goes on from this branch or from `ffm` after merging it; the plans of
`ci/libmdbx-0.14.5` continue to apply.

## Outcome

Done on 2026-12-22, as planned.

- The merge had one conflict, in `changelog.md`, resolved as in step 2.
- The full suite passed on Windows with the stable `mdbx.dll` (`1b1fabad`): 96 tests, none skipped. That includes the
  compacting stream copy, which runs only on a library that has the fix for issue 309.
- Jars built in `target`, version `0.14.4-4-SNAPSHOT`, which the pom already had:
  `mdbxjni/target/mdbx-ffm-0.14.4-4-SNAPSHOT.jar` and `mdbxjni-win64/target/mdbx-ffm-win64-0.14.4-4-SNAPSHOT.jar`.
  The `mdbx.dll` inside has SHA-256 `61943171…e8a3a5`, the same as the stable build that was tested.
- GitHub run 51059217775, started by hand because the branch name matches no push trigger: 96 tests passed on
  ubuntu-24.04, windows-2022, macos-15 and macos-15-intel. The `all` jar check passed on all four systems; on macos-15 it
  was first cancelled for lack of a machine and passed when rerun. Release and central were skipped.
- A `mvn clean` deletes the jars: the IRIS side copies them into `hgdb_internal.store.mdbx/jars` on its topic branch.
