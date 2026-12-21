# Publish to Maven Central

Goal: release the FFM bridge to Maven Central through the Sonatype Central Portal (central.sonatype.com), under new
artifact names that match the project's rename to "MDBX FFM". mdbxjni is community open source (not a commercial
artifact), so the free Portal applies.

## Decisions

- **Coordinates.** Group `com.castortech.mdbx`, with these artifacts:

  | Today (`com.castortech.mdbxjni`) | New (`com.castortech.mdbx`) | Published |
  |---|---|---|
  | `mdbxjni-project` (parent pom) | `mdbx-ffm-project` | yes |
  | `mdbxjni` | `mdbx-ffm` | yes |
  | `mdbxjni-win64` | `mdbx-ffm-win64` | yes |
  | `mdbxjni-linux64` | `mdbx-ffm-linux64` | yes |
  | `mdbxjni-all` | `mdbx-ffm-all` | yes |
  | `mdbxjni-osx64` | `mdbx-ffm-osx64` | no (no macOS native is built) |

  Unchanged: the Java packages (`com.castortech.mdbxjni...`), so code that uses the library does not change; the
  module folder names; the GitHub repository. Central coordinates are permanent once published.
- **Versions.** `<libmdbx version>-<bridge release>`. GitHub `v0.14.4-1` was the first bridge release on libmdbx
  0.14.4, so the first Central release is `0.14.4-2`, and the repository moves to `0.14.4-2-SNAPSHOT`. A release
  sets the version without `-SNAPSHOT`, is tagged `v0.14.4-2`, then the next `-SNAPSHOT` is set.
- **Natives.** As today: Windows `mdbx.dll` from `libmdbx/bin/Release`, Linux `libmdbx.so` built on aiprod in
  `/data/iris/libmdbx`. Releases are built on Windows with both in place.

## Changes

1. **Rename** the group and artifact ids in all six poms, and the internal references (dependencies between
   modules, `Embed-Dependency` filter of the all jar).
2. **Dependencies.**
   - `logback-classic`: compile to test scope. A library must not force a logging backend on its users.
   - `guava`: compile with an open range `[30.0-jre,)` to test scope with a fixed version. Main code does not use
     it; two tests do. Same in the win64 and linux64 poms.
   - `mdbx-ffm-all` inlines the core and the natives, so its dependencies on them become `<optional>`, so users do
     not get the classes twice, and it declares `slf4j-api` and `commons-pool2` itself.
3. **Metadata.** Fix the description ("jni library"). The required elements (name, description, url, licenses,
   developers, scm) are in the parent and inherited by the effective pom of each module; check them in the bundle.
4. **Placeholder jars.** Central needs `-sources.jar` and `-javadoc.jar` next to every jar. The core has real ones.
   The win64, linux64 and all jars get placeholder jars holding a README that points to the core artifact, which
   Central explicitly allows.
5. **`central` profile** in the parent, so normal builds do not change:
   - `maven-gpg-plugin` signs every file.
   - `org.sonatype.central:central-publishing-maven-plugin` 0.12.0 with `publishingServerId=central`,
     `autoPublish=false` (each release is checked and published by hand on the Portal).
   - Modules: core, win64, linux64, all. osx64 is not built.
   - The test jar of the core is not published.
6. **Dry run.** `mvn clean deploy -P central -Dmaven.test.skip=true -Dcentral.skipUpload=true` builds the signed bundle
   (`target/central-publishing/central-bundle.zip`) without uploading. Inspect it: every artifact has its pom,
   jar, sources and javadoc jars, `.asc` signatures, and md5/sha1 checksums; the poms carry the required metadata.

## Your setup (only you can do it)

1. **Done 2026-12-20.** Sign up at central.sonatype.com.
2. **Done, verified 2026-12-21.** Add the namespace `com.castortech` and verify it with the DNS TXT record on
   `castortech.com` (DNS is hosted at Dyn; the record is live there since 2026-12-20).
3. **Done 2026-12-20.** GPG release key, `Alain Picard <picard@castortech.com>`, RSA 4096, main key only, no expiry:
   `C1C5A6C1E1D5C7525C8DB117C20746CC0F4E5344`. Its public half is on `keyserver.ubuntu.com`.
4. **Done 2026-12-20, not tested by an upload yet.** Generate a user token on the Portal and add it to `~/.m2/settings.xml` as `<server><id>central</id>`.

## Effect on IRIS

None until IRIS upgrades. `com.castortech.util.cache.libs` (iriscommon) and `hgdb_internal.store.mdbx` embed the jars
by file name (`lib/mdbxjni-0.14.4-SNAPSHOT.jar` ...); an upgrade changes those names to `mdbx-ffm-...`. The Java
packages they import stay the same.

## Outcome

Done as planned, plus four fixes the dry run turned up. Nothing was uploaded in
the dry run.

Done:
- Coordinates renamed in the six poms (group `com.castortech.mdbx`, artifacts `mdbx-ffm*`), version
  `0.14.4-2-SNAPSHOT`. Java packages, folders and the repository are unchanged.
- `logback-classic` and `guava` (now fixed at `33.8.0-jre`) are test scope; the all jar's module dependencies
  are optional, and it declares `slf4j-api` and `commons-pool2` itself.
- `src/placeholder/README.md` is the content of the placeholder sources and javadoc jars of the win64, linux64
  and all modules, built in their `central` profile.
- The parent's `central` profile adds the native and all modules, `maven-gpg-plugin` 3.2.7 and
  `central-publishing-maven-plugin` 0.12.0 (`autoPublish=false`, `skipUpload` from `-Dcentral.skipUpload`).

