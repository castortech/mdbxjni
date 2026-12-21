# Build and test the natives with GitHub Actions

Goal: GitHub builds libmdbx and its tools for Windows, Linux and macOS from one pinned commit, runs our tests against
them on each system, and gives us the files for a release. Today `mdbx.dll` is built on one PC and `libmdbx.so` on one
server, and there is no macOS build.

## What was found

- **`v0.15.0` is not a release.** Its changelog calls it "a technical tag", and its `mdbx.h` defines
  `MDBX_VERSION_UNSTABLE`. `v0.15.1` has no tag yet and is described as "at a deep development stage". Upstream advises
  the `stable` branch for production; its next release, `v0.14.5`, is "at a release engineering stage", with data safety
  fixes that we do not ship yet.
- **Our natives come from `e302152b`**, 41 commits after `v0.14.4` on `stable`. That commit is in the GitHub mirror.
- **Our `libmdbx.so` needs glibc 2.38**, because it was built on Ubuntu 24.04. It cannot load on RHEL 9 (2.34), Ubuntu
  22.04 (2.35) or Debian 12 (2.36). This includes the published `0.14.4-2`.
- **`MDBX_defrag_result` is wrong on Linux and macOS.** The bindings are generated on Windows, where a thread id has 4
  bytes; elsewhere it has 8. The size is the same, but the fields from `obstructor_tid` to `stopping_reasons` are read
  from the wrong place. Only the low-level `JNI.mdbx_env_defrag` is affected. Found by reading the header, not yet
  shown by a test.
- **macOS has never been run.** `FfmCalls.errnoHandle` does not know Darwin's `__error`, and the value 9919 for
  `ENODATA` is a guess.
- The poms take the natives from `../../libmdbx`, and `MdbxLibrary` and the tests fall back to a `C:\ALPIC` path.

## Decisions

- **Pin a commit, not a tag or branch.** One file, `.github/libmdbx.env`, holds the repository and the full commit hash.
  A tag can be moved; a hash cannot. Changing version is a one-line change.
- **Start with `e302152b`**, the commit we ship now. A failure is then caused by the new build, not by a new libmdbx.
- **Build from our own copy, `castortech/libmdbx`.** The project has disappeared from GitHub before, in 2022, so the
  build must not depend on the `Mithril-mine` mirror.
  - A separate repository with all of upstream's branches and tags, not a GitHub fork: a fork stays tied to the
    original's network on GitHub.
  - Exact copy, nothing of ours in it, except a tag `mdbx-ffm-<version>` on each commit we ship, so that commit stays
    available whatever upstream does.
  - Actions are turned off there; upstream's own workflows would run every night otherwise.
  - Updated by hand when we upgrade, without force, so rewritten upstream history cannot overwrite ours.
- **Build with upstream's CMake, Release, without the C++ API**, which Java does not use. That should also remove the
  need for the C++ runtime (`MSVCP140.dll`, `libstdc++`).

  | System | Runner | Result |
  |---|---|---|
  | Windows x86-64 | `windows-2022` | `mdbx.dll` |
  | Linux x86-64 | `ubuntu-24.04`, in a `manylinux_2_28` container | `libmdbx.so`, glibc 2.28 or later |
  | macOS 13 or later, Intel and Apple | `macos-15-intel` | one universal `libmdbx.dylib` |

- **Tools** (`mdbx_chk`, `stat`, `copy`, `dump`, `load`, `drop`, `defrag`) go in a zip for each system, for the GitHub
  release. They are not put in the jars.
- **Publishing stays manual at first**, from the PC, with the natives that GitHub built. No secrets are stored in GitHub.

## Steps

0. **Copy libmdbx** to `castortech/libmdbx`, turn off its Actions and tag `e302152b` as `mdbx-ffm-0.14.4-2`.
1. **Our code.** A Maven property for the natives folder (default: as today); `mdbx.lib.dir` for the tests; remove the
   `C:\ALPIC` fallback from `MdbxLibrary`; `__error` on macOS.
2. **`natives.yml`**, on every push and pull request: build on the three systems, check the exported functions, the glibc
   version and both macOS processor types, run `mdbx_chk` on a small database, and keep the files as artifacts.
3. **Layout check.** A small C program, built on each system, prints the size and field offsets of every struct we bind
   and the error codes. A Java test compares them with the bindings. Fix `MDBX_defrag_result` and `ENODATA` with it.
4. **Java tests** against the new natives on Windows, Linux, macOS Intel and macOS Apple: the core tests and
   `InsertTest` in separate jobs.
