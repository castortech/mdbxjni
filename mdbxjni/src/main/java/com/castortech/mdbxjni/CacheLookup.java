package com.castortech.mdbxjni;

/**
 * Value bytes and cache status from one get-cached call.
 * Each call returns its own lookup. The reused object is the {@link CacheEntry}.
 */
public final class CacheLookup {
	private final byte[] value;
	private final CacheStatus status;

	/**
	 * Creates a lookup result.
	 *
	 * @param value the value found, or null
	 * @param status the cache status of the call
	 */
	public CacheLookup(byte[] value, CacheStatus status) {
		this.value = value;
		this.status = status;
	}

	/** {@return the value found, or null} */
	public byte[] getValue() {
		return value;
	}

	/** {@return the cache status of the call} */
	public CacheStatus getStatus() {
		return status;
	}
}
