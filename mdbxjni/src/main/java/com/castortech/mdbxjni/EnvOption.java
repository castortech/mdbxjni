package com.castortech.mdbxjni;

/** A runtime option of an environment with its value. See {@link EnvOptions} for the options. */
public class EnvOption {
	private final int option;
	private final long value;

	/**
	 * Creates an option setting.
	 *
	 * @param option the option, from {@link EnvOptions}
	 * @param value the value to set
	 */
	public EnvOption(int option, long value) {
		this.option = option;
		this.value = value;
	}

	/** {@return the option, from {@link EnvOptions}} */
	public int getOption() {
		return option;
	}

	/** {@return the value to set} */
	public long getValue() {
		return value;
	}
}