5. **macOS module.** Put `mdbx-ffm-osx64` in the build and in the `all` jar.
6. **Release build.** On a `v*` tag, build all jars and tool zips with checksums and attach them to a draft GitHub
   release. Then make the Central upload use those natives.

Upgrading libmdbx comes after this, with its own plan: new hash, regenerated bindings, new functions, and the license
files in `src/legal`.

## Still open

- Which version to move to: `v0.14.5` (stable) or `v0.15.1`, once they are out. It does not hold up the steps above.
- Linux on ARM. Not included; `MdbxLibrary` does not look at the processor type today.

## Central upload from GitHub

The `central` job runs on a `v*` tag after the tests, the jar checks and the draft release. It signs with the natives of
the same run and uploads. Publishing on the Portal stays a manual step (`autoPublish=false`). To turn it on, in the
settings of `castortech/mdbxjni`:

1. Settings > Environments: create `maven-central`, with a required reviewer (it has its own save button) and only `v*`
   tags allowed.
2. Add these secrets to that environment, not to the repository: `CENTRAL_USERNAME` and `CENTRAL_PASSWORD` (the Portal
   token), `MAVEN_GPG_KEY` (the armored secret key) and `MAVEN_GPG_PASSPHRASE`.
3. Settings > Secrets and variables > Actions > Variables: add the *repository* variable `CENTRAL_UPLOAD` with the value
   `true`. A variable of the environment does not work: GitHub reads it only after it has decided to run the job.

The environment comes first: GitHub creates a missing one without any protection. Until step 3 the job is skipped, and
`central-upload.sh` does the same from the PC.

## Outcome

Done, and merged into `ffm`. The first release through it is 0.14.4-3 (2026-12-21).

- `castortech/libmdbx` holds a full copy of the libmdbx repository. `natives.yml` builds the commit in
  `.github/libmdbx.env` for Windows x64, Linux x64 (glibc 2.28) and macOS (Intel and Apple silicon).
- Run 1 (50824581309) built everything and found two bugs of ours, now fixed. `MDBX_defrag_result` was read with the
  Windows layout on Linux and macOS, where the thread id has 8 bytes. `ENODATA` is 96 on macOS, not 9919.
- Its other failures were assumptions in the tests: Windows-only functions, 4 KB pages, and a default size limit that
  depends on the RAM. `InsertTest` now sets its own limit. On Windows the tests use the faster disk.
- Run 2 (50832998682) passed 7 of the 8 test jobs. `InsertTest` on Apple silicon never started, because GitHub had no
  machine free.
- Run 3 (50837342824) passed everything: all 8 test jobs, the jars check, and the `all` jar on Windows, Ubuntu 22.04 and
  both kinds of Mac.
- Added the macOS jar, `all` with three natives, the `jars` check, the `smoke` test of the finished `all` jar, the draft
  release for `v*` tags, and `central-upload.sh`, which uses the natives from GitHub. The new
  upload script has not been run.
- Added the `central` job, off for now. Its Maven command was rehearsed on Windows as version 0.14.4-3 with a throwaway
  key and no upload: 21 files, all signatures valid. It was turned on on 2026-12-21.
- The draft release takes its notes from `changelog.md`.
- `InsertTest` took 1 to 9 minutes, almost all of it waiting for the disk on 30,000 durable commits, half of them a warm-up.
  It is now three classes (`InsertTest`, `InsertReadTest`, `InsertResizeTest`) with 200 commits per test instead of 1000,
  no warm-up, and a small file that grows up to the same value sizes. The tests now check what they wrote; most did not.
  For timing, `TestRunner` or `-Dtiming=true` keeps the 1000 commits, the warm-up and the 2 GB map. With that the core
  and insert tests fit in one job per system, so a run needs two Mac test machines instead of four.
- The macOS library is built on an Intel Mac, for both processor types. Only the tests need Apple silicon.
- GitHub sometimes has no Apple silicon machine free and fails that job after 15 minutes without running it. "Re-run
  failed jobs" continues the run, also for a release.
- Release 0.14.4-3, run 50858621116 on tag `v0.14.4-3` (`6dbbbea`): the Apple silicon jobs needed two restarts for lack of
  a machine. The `central` job then signed and uploaded, and Central validated it. After publishing, from Maven Central:
  20 of 20 signatures valid, the natives identical to those GitHub built, and the `all` jar runs on Windows from an empty
  local repository.
