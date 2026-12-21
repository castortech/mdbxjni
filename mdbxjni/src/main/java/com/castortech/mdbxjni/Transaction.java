/**
 * Copyright (C) 2013, RedHat, Inc.
 *
 *    http://www.redhat.com/
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castortech.mdbxjni;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.castortech.mdbxjni.JNI.MDBX_txn_info;

import static com.castortech.mdbxjni.JNI.*;
import static com.castortech.mdbxjni.Util.checkArgNotNull;
import static com.castortech.mdbxjni.Util.checkErrorCode;

/**
 * A transaction handle.
 *
 * @author <a href="http://hiramchirino.com">Hiram Chirino</a>
 */
public class Transaction extends NativeObject implements Closeable {
	private static final Logger log = LoggerFactory.getLogger(Transaction.class);

	private final boolean readOnly;
	private final long threadId;
	private final Env env;

	/**
	 * Special user controlled object that can be added to a transaction to capture various information or
	 * metrics.
	 *
	 * There is no format and how to use and handle is left to the user.
	 */
	private Object logData;

	Transaction(Env env, long self, boolean readOnly) {
		super(self);
		threadId = Thread.currentThread().getId();
		this.env = env;
		this.readOnly = readOnly;
	}

	/**
	 * {@return true if the transaction is read only}
	 */
	public boolean isReadOnly() {
		return readOnly;
	}

	/**
	 * Transaction are associated with a specific thread and will throw an MDBX_THREAD_MISMATCH if used with the
	 * wrong thread. This method provides visibility into the creating thread.
	 *
	 * @return the id of the thread that created this transaction
	 */
	public long getThreadId() {
		return threadId;
	}

	/**
	 * <p>
	 * Return the transaction's ID.
	 * </p>
	 *
	 * This returns the identifier associated with this transaction. For a read-only transaction, this
	 * corresponds to the snapshot being read; concurrent readers will frequently have the same transaction ID.
	 *
	 * @return A transaction ID, valid if input is an active transaction.
	 */
	public long getId() {
		return mdbx_txn_id(pointer());
	}

	/**
	 * <p>
	 * Renew a read-only transaction.
	 * </p>
	 *
	 * This acquires a new reader lock for a transaction handle that had been released by #mdb_txn_reset(). It
	 * must be called before a reset transaction may be used again.
	 */
	public void renew() {
		checkErrorCode(env, this, mdbx_txn_renew(pointer()));
	}

	/**
	 * <p>
	 * Park this read-only transaction.
	 * </p>
	 * A parked reader no longer holds back the recycling of old MVCC snapshots: a writer that runs short of space
	 * may oust it instead of growing the database. This is the libmdbx remedy for long-lived readers (slow
	 * backups, readers waiting on user input, and so on). Park a reader whenever it pauses between reads, then
	 * call {@link #unpark(boolean)} before reading again, or pass {@code autoUnpark = true} so the next read
	 * unparks it.
	 * <p>
	 * Fails with {@link MDBXException.Status#EPERM} in no-lock (read-only without LCK file) mode.
	 *
	 * @param autoUnpark
	 *            when true, the next data access unparks the transaction implicitly
	 * @see <a href="https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers">MVCC
	 *      and long-lived readers</a>
	 */
	public void park(boolean autoUnpark) {
		checkErrorCode(env, this, mdbx_txn_park(pointer(), autoUnpark ? 1 : 0));
	}

	/**
	 * <p>
	 * Unpark a transaction parked by {@link #park(boolean)}.
	 * </p>
	 * Does nothing if the transaction is not parked.
	 *
	 * @param restartIfOusted
	 *            if a writer ousted the transaction while it was parked: when true, restart it on the latest
	 *            snapshot (like {@link #renew()}); when false, leave it reset and throw
	 * @return true if the transaction had been ousted and was restarted, so it now reads a <b>newer</b> snapshot
	 *         than before parking; false if the original snapshot is still in place
	 * @throws MDBXException
	 *             with {@link MDBXException.Status#OUSTED} if the transaction was ousted and
	 *             {@code restartIfOusted} is false. The handle is then reset but not freed: call {@link #renew()}
	 *             or {@link #abort()}.
	 */
	public boolean unpark(boolean restartIfOusted) {
		int rc = mdbx_txn_unpark(pointer(), restartIfOusted ? 1 : 0);
		checkErrorCode(env, this, rc);
		return rc == MDBX_RESULT_TRUE;
	}

