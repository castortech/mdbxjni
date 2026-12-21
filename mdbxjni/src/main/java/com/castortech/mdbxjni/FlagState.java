package com.castortech.mdbxjni;

/** The flags of a database and the state of its handle within a transaction. */
public class FlagState {
	private final int flag;
	private final int state;

	/**
	 * Creates a result.
	 *
	 * @param flag the database flags
	 * @param state the {@code MDBX_DBI_*} state bits
	 */
	public FlagState(int flag, int state) {
		super();
		this.flag = flag;
		this.state = state;
	}

	/** {@return the database flags} */
	public int getFlag() {
		return flag;
	}

	/** {@return the {@code MDBX_DBI_*} state bits} */
	public int getState() {
		return state;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "FlagState [" +
				"flag=" + flag +
				", state=" + state +
				"]";
	}
}