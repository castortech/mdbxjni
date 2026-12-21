package com.castortech.mdbxjni;

/**
 * Status of a {@link Database#getCached} or {@link Database#getCachedParallel} call.
 * {@link #toString()} is the short name: {@code REFRESHED}, {@code HIT}, {@code CONFIRMED}, {@code DIRTY}.
 */
public enum CacheStatus {
	/** An error other than "not found" occurred. */
	ERROR(JNI.MDBX_CACHE_ERROR, "ERROR"),
	/** The transaction is too old to use the cache entry, so the cache was bypassed. */
	BEHIND(JNI.MDBX_CACHE_BEHIND, "BEHIND"),
	/** The value is correct but could not be cached, because of the history of the data. */
	UNABLE(JNI.MDBX_CACHE_UNABLE, "UNABLE"),
	/** Another thread was updating the cache entry, so the cache was bypassed. */
	RACE(JNI.MDBX_CACHE_RACE, "RACE"),
	/** The value is correct but not cached, because its change has not been committed yet. */
	DIRTY(JNI.MDBX_CACHE_DIRTY, "DIRTY"),
	/** The value came from the cache entry, which was already up to date. */
	HIT(JNI.MDBX_CACHE_HIT, "HIT"),
	/** The value came from the cache, and the entry was updated to reflect recently committed transactions. */
	CONFIRMED(JNI.MDBX_CACHE_CONFIRMED, "CONFIRMED"),
	/** The value was read from the database and put into the cache entry. */
	REFRESHED(JNI.MDBX_CACHE_REFRESHED, "REFRESHED");

	private final int code;
	private final String label;

	CacheStatus(int code, String label) {
		this.code = code;
		this.label = label;
	}

	/** {@return the raw {@code MDBX_cache_status} value} */
	public int getCode() {
		return code;
	}

	@Override
	public String toString() {
		return label;
	}

	/**
	 * Finds the status for a raw code.
	 *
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
