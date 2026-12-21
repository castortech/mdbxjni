package com.castortech.mdbxjni;

/** Version of the libmdbx library in use. */
public class VersionInfo {
	/** Major version number. */
	public int major;
	/** Minor version number. */
	public int minor;
	/** Patch number. */
	public int patch;
	/** Tweak number. */
	public int tweak;
	/** Semantic Versioning pre-release text. */
	public String semverPrerelease;
	/** Date of the source commit. */
	public String git_datetime;
	/** Tree hash of the sources. */
	public String git_tree;
	/** Hash of the source commit. */
	public String git_commit;
	/** Output of {@code git describe} for the sources. */
	public String git_describe;
	/** Anchor that identifies the exact sources. */
	public String sourcery;

	VersionInfo(JNI.MDBX_version_info rc) {
		major = rc.major;
		minor = rc.minor;
		patch = rc.patch;
		tweak = rc.tweak;
		semverPrerelease = text(rc.semver_prerelease);
		git_datetime = text(rc.git_datetime);
		git_tree = text(rc.git_tree);
		git_commit = text(rc.git_commit);
		git_describe = text(rc.git_describe);
		sourcery = text(rc.sourcery);
	}

	private static String text(char[] value) {
		return value == null ? "" : new String(value);
	}

	/** {@return the major version number} */
	public int getMajor() {
		return major;
	}

	/** {@return the minor version number} */
	public int getMinor() {
		return minor;
	}

	/** {@return the patch number} */
	public int getPatch() {
		return patch;
	}

	/** {@return the tweak number} */
	public int getTweak() {
		return tweak;
	}

	/** {@return the Semantic Versioning pre-release text} */
	public String getSemverPrerelease() {
		return semverPrerelease;
	}

	/** {@return the date of the source commit} */
	public String getGit_datetime() {
		return git_datetime;
	}

	/** {@return the tree hash of the sources} */
	public String getGit_tree() {
		return git_tree;
	}

	/** {@return the hash of the source commit} */
	public String getGit_commit() {
		return git_commit;
	}

	/** {@return the output of {@code git describe} for the sources} */
	public String getGit_describe() {
		return git_describe;
	}

	/** {@return the anchor that identifies the exact sources} */
	public String getSourcery() {
		return sourcery;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "{" +
				"major=" + major +
				", minor=" + minor +
				", patch=" + patch +
				", tweak=" + tweak +
				", semverPrerelease=" + semverPrerelease +
				", git_datetime=" + git_datetime +
				", git_tree=" + git_tree +
				", git_commit=" + git_commit +
				", git_describe=" + git_describe +
				", sourcery=" + sourcery +
				"]";
	}
}