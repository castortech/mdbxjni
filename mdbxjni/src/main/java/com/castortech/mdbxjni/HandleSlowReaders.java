package com.castortech.mdbxjni;

/**
 * Handle-Slow-Readers (HSR) callback, installed with {@link Env#setHandleSlowReaders(HandleSlowReaders)}.
 * <p>
 * libmdbx calls it from a write transaction when the database is full because a long-lived reader holds an old
 * MVCC snapshot, which blocks the reuse of pages that newer writers have freed. The handler decides what to do
 * about that reader: wait for it, give up, or report that it has been stopped.
 * <p>
 * <b>Constraints</b>, inherited from libmdbx:
 * <ul>
 * <li>The handler runs on the writing thread while that thread holds the write lock. It must not call any
 * method of the same {@link Env}, nor of its transactions, cursors or databases. Doing so deadlocks or
 * fails with {@code MDBX_EDEADLK}.</li>
 * <li>The returned {@link Action} must match what was really done. For example, return
 * {@link Action#READER_ABORTED} only if that reader will never touch its transaction again.</li>
 * <li>An exception thrown by the handler is logged and treated as {@link Action#GIVE_UP}.</li>
 * </ul>
 *
 * @see <a href="https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers">MVCC
 *      and long-lived readers</a>
 * @see JNI#mdbx_env_set_hsr(long, long)
 */
@FunctionalInterface
public interface HandleSlowReaders {

	/**
	 * Decide what to do about a lagging reader.
	 *
	 * @param reader
	 *            the reader that holds back page reuse
	 * @return the action taken, never {@code null}
	 */
	Action onSlowReader(SlowReader reader);

	/**
	 * A lagging reader, as libmdbx reports it to the HSR callback.
	 *
	 * @param pid
	 *            process id of the reader
	 * @param tid
	 *            thread id of the reader (a {@code DWORD} on Windows, a {@code pthread_t} elsewhere)
	 * @param laggardTxnId
	 *            the MVCC snapshot (transaction number) the reader still holds
	 * @param gap
	 *            how many transactions the reader lags behind the last committed one
	 * @param retainedBytes
	 *            space that becomes reusable once this reader ends, in bytes
	 * @param retry
	 *            the attempt number, from 0. After the handler has returned {@link Action#RETRY} at least once,
	 *            libmdbx calls it one more time with a negative value to mark the end of the loop, so a handler
	 *            can reset a timeout.
	 */
	record SlowReader(long pid, long tid, long laggardTxnId, long gap, long retainedBytes, int retry) {

		/** {@return true on the closing call that follows a sequence of {@link Action#RETRY} answers} */
		public boolean isFinalNotification() {
			return retry < 0;
		}
	}

	/** What the handler did about the reader, mapped to the libmdbx return codes. */
	enum Action {
		/** (-2) The handler failed; the reader was not stopped. */
		FAILED(-2),
		/**
		 * (-1) Nothing could be done. libmdbx then grows the database or the write fails with
		 * {@link MDBXException.Status#MAP_FULL}.
		 */
		GIVE_UP(-1),
		/**
		 * (0) The handler waited, or the reader finished normally. libmdbx scans the reader table again and
		 * retries.
		 */
		RETRY(0),
		/**
		 * (1) The reader's transaction was aborted asynchronously: libmdbx releases its snapshot right away (the
		 * slot stays registered to the reader's process, with no snapshot). The reader must not use, reset or
		 * abort that transaction afterwards.
		 * <p>
		 * So only give this answer for a reader whose owner will never touch its transaction again, typically a
		 * reader in another process that is being stopped. Do not give it for a reader in this process: its
		 * handle could then never be freed, and aborting it anyway trips a libmdbx assertion
		 * ({@code ro_slot_clean}) in debug builds.
		 */
		READER_ABORTED(1),
		/** (2) The reader's process was terminated: libmdbx fully releases its registration. */
		READER_KILLED(2);

		private final int code;

		Action(int code) {
			this.code = code;
		}

		/** {@return the value returned to libmdbx} */
		public int getCode() {
			return code;
		}
	}
}
