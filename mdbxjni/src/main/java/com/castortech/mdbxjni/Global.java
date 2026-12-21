package com.castortech.mdbxjni;

import static com.castortech.mdbxjni.JNI.*;
import static com.castortech.mdbxjni.Util.checkErrorCode;

/** Limits of the libmdbx build in use and information about system memory. */
public class Global {

	/** {@return the smallest page size in bytes} */
	public long getMinPageSize() {
		return mdbx_limits_pgsize_min();
	}

	/** {@return the largest page size in bytes} */
	public long getMaxPageSize() {
		return mdbx_limits_pgsize_max();
	}

	/**
	 * Returns the smallest possible database size.
	 *
	 * @param pageSize the database page size in bytes
	 * @return the size in bytes, or -1 if the page size is invalid
	 */
	public long getMinDbSize(long pageSize) {
		return mdbx_limits_dbsize_min(pageSize);
	}

	/**
	 * Returns the largest possible database size.
	 *
	 * @param pageSize the database page size in bytes
	 * @return the size in bytes, or -1 if the page size is invalid
	 */
	public long getMaxDbSize(long pageSize) {
		return mdbx_limits_dbsize_max(pageSize);
	}

	/**
	 * Returns the largest possible size of a write transaction.
	 *
	 * @param pageSize the database page size in bytes
	 * @return the size in bytes, or -1 if the page size is invalid
	 */
	public long getMaxTxnSize(long pageSize) {
		return mdbx_limits_txnsize_max(pageSize);
	}

	/**
	 * Returns the smallest possible key size.
	 *
	 * @param flags the database flags
	 * @return the size in bytes
	 */
	public long getMinKeySize(int flags) {
		return mdbx_limits_keysize_min(flags);
	}

	/**
	 * Returns the largest possible key size.
	 *
	 * @param pageSize the database page size in bytes
	 * @param flags the database flags
	 * @return the size in bytes, or -1 if the page size is invalid
	 */
	public long getMaxKeySize(long pageSize, int flags) {
		return mdbx_limits_keysize_max(pageSize, flags);
	}

	/**
	 * Returns the smallest possible value size.
	 *
	 * @param flags the database flags
	 * @return the size in bytes
	 */
	public long getMinValSize(int flags) {
		return mdbx_limits_valsize_min(flags);
	}

	/**
	 * Returns the largest possible value size.
	 *
	 * @param pageSize the database page size in bytes
	 * @param flags the database flags
	 * @return the size in bytes, or -1 if the page size is invalid
	 */
	public long getMaxValSize(long pageSize, int flags) {
		return mdbx_limits_valsize_max(pageSize, flags);
	}

	/** {@return the size and use of the system memory} */
	public RamInfo getSysRamInfo() {
		long[] pgSz = new long[1];
		long[] totPg = new long[1];
		long[] avPg = new long[1];
		checkErrorCode(null, mdbx_get_sysraminfo(pgSz, totPg, avPg));
		return new RamInfo(pgSz[0], totPg[0], avPg[0]);
	}
}