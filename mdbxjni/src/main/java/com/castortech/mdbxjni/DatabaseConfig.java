package com.castortech.mdbxjni;

import java.util.Comparator;

/** Options for opening a database. */
public class DatabaseConfig implements Cloneable {
	/** See {@link JNI#MDBX_REVERSEKEY}. */
	private boolean reverseKey = false;
	/** See {@link JNI#MDBX_DUPSORT}. */
	private boolean dupSort = false;
	/** See {@link JNI#MDBX_DUPFIXED}. */
	private boolean dupFixed = false;
	/** See {@link JNI#MDBX_INTEGERKEY}. */
	private boolean integerKey = false;
	/** See {@link JNI#MDBX_INTEGERDUP}. */
	private boolean integerDup = false;
	/** See {@link JNI#MDBX_REVERSEDUP}. */
	private boolean reverseDup = false;
	/** See {@link JNI#MDBX_CREATE}. */
	private boolean create = false;
	/** See {@link JNI#MDBX_ACCEDE}. */
	private boolean accede = false;

	private Comparator<byte[]> keyComparator;
	private Comparator<byte[]> dataComparator;

	/** Creates a configuration with all options off. */
	public DatabaseConfig() {
	}

	/**
	 * Creates a configuration from flags.
	 *
	 * @param flags options from {@link Constants}, combined with OR
	 */
	public DatabaseConfig(int flags) {
		if ((flags & Constants.REVERSEKEY) == Constants.REVERSEKEY) {
			setReverseKey(true);
		}

		if ((flags & Constants.REVERSEDUP) == Constants.REVERSEDUP) {
			setReverseDup(true);
		}

		if ((flags & Constants.DUPSORT) == Constants.DUPSORT) {
			setDupSort(true);
		}

		if ((flags & Constants.DUPFIXED) == Constants.DUPFIXED) {
			setDupFixed(true);
		}

		if ((flags & Constants.INTEGERKEY) == Constants.INTEGERKEY) {
			setIntegerKey(true);
		}

		if ((flags & Constants.INTEGERDUP) == Constants.INTEGERDUP) {
			setIntegerDup(true);
		}

		if ((flags & Constants.CREATE) == Constants.CREATE) {
			setCreate(true);
		}

		if ((flags & EnvFlags.ACCEDE) == EnvFlags.ACCEDE) {
			setAccede(true);
		}
	}

	/**
	 * {@return true if keys are compared from their end to their start}
	 *
	 * @see JNI#MDBX_REVERSEKEY
	 */
	public boolean isReverseKey() {
		return reverseKey;
	}

	/**
	 * Sets whether keys are compared from their end to their start.
	 *
	 * @param reverseKey true to turn this on
	 * @see JNI#MDBX_REVERSEKEY
	 */
	public void setReverseKey(boolean reverseKey) {
		this.reverseKey = reverseKey;
	}

	/**
	 * {@return true if a key can have several values, kept in order}
	 *
	 * @see JNI#MDBX_DUPSORT
	 */
	public boolean isDupSort() {
		return dupSort;
	}

	/**
	 * Sets whether a key can have several values, kept in order.
	 *
	 * @param dupSort true to turn this on
	 * @see JNI#MDBX_DUPSORT
	 */
	public void setDupSort(boolean dupSort) {
		this.dupSort = dupSort;
	}

	/**
	 * {@return true if all values of a key have the same size; this needs {@code dupSort}}
	 *
	 * @see JNI#MDBX_DUPFIXED
	 */
	public boolean isDupFixed() {
		return dupFixed;
	}

	/**
	 * Sets whether all values of a key have the same size; this needs {@code dupSort}.
	 *
	 * @param dupFixed true to turn this on
	 * @see JNI#MDBX_DUPFIXED
	 */
	public void setDupFixed(boolean dupFixed) {
		this.dupFixed = dupFixed;
	}

	/**
	 * {@return true if keys are 4 or 8 byte integers in native byte order}
	 *
	 * @see JNI#MDBX_INTEGERKEY
	 */
	public boolean isIntegerKey() {
		return integerKey;
	}

	/**
	 * Sets whether keys are 4 or 8 byte integers in native byte order.
	 *
	 * @param integerKey true to turn this on
	 * @see JNI#MDBX_INTEGERKEY
	 */
	public void setIntegerKey(boolean integerKey) {
		this.integerKey = integerKey;
	}

	/**
	 * {@return true if duplicate values are integers in native byte order}
	 *
	 * @see JNI#MDBX_INTEGERDUP
	 */
	public boolean isIntegerDup() {
		return integerDup;
	}

	/**
	 * Sets whether duplicate values are integers in native byte order.
	 *
	 * @param integerDup true to turn this on
	 * @see JNI#MDBX_INTEGERDUP
	 */
	public void setIntegerDup(boolean integerDup) {
		this.integerDup = integerDup;
	}

	/**
	 * {@return true if duplicate values are compared from their end to their start}
	 *
	 * @see JNI#MDBX_REVERSEDUP
	 */
	public boolean isReverseDup() {
		return reverseDup;
	}

	/**
	 * Sets whether duplicate values are compared from their end to their start.
	 *
	 * @param reverseDup true to turn this on
	 * @see JNI#MDBX_REVERSEDUP
	 */
	public void setReverseDup(boolean reverseDup) {
		this.reverseDup = reverseDup;
	}

	/**
	 * {@return true if the database is created if it does not exist}
	 *
	 * @see JNI#MDBX_CREATE
	 */
	public boolean isCreate() {
		return create;
	}

	/**
	 * Sets whether the database is created if it does not exist.
	 *
	 * @param create true to turn this on
	 * @see JNI#MDBX_CREATE
	 */
	public void setCreate(boolean create) {
		this.create = create;
	}

	/**
	 * {@return true if an existing database is opened whatever flags it was created with}
	 *
	 * @see JNI#MDBX_ACCEDE
	 */
	public boolean isAccede() {
		return accede;
	}

	/**
	 * Sets whether an existing database is opened whatever flags it was created with.
	 *
	 * @param accede true to turn this on
	 * @see JNI#MDBX_ACCEDE
	 */
	public void setAccede(boolean accede) {
		this.accede = accede;
	}

	/** {@return the comparator for keys, or null for the default order} */
	public Comparator<byte[]> getKeyComparator() {
		return keyComparator;
	}

	/**
	 * Sets the comparator for keys. It must give the same order each time the database is opened.
	 *
	 * @param keyComparator the comparator, or null for the default order
	 */
	public void setKeyComparator(Comparator<byte[]> keyComparator) {
		this.keyComparator = keyComparator;
	}

	/** {@return the comparator for duplicate values, or null for the default order} */
	public Comparator<byte[]> getDataComparator() {
		return dataComparator;
	}

	/**
	 * Sets the comparator for duplicate values. It must give the same order each time the database is opened.
	 *
	 * @param dataComparator the comparator, or null for the default order
	 */
	public void setDataComparator(Comparator<byte[]> dataComparator) {
		this.dataComparator = dataComparator;
	}

	@Override
	protected Object clone() throws CloneNotSupportedException {
		return super.clone();
	}

	/**
	 * Returns a copy of this configuration object.
	 *
	 * @return the copy
	 */
	public DatabaseConfig cloneConfig() {
		try {
			return (DatabaseConfig)super.clone();
		}
		catch (CloneNotSupportedException willNeverOccur) {
			return null;
		}
	}
}