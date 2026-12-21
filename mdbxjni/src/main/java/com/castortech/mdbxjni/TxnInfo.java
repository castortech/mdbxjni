package com.castortech.mdbxjni;

/** Information about a transaction. Sizes are in bytes. */
public class TxnInfo {
	private final long id;
	private final long readerLag;
	private final long spaceUsed;
	private final long spaceLimitSoft;
	private final long spaceLimitHard;
	private final long spaceRetired;
	private final long spaceLeftover;
	private final long spaceDirty;
	private final long pageGets;

	TxnInfo(JNI.MDBX_txn_info rc) {
		id = rc.txn_id;
		readerLag = rc.txn_reader_lag;
		spaceUsed = rc.txn_space_used;
		spaceLimitSoft = rc.txn_space_limit_soft;
		spaceLimitHard = rc.txn_space_limit_hard;
		spaceRetired = rc.txn_space_retired;
		spaceLeftover = rc.txn_space_leftover;
		spaceDirty = rc.txn_space_dirty;
		pageGets = rc.txn_pget;
	}

	/** {@return the transaction id; for a read-only transaction, the id of the snapshot being read} */
	public long getId() {
		return id;
	}

	/**
	 * {@return for a read-only transaction, how many transactions were committed since it started; for a write
	 * transaction, the lag of the oldest reader, available after a scan of the reader table}
	 */
	public long getReaderLag() {
		return readerLag;
	}

	/** {@return the space used, up to the last used database page} */
	public long getSpaceUsed() {
		return spaceUsed;
	}

	/** {@return the current size of the database file} */
	public long getSpaceLimitSoft() {
		return spaceLimitSoft;
	}

	/** {@return the upper limit of the database file size} */
	public long getSpaceLimitHard() {
		return spaceLimitHard;
	}

	/**
	 * {@return for a read-only transaction, the size of the pages retired since its snapshot; for a write
	 * transaction, the size of the pages it has retired so far}
	 */
	public long getSpaceRetired() {
		return spaceRetired;
	}

	/**
	 * {@return for a read-only transaction, the space writers can still use before the Handle-Slow-Readers
	 * callback is called; for a write transaction, the space left before {@code MDBX_TXN_FULL}}
	 */
	public long getSpaceLeftover() {
		return spaceLeftover;
	}

	/**
	 * {@return for a read-only transaction, the space that becomes reusable when only this transaction ends,
	 * available after a scan of the reader table; for a write transaction, the size of its dirty pages}
	 */
	public long getSpaceDirty() {
		return spaceDirty;
	}

	/**
	 * {@return Page-get count. Zero unless libmdbx was built with page-get statistics}
	 */
	public long getPageGets() {
		return pageGets;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "TxnInfo [" +
				"id=" + id +
				", readerLag=" + readerLag +
				", spaceUsed=" + spaceUsed +
				", spaceLimitSoft=" + spaceLimitSoft +
				", spaceLimitHard=" + spaceLimitHard +
				", spaceRetired=" + spaceRetired +
				", spaceLeftover=" + spaceLeftover +
				", spaceDirty=" + spaceDirty +
				", pageGets=" + pageGets +
				"]";
	}
}