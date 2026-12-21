package com.castortech.mdbxjni;

/** A key/value pair with the number of values stored under its key. */
public class EntryCount extends Entry {
	private final long valuesCount;

	/**
	 * Creates an entry.
	 *
	 * @param key the key
	 * @param value the value
	 * @param valuesCount the number of values under the key
	 */
	public EntryCount(byte[] key, byte[] value, long valuesCount) {
		super(key, value);
		this.valuesCount = valuesCount;
	}

	/** {@return the number of values stored under the key} */
	public long getValuesCount() {
		return valuesCount;
	}
}