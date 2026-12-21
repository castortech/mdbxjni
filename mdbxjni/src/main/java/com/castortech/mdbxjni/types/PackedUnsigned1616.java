package com.castortech.mdbxjni.types;

/** Two unsigned 16-bit numbers packed in one int. */
public final class PackedUnsigned1616 {
	private static final int RIGHT = 0xFFFF;

	private final int field;

	/**
	 * Creates an object from a packed value.
	 *
	 * @param field the packed value
	 */
	public PackedUnsigned1616(int field) {
		this.field = field;
	}

	/**
	 * Creates an object from two numbers.
	 *
	 * @param left the number for the upper 16 bits
	 * @param right the number for the lower 16 bits
	 */
	public PackedUnsigned1616(int left, int right) {
		field = (left << 16) | (right & RIGHT);
	}

	/** {@return the number in the upper 16 bits} */
	public int getLeft() {
		return field >>> 16; // >>> operator 0-fills from left
	}

	/** {@return the number in the lower 16 bits} */
	public int getRight() {
		return field & RIGHT;
	}

	/** {@return the packed value} */
	public int getPackedValue() {
		return field;
	}
}