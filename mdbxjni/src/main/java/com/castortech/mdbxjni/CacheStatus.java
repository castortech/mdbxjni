package com.castortech.mdbxjni;

/**
 * Status of a {@link Database#getCached} or {@link Database#getCachedParallel} call.
 * {@link #toString()} is the short name: {@code REFRESHED}, {@code HIT}, {@code CONFIRMED}, {@code DIRTY}.
 */
public enum CacheStatus {
	ERROR(JNI.MDBX_CACHE_ERROR, "ERROR"),
	BEHIND(JNI.MDBX_CACHE_BEHIND, "BEHIND"),
	UNABLE(JNI.MDBX_CACHE_UNABLE, "UNABLE"),
	RACE(JNI.MDBX_CACHE_RACE, "RACE"),
	DIRTY(JNI.MDBX_CACHE_DIRTY, "DIRTY"),
	HIT(JNI.MDBX_CACHE_HIT, "HIT"),
	CONFIRMED(JNI.MDBX_CACHE_CONFIRMED, "CONFIRMED"),
	REFRESHED(JNI.MDBX_CACHE_REFRESHED, "REFRESHED");

	private final int code;
	private final String label;

	CacheStatus(int code, String label) {
		this.code = code;
		this.label = label;
	}

	public int getCode() {
		return code;
	}

	@Override
	public String toString() {
		return label;
	}

	/**
	 * @param code
	 *            the raw {@code MDBX_cache_status} value
	 * @return the matching status, or null when no constant has that code
	 */
	public static CacheStatus fromCode(int code) {
		for (CacheStatus status : values()) {
			if (status.code == code) {
				return status;
			}
		}
		return null;
	}
}
