#!/bin/bash
# Signed upload of mdbx-ffm to the Central Portal, with the natives that GitHub built for this commit. The upload is
# held there until somebody presses Publish.
#   RELEASE_KEY=<key id> ./central-upload.sh             build, sign, upload for validation
#   RELEASE_KEY=<key id> ./central-upload.sh --dry-run   build and sign only
# Needs JAVA_HOME (JDK 25), mvn, gpg, gh and the Portal token as server "central" in ~/.m2/settings.xml.
set -euo pipefail
cd "$(dirname "$0")"
: "${RELEASE_KEY:?Set RELEASE_KEY to the id of the signing key}"
SKIP=false; [ "${1:-}" = "--dry-run" ] && SKIP=true

if [ $SKIP = false ] && [ -n "$(git status --porcelain)" ]; then echo "Uncommitted changes, stopping."; exit 1; fi
if grep -q -- '-SNAPSHOT</version>' pom.xml mdbxjni*/pom.xml; then echo "Version is still a -SNAPSHOT, stopping."; exit 1; fi

COMMIT=$(git rev-parse HEAD)
RUN=$(gh run list --workflow natives.yml --commit "$COMMIT" --status success --limit 1 --json databaseId --jq '.[].databaseId')
[ -n "$RUN" ] || { echo "No successful natives run on GitHub for commit $COMMIT, stopping."; exit 1; }
rm -rf target/natives && mkdir -p target/natives/all
gh run download "$RUN" --pattern 'native-*' --dir target/natives
cp target/natives/native-*/*mdbx.* target/natives/all/
NATIVES=$PWD/target/natives; command -v cygpath > /dev/null && NATIVES=$(cygpath -m "$NATIVES")
sha256sum target/natives/all/*

IFS= read -rsp "Passphrase for key $RELEASE_KEY: " MAVEN_GPG_PASSPHRASE; echo
export MAVEN_GPG_PASSPHRASE
MAVEN_GPG_KEY="$(printf '%s\n' "$MAVEN_GPG_PASSPHRASE" | gpg --batch --pinentry-mode loopback --passphrase-fd 0 --armor --export-secret-keys "$RELEASE_KEY")" || { echo "Could not export the key: wrong passphrase?"; exit 1; }
[ -n "$MAVEN_GPG_KEY" ] || { echo "Key $RELEASE_KEY not found."; exit 1; }
export MAVEN_GPG_KEY

# No "clean" on the parent: it would delete target/natives.
rm -rf mdbxjni*/target target/central-publishing target/central-staging
mvn -B deploy -P central -Dmaven.test.skip=true -Dgpg.signer=bc "-Dmdbx.native.dir=$NATIVES/all" -Dcentral.skipUpload=$SKIP