	/** {@return true if the transaction is currently parked} */
	public boolean isParked() {
		return (getFlags() & MDBX_TXN_PARKED) != 0;
	}

	/** {@return true if the transaction is parked and will unpark itself on the next data access} */
	public boolean isAutoUnpark() {
		return (getFlags() & MDBX_TXN_AUTOUNPARK) != 0;
	}

	/** {@return true if the transaction was parked and then ousted by a writer} */
	public boolean isOusted() {
		return (getFlags() & MDBX_TXN_OUSTED) != 0;
	}

	/**
	 * <p>
	 * Move this read-only transaction to the most recent snapshot.
	 * </p>
	 * Cheaper than a {@link #reset()} / {@link #renew()} pair, and releases the old snapshot so a long-lived
	 * reader stops holding back page reuse.
	 *
	 * @return true if the transaction moved to a newer snapshot, false if it was already reading the latest one
	 */
	public boolean refresh() {
		int rc = mdbx_txn_refresh(pointer());
		checkErrorCode(env, this, rc);
		return rc == MDBX_SUCCESS;
	}

	/**
	 * Releases all cursors of this transaction.
	 *
	 * @return the result of libmdbx, unchecked
	 */
	public int releaseCursors() {
		return mdbx_txn_release_all_cursors(pointer(), 0);
	}

	/**
	 * <p>
	 * Commit all the operations of a transaction into the database.
	 * </p>
	 *
	 * The transaction handle is freed. It and its cursors must not be used again after this call, except with
	 * #mdb_cursor_renew()
	 *
	 * <b>Note</b> Earlier documentation incorrectly said all cursors would be freed. Only write-transactions
	 * free cursors.
	 *
	 */
	public void commit() {
		if (self != 0) {
			try {
				checkErrorCode(env, this, mdbx_txn_commit(self));
			}
			finally {
				if (env.usePooledCursors()) {
					try {
						env.getCursorPool().closeTransaction(this);
					}
					catch (Exception e) {
						log.error("Exception occurred", e); //$NON-NLS-1$
					}
				}
				self = 0;
			}
		}
	}

	/**
	 * Commits this transaction, as {@link #commit()} does, and reports how long each stage took.
	 *
	 * @return the latency of each stage, or null if the transaction had already ended
	 */
	public CommitLatency commitWithLatency() {
		if (self != 0) {
			try {
				MDBX_commit_latency rc = new MDBX_commit_latency();
				checkErrorCode(env, this, mdbx_txn_commit_ex(self, rc));
				return new CommitLatency(rc);
			}
			finally {
				if (env.usePooledCursors()) {
					try {
						env.getCursorPool().closeTransaction(this);
					}
					catch (Exception e) {
						log.error("Exception occurred", e); //$NON-NLS-1$
					}
				}
				self = 0;
			}
		}
		return null;
	}

	/**
	 * <p>
	 * Reset a read-only transaction.
	 * </p>
	 *
	 * Abort the transaction like #mdb_txn_abort(), but keep the transaction handle. #mdb_txn_renew() may reuse
	 * the handle. This saves allocation overhead if the process will start a new read-only transaction soon,
	 * and also locking overhead if {@link EnvFlags#NOSTICKYTHREADS} is in use. The reader table lock is
	 * released, but the table slot stays tied to its thread or #MDB_txn. Use mdb_txn_abort() to discard a reset
	 * handle, and to free its lock table slot if {@link EnvFlags#NOSTICKYTHREADS} is in use. Cursors opened
	 * within the transaction must not be used again after this call, except with #mdb_cursor_renew(). Reader
	 * locks generally don't interfere with writers, but they keep old versions of database pages allocated.
	 * Thus they prevent the old pages from being reused when writers commit new data, and so under heavy load
	 * the database size may grow much more rapidly than otherwise.
	 */
	public void reset() {
		checkAllocated();
		mdbx_txn_reset(pointer());
	}

	/**
	 * <p>
	 * Abandon all the operations of the transaction instead of saving them.
	 * </p>
	 *
	 * The transaction handle is freed. It and its cursors must not be used again after this call, except with
	 * #mdb_cursor_renew().
	 *
	 * <b>Note</b> Earlier documentation incorrectly said all cursors would be freed. Only write-transactions
	 * free cursors.
	 */
	public void abort() {
		if (self != 0) {
			mdbx_txn_abort(self);
			self = 0;
		}
	}

