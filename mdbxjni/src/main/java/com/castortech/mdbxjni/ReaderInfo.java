package com.castortech.mdbxjni;

/**
 * One entry of the reader lock table, as returned by {@link Env#readerList()}.
 *
 * @param num
 *            sequence number of the entry in this listing, from 1
 * @param slot
 *            index of the slot in the reader table
 * @param pid
 *            process id of the reader
 * @param thread
 *            thread id of the reader (a {@code DWORD} on Windows, a {@code pthread_t} elsewhere)
 * @param txnId
 *            the MVCC snapshot (transaction number) being read
 * @param lag
 *            how many write transactions were committed since this reader started
 * @param bytesUsed
 *            bytes used by the snapshot; the database cannot shrink below this
 * @param bytesRetained
 *            bytes that become reusable once this reader releases its snapshot
 * @see JNI#mdbx_reader_list(long, long, long)
 */
public record ReaderInfo(int num, int slot, long pid, long thread, long txnId, long lag, long bytesUsed,
		long bytesRetained) {
}
