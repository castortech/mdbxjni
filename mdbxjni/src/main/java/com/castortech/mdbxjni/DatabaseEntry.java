package com.castortech.mdbxjni;

import java.util.Arrays;

/** A byte array holding a key or a value, with an offset and a size, for use with {@link SecondaryCursor}. */
public class DatabaseEntry {
	/* package */ byte[] data;
	/* package */ int offset = 0;
	/* package */ int size = 0;

	/*
	 * IGNORE is used to avoid returning data that is not needed. It may not be used as the key DBT in a put
	 * since the PARTIAL flag is not allowed; use UNUSED for that instead.
	 */

	/* package */static final DatabaseEntry IGNORE = new DatabaseEntry();
	/* package */static final DatabaseEntry UNUSED = new DatabaseEntry();
	/* package */ static final int INT32SZ = 4;

	/** Creates an entry without data. */
	public DatabaseEntry() {
	}

	/**
	 * Creates an entry on a whole array.
	 *
	 * @param data the array, or null
	 */
	public DatabaseEntry(final byte[] data) {
		this.data = data;
		if (data != null) {
			size = data.length;
		}
	}

	/**
	 * Creates an entry on part of an array.
	 *
	 * @param data the array
	 * @param offset where the data starts
	 * @param size the number of bytes
	 */
	public DatabaseEntry(final byte[] data, final int offset, final int size) {
		this.data = data;
		this.offset = offset;
		this.size = size;
	}

	/** {@return the data of this entry, or null} */
	public byte[] getData() {
		// if (data == null)
		// return null;
		//
		// System.arraycopy(data, offset, data, 0, size);
		return data;
	}

	/**
	 * Sets part of an array as data.
	 *
	 * @param data the array
	 * @param offset where the data starts
	 * @param size the number of bytes
	 */
	public void setData(final byte[] data, final int offset, final int size) {
		this.data = data;
		this.offset = offset;
		this.size = size;
	}

	/**
	 * Sets the whole array as data.
	 *
	 * @param data the array, or null
	 */
	public void setData(final byte[] data) {
		setData(data, 0, (data == null) ? 0 : data.length);
	}

	/** {@return where the data starts in the array} */
	public int getOffset() {
		return offset;
	}

	/**
	 * Sets where the data starts.
	 *
	 * @param offset the offset in the array
	 */
	public void setOffset(final int offset) {
		this.offset = offset;
	}

	/** {@return the number of bytes} */
	public int getSize() {
		return size;
	}

	/**
	 * Sets the number of bytes.
	 *
	 * @param size the size in bytes
	 */
	public void setSize(final int size) {
		this.size = size;
	}

	@Override
	public boolean equals(Object o) {
		if (!(o instanceof DatabaseEntry)) {
			return false;
		}
		DatabaseEntry e = (DatabaseEntry)o;
		if (data == null && e.data == null) {
			return true;
		}
		if (data == null || e.data == null) {
			return false;
		}
		if (size != e.size) {
			return false;
		}
		for (int i = 0; i < size; i += 1) {
			if (data[offset + i] != e.data[e.offset + i]) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Returns a hash code based on the data value.
	 */
	@Override
	public int hashCode() {
		int hash = 0;
		if (data != null) {
			for (int i = 0; i < size; i += 1) {
				hash += data[offset + i];
			}
		}
		return hash;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "DatabaseEntry [data=" + Arrays.toString(data) + ", offset=" + offset + ", size=" + size + "]";
	}
}