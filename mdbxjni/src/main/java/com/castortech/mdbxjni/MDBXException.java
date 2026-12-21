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

/**
 * General exception thrown when error codes are reported by MDBX.
 *
 * @author <a href="http://hiramchirino.com">Hiram Chirino</a>
 */
public class MDBXException extends RuntimeException {
	private static final long serialVersionUID = 1L;

	/** Status codes of libmdbx. */
	@SuppressWarnings("nls")
	public enum Status {
		/** OK. */
		OK(0, "OK"),
		/** Handle EOF. */
		ENODATA(JNI.MDBX_ENODATA, "Handle EOF"),
		/** Invalid Parameter. */
		EINVAL(JNI.MDBX_EINVAL, "Invalid Parameter"),
		/** Access Denied. */
		EACCES(JNI.MDBX_EACCESS, "Access Denied"),
		/** Out of Memory. */
		ENOMEM(JNI.MDBX_ENOMEM, "Out of Memory"),
		/** File Read Only. */
		EROFS(JNI.MDBX_EROFS, "File Read Only"),
		/** Not Supported. */
		ENOSYS(JNI.MDBX_ENOSYS, "Not Supported"),
		/** Write Fault. */
		EIO(JNI.MDBX_EIO, "Write Fault"),
		/** Invalid Function. */
		EPERM(JNI.MDBX_EPERM, "Invalid Function"),
		/** Cancelled. */
		EINTR(JNI.MDBX_EINTR, "Cancelled"),
		/** File not found. */
		ENOFILE(JNI.MDBX_ENOFILE, "File not found"),
		/** Remote storage media error. */
		EREMOTE(JNI.MDBX_EREMOTE, "Remote storage media error"),
		/** Possible Deadlock. */
		EDEADLK(JNI.MDBX_EDEADLK, "Possible Deadlock"),
		/** Alias for Successful result. */
		RESULT_FALSE(JNI.MDBX_RESULT_FALSE, "Alias for Successful result"),
		/** Successful result with special meaning or a flag. */
		RESULT_TRUE(JNI.MDBX_RESULT_TRUE, "Successful result with special meaning or a flag"),
		/** Key/data pair already exists. */
		KEYEXIST(JNI.MDBX_KEYEXIST, "key/data pair already exists"),
		/** The first LMDB-compatible defined error code. */
		FIRST_LMDB_ERRCODE(JNI.MDBX_FIRST_LMDB_ERRCODE, "The first LMDB-compatible defined error code"),
		/** Key/data pair not found (EOF). */
		NOTFOUND(JNI.MDBX_NOTFOUND, "key/data pair not found (EOF)"),
		/** Requested page not found - this usually indicates corruption. */
		PAGE_NOTFOUND(JNI.MDBX_PAGE_NOTFOUND, "Requested page not found - this usually indicates corruption"),
		/** Located page was wrong type. */
		CORRUPTED(JNI.MDBX_CORRUPTED, "Located page was wrong type"),
		/** Update of meta page failed or environment had fatal error. */
		PANIC(JNI.MDBX_PANIC, "Update of meta page failed or environment had fatal error"),
		/** DB file version mismatch with libmdbx. */
		VERSION_MISMATCH(JNI.MDBX_VERSION_MISMATCH, "DB file version mismatch with libmdbx"),
		/** File is not a valid MDBX file. */
		INVALID(JNI.MDBX_INVALID, "File is not a valid MDBX file"),
		/** Environment mapsize reached. */
		MAP_FULL(JNI.MDBX_MAP_FULL, "Environment mapsize reached"),
		/** Environment maxdbs reached. */
		DBS_FULL(JNI.MDBX_DBS_FULL, "Environment maxdbs reached"),
		/** Environment maxreaders reached. */
		READERS_FULL(JNI.MDBX_READERS_FULL, "Environment maxreaders reached"),
		/** Transaction has too many dirty pages. */
		TXN_FULL(JNI.MDBX_TXN_FULL, "Transaction has too many dirty pages"),
		/** Cursor stack too deep - internal error. */
		CURSOR_FULL(JNI.MDBX_CURSOR_FULL, "Cursor stack too deep - internal error"),
		/** Page has not enough space - internal error. */
		PAGE_FULL(JNI.MDBX_PAGE_FULL, "Page has not enough space - internal error"),
		/** Database engine was unable to extend mapping. */
		UNABLE_EXTEND_MAPSIZE(JNI.MDBX_UNABLE_EXTEND_MAPSIZE, "Database engine was unable to extend mapping, e.g. since address space is unavailable or busy"),
		/** Operation and DB incompatible, or DB type changed. */
		INCOMPATIBLE(JNI.MDBX_INCOMPATIBLE, "Operation and DB incompatible, or DB type changed."),
		/** Invalid reuse of reader locktable slot. */
		BAD_RSLOT(JNI.MDBX_BAD_RSLOT, "Invalid reuse of reader locktable slot"),
		/** Transaction must abort, has a child, or is invalid. */
		BAD_TXN(JNI.MDBX_BAD_TXN, "Transaction must abort, has a child, or is invalid"),
		/** Unsupported size of key/DB name/data, or wrong DUPFIXED size. */
		BAD_VALSIZE(JNI.MDBX_BAD_VALSIZE, "Unsupported size of key/DB name/data, or wrong DUPFIXED size"),
		/** The specified DBI was changed unexpectedly. */
		BAD_DBI(JNI.MDBX_BAD_DBI, "The specified DBI was changed unexpectedly"),
		/** Unexpected problem - Transaction should abort. */
		PROBLEM(JNI.MDBX_PROBLEM, "Unexpected problem - Transaction should abort"),
		/** The last LMDB-compatible defined error code. */
		LAST_LMDB_ERRCODE(JNI.MDBX_LAST_LMDB_ERRCODE, "The last LMDB-compatible defined error code"),
		/** Another write transaction is running. */
		BUSY(JNI.MDBX_BUSY, "Another write transaction is running"),
		/** The first of MDBX-added error codes. */
		FIRST_ADDED_ERRCODE(JNI.MDBX_FIRST_ADDED_ERRCODE, "The first of MDBX-added error codes"),
		/** The mdbx_put() or mdbx_replace() was called for a key that has more than one associated value. */
		EMULTIVAL(JNI.MDBX_EMULTIVAL, "The mdbx_put() or mdbx_replace() was called for a key that has more than one associated value."),
		/** Bad signature of a runtime object(s). */
		BAD_SIGNATGURE(JNI.MDBX_EBADSIGN, "Bad signature of a runtime object(s), this can mean: - memory corruption or double-free; - ABI version mismatch (rare case)"),
		/** Database should be recovered, but this could NOT be done automatically right now. */
		WANNA_RECOVERY(JNI.MDBX_WANNA_RECOVERY, "Database should be recovered, but this could NOT be done automatically right now (e.g. in readonly mode and so forth)."),
		/** The given key value is mismatched to the current cursor position, when mdbx_cursor_put() called with MDBX_CURRENT option. */
		KEY_MISMATCH(JNI.MDBX_EKEYMISMATCH, "The given key value is mismatched to the current cursor position, when mdbx_cursor_put() called with MDBX_CURRENT option."),
		/** Database is too large for current system. */
		TOO_LARGE(JNI.MDBX_TOO_LARGE, "Database is too large for current system, e.g. could NOT be mapped into RAM."),
		/** A thread has attempted to use a not owned object. */
		THREAD_MISMATCH(JNI.MDBX_THREAD_MISMATCH, "A thread has attempted to use a not owned object, e.g. a transaction that started by another thread."),
		/** Overlapping read and write transactions for the current thread. */
		TXN_OVERLAPPING(JNI.MDBX_TXN_OVERLAPPING, "Overlapping read and write transactions for the current thread"),
		/** Internal error returned if there is not enough free pages available when updating GC. Used as a debugging aid. */
		BACKLOG_DEPLETED(JNI.MDBX_BACKLOG_DEPLETED, "Internal error returned if there is not enough free pages available when updating GC. Used as a debugging aid. From the user's point of view, semantically is equivalent to MDBX_PROBLEM."),
		/** Alternative/Duplicate LCK-file is exists and should be removed manually. */
		DUPLICATED_CLK(JNI.MDBX_DUPLICATED_CLK, "Alternative/Duplicate LCK-file is exists and should be removed manually"),
		/** Some cursors and/or other resources should be closed before subDb or corresponding DBI-handle could be (re)used. */
		DANGLING_DBI(JNI.MDBX_DANGLING_DBI, "Some cursors and/or other resources should be closed before subDb or corresponding DBI-handle could be (re)used"),
		/** The parked read transaction was outed for the sake of recycling old MVCC snapshots. */
		OUSTED(JNI.MDBX_OUSTED, "The parked read transaction was outed for the sake of recycling old MVCC snapshots"),
		/** MVCC snapshot used by read transaction is outdated and could not be copied since corresponding meta-pages was overwritten. */
		MVCC_RETARDED(JNI.MDBX_MVCC_RETARDED, "MVCC snapshot used by read transaction is outdated and could not be copied since corresponding meta-pages was overwritten"),
		/** A lagging reader blocks GC reclaiming and the recycling of old MVCC snapshots. */
		LAGGARD_READER(JNI.MDBX_LAGGARD_READER, "A lagging reader blocks GC reclaiming and the recycling of old MVCC snapshots"),
		/** The last added error code. */
		LAST_ADDED_ERRCODE(JNI.MDBX_LAST_ADDED_ERRCODE, "The last added error code"),
		;

