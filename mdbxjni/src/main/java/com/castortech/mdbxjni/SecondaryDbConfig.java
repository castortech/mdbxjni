package com.castortech.mdbxjni;

/** Configuration of a {@link SecondaryDatabase}. */
public class SecondaryDbConfig extends DatabaseConfig implements Cloneable {
	private boolean allowPopulate = false;
	private boolean immutableSecondaryKey = false;
	private SecondaryKeyCreator keyCreator = DefaultSecondaryKeyCreator.getInstance();

	/** Creates a configuration that uses the whole primary value as the secondary key. */
	public SecondaryDbConfig() {
	}

	/**
	 * Stores a setting that currently has no effect.
	 *
	 * @param allowPopulate the value to keep
	 */
	public void setAllowPopulate(final boolean allowPopulate) {
		this.allowPopulate = allowPopulate;
	}

	/** {@return the value set with {@link #setAllowPopulate(boolean)}} */
	public boolean getAllowPopulate() {
		return allowPopulate;
	}

	/**
	 * Stores a setting that currently has no effect.
	 *
	 * @param immutableSecondaryKey the value to keep
	 */
	public void setImmutableSecondaryKey(final boolean immutableSecondaryKey) {
		this.immutableSecondaryKey = immutableSecondaryKey;
	}

	/** {@return the value set with {@link #setImmutableSecondaryKey(boolean)}} */
	public boolean getImmutableSecondaryKey() {
		return immutableSecondaryKey;
	}

	/**
	 * Sets how secondary keys are made.
	 *
	 * @param keyCreator the key creator
	 */
	public void setKeyCreator(final SecondaryKeyCreator keyCreator) {
		this.keyCreator = keyCreator;
	}

	/** {@return the key creator} */
	public SecondaryKeyCreator getKeyCreator() {
		return keyCreator;
	}
}