Found by the dry run and fixed:
- **No DLL in the win64 jar.** Its `release` profile was `activeByDefault`, which turns off when any other
  profile of the same pom is activated, and `-P central` now does that. Release is now the module's default
  properties; `-P debug` still overrides them.
- **Wrong URLs in the module poms.** Maven appends the artifactId to an inherited `<url>` and scm URLs
  (`https://github.com/castortech/mdbxjni/mdbx-ffm-win64`, a 404). The parent now sets
  `child.project.url.inherit.append.path="false"` and the three `child.scm.*` equivalents.
- **`git://` scm connection.** GitHub dropped that protocol; now `scm:git:https://...`.
- **Signing on Windows.** `gpg` started by Maven cannot start or reach `gpg-agent` (it works from Git Bash, not
  from the Java process). maven-gpg-plugin's BouncyCastle signer works: `-Dgpg.signer=bc` with the armored
  secret key in `MAVEN_GPG_KEY` and the passphrase in `MAVEN_GPG_PASSPHRASE`. Noted in the profile's comment.

Verified:
- **Dry run** with a temporary release version `0.14.4-2` (set back to `-SNAPSHOT` afterwards) and a throwaway
  passphrase-less signing key, never your key:
  `mvn clean deploy -P central -Dmaven.test.skip=true -Dcentral.skipUpload=true -Dgpg.signer=bc`.
  BUILD SUCCESS; the plugin logged that it skipped the upload.
- **Bundle** (`target/central-publishing/central-bundle.zip`, 8.3 MB, 102 entries): 5 poms and 12 jars, each
  with `.asc`, `.md5`, `.sha1`, `.sha256`, `.sha512`. All 17 signatures verify; all 34 md5/sha1 checksums match.
  No test jar.
- **Contents:** core jar 319 classes; its sources jar 98 `.java`, javadoc jar 437 html pages. win64 jar holds the
  Release `mdbx.dll`, linux64 jar the aiprod `libmdbx.so`, all jar 319 classes and both natives
  (`Bundle-NativeCode` for both, `android.os` optional). Placeholder jars hold the README.
- **Poms:** the parent declares name, description, url, licenses, developers and scm; modules inherit them
  through the parent, which is in the same bundle. Dependency scopes as above.
- **Normal build:** `mvn -o clean install -P win64,linux64,all -Dtest='*Test,!InsertTest'`: the core's 59 tests
  pass. The default win64 jar holds the Release DLL (sha256 `8daa9a21...`) and `-P debug` the Debug DLL
  (`a28c6bed...`).

Found after the first upload, 2026-12-21, and fixed before publishing:
- **License files.** libmdbx is Apache 2.0, which requires its license and NOTICE to be passed on; no jar had them.
  `src/legal` now holds our license and libmdbx's `LICENSE`, `NOTICE` and `COPYRIGHT` (from `e302152`, the commit of
  the natives), packed into every jar under `META-INF`. Refresh them when libmdbx is upgraded.
- **Crashing test.** The linux64 test JVM died on Windows, first put down to that module. The cause was
  `FfmUpcallTest.logger`: `mdbx_setup_debug_nofmt` takes a NULL logger as "do not change", so libmdbx kept calling a
  freed callback. 7 of 125 runs crashed; after the fix 0 of 159, and the linux64 module passes its 59 tests. The
  library itself keeps its logger callback in the global arena and was not affected.

The Portal validated the first upload (2026-12-21). It lacks the license files, so drop it there and upload again. The
second upload, with those files, was validated too, but was held back for the two points below; drop it as well.

Added the same day, for a third upload:
- **Javadoc.** The public classes had about 1,000 gaps. They are now documented from the code, the existing comments
  and libmdbx's `mdbx.h` (`e302152`). Only comments changed: the sources without their comments are identical. The
  internal packages `com.castortech.mdbxjni.ffm` and `ffm.gen` are left out of the Javadoc jar. The warnings that remain
  are for classes without an explicit constructor. 73 `JNI` functions are marked as always throwing
  `UnsupportedOperationException`, because the FFM bridge does not implement them.
- **Sun license.** `UnsignedInt8`, `16`, `32` and `64` come from Sun's WBEM Services under the Sun Industry Standards
  Source License 1.2, which wants a copy and a notice with the sources. Both are now in `src/legal/META-INF/wbem`. The
  license text is the SPDX copy. The pom still names Apache 2.0 only.

**Published 2026-12-21:** `0.14.4-2`, built from `bf22b74` (tag `v0.14.4-2`), from the third upload. All 34 jars, poms and
signatures on Maven Central are identical to the uploaded bundle, and Maven resolves `mdbx-ffm-all` and
`mdbx-ffm-win64` with an empty local repository. The branch is now at `0.14.4-3-SNAPSHOT`.

Left for a later release: 20 Javadoc warnings for classes without an explicit constructor, and the package version in
the manifest of the `all` jar (`0.14.4`), which differs from the source (`0.14.4-2`).

## Release steps (once your setup is done)

1. Set the release version in the six poms (`0.14.4-2`) and commit.
2. With your key exported to `MAVEN_GPG_KEY` and its passphrase in `MAVEN_GPG_PASSPHRASE`:
   `mvn clean deploy -P central -Dmaven.test.skip=true -Dgpg.signer=bc`.
3. Check the deployment at https://central.sonatype.com/publishing/deployments and press Publish.
   Then tag the commit `v0.14.4-2`.
4. Set the next `-SNAPSHOT` version and commit.