		private final int code;
		private final String reason;

		Status(final int statusCode, final String reasonPhrase) {
			code = statusCode;
			reason = reasonPhrase;
		}

		/**
		 * Get the associated status code
		 *
		 * @return the status code
		 */
		public int getStatusCode() {
			return code;
		}

		/**
		 * Get the reason phrase
		 *
		 * @return the reason phrase
		 */
		public String getReasonPhrase() {
			return toString();
		}

		/**
		 * Get the reason phrase
		 *
		 * @return the reason phrase
		 */
		@Override
		public String toString() {
			return reason;
		}

		/**
		 * Convert a numerical status code into the corresponding Status
		 *
		 * @param statusCode
		 *          the numerical status code
		 * @return the matching Status or null is no matching Status is defined
		 */
		public static Status fromStatusCode(final int statusCode) {
			for (Status s : Status.values()) {
				if (s.code == statusCode) {
					return s;
				}
			}
			return null;
		}
	}

	/** Status code of the failure, or 0. */
	int errorCode;

	/** Creates an exception without details. */
	public MDBXException() {
	}

	/**
	 * Creates an exception with a message.
	 *
	 * @param message the message
	 */
	public MDBXException(String message) {
		super(message);
	}

	/**
	 * Creates an exception for a libmdbx status code.
	 *
	 * @param message the message, to which the name of the code is added
	 * @param errorCode the status code
	 */
	public MDBXException(String message, int errorCode) {
		super(message + ",rc:" + (Status.fromStatusCode(errorCode) != null ?
				Status.fromStatusCode(errorCode).name() : errorCode));
		this.errorCode = errorCode;
	}

	/**
	 * Creates an exception with a cause.
	 *
	 * @param message the message
	 * @param cause the cause
	 */
	public MDBXException(String message, Throwable cause) {
		super(message, cause);
	}

	/** {@return the libmdbx status code, or 0 if none was given} */
	public int getErrorCode() {
		return errorCode;
	}

	/**
	 * Sets the status code.
	 *
	 * @param errorCode the libmdbx status code
	 */
	public void setErrorCode(int errorCode) {
		this.errorCode = errorCode;
	}

	/** {@return the message followed by the name of the status code} */
	public String getErrorMessage() {
		Status status = Status.fromStatusCode(getErrorCode());
		return getMessage() + ",rc:" + (status != null ? status.name() : getErrorCode());
	}
}