	/**
	 * Copies the snapshot this read transaction sees to a file, for example as a backup. Unlike
	 * {@link Env#copy(String, int)}, the copy is exactly this snapshot.
	 * <p>
	 * With {@link JNI#MDBX_CP_DISPOSE_TXN} the transaction ends after the copy, whether it succeeded or not.
	 * With {@link JNI#MDBX_CP_THROTTLE_MVCC} the transaction is parked while copying, so writers may oust it
	 * instead of making the file grow; the copy then fails with {@link MDBXException.Status#OUSTED}.
	 *
	 * @param path the destination file, or an existing directory to hold {@code mdbx.dat}
	 * @param flags {@code MDBX_CP_*} options, combined with OR
	 */
	public void copy(String path, int flags) {
		checkArgNotNull(path, "path"); //$NON-NLS-1$
		File dest = new File(path);
		if (dest.isDirectory()) {
			dest = new File(dest, "mdbx.dat"); //$NON-NLS-1$
		}
		int rc = mdbx_txn_copy2pathname(pointer(), dest.getPath(), flags);
		disposedBy(flags);
		checkErrorCode(env, rc);
	}

	/**
	 * Copies the snapshot this read transaction sees to a stream. It works like {@link Env#copy(OutputStream, int)},
	 * and must be called on the thread that started this transaction.
	 * <p>
	 * With {@link JNI#MDBX_CP_DISPOSE_TXN} the transaction ends after the copy, whether it succeeded or not.
	 *
	 * @param out the destination, written from another thread; flushed but not closed
	 * @param flags {@code MDBX_CP_*} options, combined with OR
	 * @throws IOException if writing to {@code out} failed
	 * @throws UnsupportedOperationException for {@link JNI#MDBX_CP_COMPACT} with a library that gets it wrong
	 */
	public void copy(OutputStream out, int flags) throws IOException {
		checkArgNotNull(out, "out"); //$NON-NLS-1$
		PipeCopy.checkFlags(flags);
		long txn = pointer();
		int rc;
		try {
			rc = PipeCopy.copy(out, fd -> mdbx_txn_copy2fd(txn, fd, flags));
		}
		finally {
			disposedBy(flags);
		}
		checkErrorCode(env, rc);
	}

	private void disposedBy(int flags) {
		if ((flags & MDBX_CP_DISPOSE_TXN) != 0) {
			self = 0; // libmdbx has freed it
		}
	}

	/** Marks this transaction as broken. It keeps its handle and locks, but can then only be aborted. */
	public void broken() {
		checkErrorCode(env, this, mdbx_txn_break(pointer()));
	}

	/**
	 * Returns information about this transaction.
	 *
	 * @param scanRlt true to also scan the reader table, which some of the reader and space figures need
	 * @return the information
	 */
	public TxnInfo info(boolean scanRlt) {
		MDBX_txn_info rc = new MDBX_txn_info();
		checkErrorCode(env, this, mdbx_txn_info(pointer(), rc, scanRlt ? 1 : 0));
		return new TxnInfo(rc);
	}

	/** {@return the {@code MDBX_TXN_*} flags of this transaction} */
	public int getFlags() {
		return mdbx_txn_flags(pointer());
	}

	/**
	 * {@return pointer to user context}
	 */
	public long getUserContext() {
		return mdbx_txn_get_userctx(pointer());
	}

	/**
	 * Sets the user context of this transaction.
	 *
	 * @param ctx the context; ignored if null
	 */
	public void setUserContext(NativeObject ctx) {
		if (ctx != null) {
			mdbx_txn_set_userctx(pointer(), ctx.pointer());
		}
	}

	/** {@return the object set with {@link #setLogData(Object)}, or null} */
	public Object getLogData() {
		return logData;
	}

	/**
	 * Attaches an object to this transaction for the application's own logging.
	 *
	 * @param logData the object, or null
	 */
	public void setLogData(Object logData) {
		this.logData = logData;
	}

	@Override
	public void close() {
		abort();
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		if (!isAllocated()) {
			return "Transaction [Id=Freed]";
		}

		try {
			return "Transaction [ThreadId=" + getThreadId() + ", Id=" + getId() + "]";
		}
		catch (MDBXException e) {
			return "Transaction [Id=Freed]";
		}
	}
}