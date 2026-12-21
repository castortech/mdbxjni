package com.castortech.mdbxjni;

/**
 * Caller-owned cache slot for one recurring key.
 * Pass the same instance into later {@link Database#getCached} calls for that key.
 */
public class CacheEntry extends JNI.MDBX_cache_entry {
	/** Creates an empty cache entry. */
	public CacheEntry() {
		JNI.mdbx_cache_init(this);
	}
}
