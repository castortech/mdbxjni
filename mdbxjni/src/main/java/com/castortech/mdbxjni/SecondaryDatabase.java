package com.castortech.mdbxjni;

/**
 * An index on a primary database. It maps secondary keys, made by a {@link SecondaryKeyCreator}, to primary
 * keys. It is updated through its primary database, so its own {@code put} methods throw {@link
 * UnsupportedOperationException}.
 */
public class SecondaryDatabase extends Database {
	private final Database primaryDatabase;
	private final SecondaryDbConfig config;

	/* package */SecondaryDatabase(Env env, Database primaryDatabase, long self, String name, SecondaryDbConfig config) {
		super(env, self, name);
		this.primaryDatabase = primaryDatabase;
		this.config = config;
	}

	@Override
	public Cursor openCursor(final Transaction txn) {
		return openSecondaryCursor(txn);
	}

	@Override
	public SecondaryCursor openSecondaryCursor(final Transaction tx) {
		return super.openSecondaryCursor(tx);
	}

	/** {@return the primary database} */
	public Database getPrimaryDatabase() {
		return primaryDatabase;
	}

	/**
	 * Closes this database. Its primary database no longer updates it, so records written from then on are missing
	 * from it when it is opened again.
	 */
	@Override
	public void close() {
		primaryDatabase.dissociate(this);
		super.close();
	}

	@Override
	public void drop(Transaction tx, boolean delete) {
		super.drop(tx, delete);
		if (delete) {
			primaryDatabase.dissociate(this);
		}
	}

	@Override
	public DatabaseConfig getConfig() {
		return config;
	}

	/**
	 * Gets the primary key stored under a secondary key. The pair must exist.
	 *
	 * @param tx transaction handle
	 * @param key the secondary key
	 * @param pKey the primary key
	 * @return the primary key
	 */
	public byte[] get(Transaction tx, byte[] key, byte[] pKey) {
		Cursor cursor = openCursor(tx);
		try {
			Entry entry = cursor.get(CursorOp.GET_BOTH, key, pKey);
		return entry.getValue();
		}
		finally {
			cursor.close();
		}
	}

	/**
	 * Stores an index entry. The primary database calls this; applications write to the primary database
	 * instead.
	 *
	 * @param tx transaction handle
	 * @param key the secondary key
	 * @param value the primary key
	 * @return always null
	 */
	public byte[] internalPut(Transaction tx, byte[] key, byte[] value) {
		return super.put(tx, key, value, 0);
	}

	/**
	 * Not implemented.
	 *
	 * @param tx transaction handle
	 * @param key the secondary key
	 * @param pKey the primary key
	 * @return always null
	 */
	public byte[] getSearchBoth(Transaction tx, byte[] key, byte[] pKey) {
		return null;
	}

	@Override
	public byte[] put(byte[] key, byte[] value) {
		throw new UnsupportedOperationException();
	}

	@Override
	public byte[] put(byte[] key, byte[] value, int flags) {
		throw new UnsupportedOperationException();
	}

	@Override
	public byte[] put(Transaction tx, byte[] key, byte[] value) {
		throw new UnsupportedOperationException();
	}

	@Override
	public byte[] put(Transaction tx, byte[] key, byte[] value, int flags) {
		throw new UnsupportedOperationException();
	}
}