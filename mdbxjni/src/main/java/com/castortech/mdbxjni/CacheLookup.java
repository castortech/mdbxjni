package com.castortech.mdbxjni;

/**
 * Value bytes and cache status from one get-cached call.
 * Each call returns its own lookup. The reused object is the {@link CacheEntry}.
 */
public final class CacheLookup {
	private final byte[] value;
	private final CacheStatus status;

	public CacheLookup(byte[] value, CacheStatus status) {
		this.value = value;
		this.status = status;
	}

	public byte[] getValue() {
		return value;
	}

	public CacheStatus getStatus() {
		return status;
	}
}
