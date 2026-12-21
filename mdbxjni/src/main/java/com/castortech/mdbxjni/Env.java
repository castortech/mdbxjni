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

import static com.castortech.mdbxjni.Constants.NEXT_NODUP;
import static com.castortech.mdbxjni.Constants.string;
import static com.castortech.mdbxjni.JNI.MDBX_RDONLY;
import static com.castortech.mdbxjni.JNI.map_printf;
import static com.castortech.mdbxjni.JNI.map_val;
import static com.castortech.mdbxjni.JNI.mdbx_cursor_create;
import static com.castortech.mdbxjni.JNI.mdbx_dbi_open;
import static com.castortech.mdbxjni.JNI.mdbx_dbi_open_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_close;
import static com.castortech.mdbxjni.JNI.mdbx_env_copy;
import static com.castortech.mdbxjni.JNI.mdbx_env_copy2fd;
import static com.castortech.mdbxjni.JNI.mdbx_env_create;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_flags;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_maxdbs;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_maxkeysize;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_maxkeysize_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_maxreaders;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_maxvalsize_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_get_userctx;
import static com.castortech.mdbxjni.JNI.mdbx_env_info;
import static com.castortech.mdbxjni.JNI.mdbx_env_info_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_open;
import static com.castortech.mdbxjni.JNI.mdbx_env_openW;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_flags;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_geometry;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_hsr;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_mapsize;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_maxdbs;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_maxreaders;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_option;
import static com.castortech.mdbxjni.JNI.mdbx_env_set_userctx;
import static com.castortech.mdbxjni.JNI.mdbx_env_stat;
import static com.castortech.mdbxjni.JNI.mdbx_env_stat_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_sync;
import static com.castortech.mdbxjni.JNI.mdbx_env_sync_ex;
import static com.castortech.mdbxjni.JNI.mdbx_env_sync_poll;
import static com.castortech.mdbxjni.JNI.mdbx_gc_info;
import static com.castortech.mdbxjni.JNI.mdbx_reader_check;
import static com.castortech.mdbxjni.JNI.mdbx_reader_list;
import static com.castortech.mdbxjni.JNI.mdbx_thread_register;
import static com.castortech.mdbxjni.JNI.mdbx_thread_unregister;
import static com.castortech.mdbxjni.JNI.mdbx_txn_begin;
import static com.castortech.mdbxjni.JNI.mdbx_txn_begin_ex;
import static com.castortech.mdbxjni.Util.checkArgNotNull;
import static com.castortech.mdbxjni.Util.checkErrorCode;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.castortech.mdbxjni.JNI.MDBX_build_info;
import com.castortech.mdbxjni.JNI.MDBX_envinfo;
import com.castortech.mdbxjni.JNI.MDBX_gc_info;
import com.castortech.mdbxjni.JNI.MDBX_stat;
import com.castortech.mdbxjni.JNI.MDBX_version_info;
import com.castortech.mdbxjni.ffm.gen.mdbx_h;
import com.castortech.mdbxjni.pool.CursorPool;
import com.castortech.mdbxjni.pool.CursorPoolConfig;
import com.castortech.mdbxjni.pool.CursorPoolImpl;

/**
 * An environment handle.
 *
 * @author <a href="http://hiramchirino.com">Hiram Chirino</a>
 * @author <a href="http://castortech.com">Alain Picard</a>
 */
public class Env extends NativeObject implements Closeable {
	private static final Logger log = LoggerFactory.getLogger(Env.class);

	/** True when running on Windows. */
	public static final boolean IS_WINDOWS = isWindows();

	@SuppressWarnings("nls")
	static private boolean isWindows() {
		String name = System.getProperty("os.name").toLowerCase().trim();
		return name.startsWith("win");
	}

	private static final String MAIN_DB = "MAIN_DB"; //$NON-NLS-1$

	private Arena comparatorArena;
	private MemorySegment keyCmpStub;
	private MemorySegment dataCmpStub;
	private static MemorySegment loggerStub;
	private static MemorySegment loggerBuffer;
	/** Holds the HSR upcall stub; it must outlive the native environment. */
	private Arena hsrArena;
	private MemorySegment hsrStub;
	private volatile HandleSlowReaders hsrHandler;

	/** {@code mdbx_tid_t} is a 32-bit {@code DWORD} on Windows and a pointer-sized {@code pthread_t} elsewhere. */
	private static final ValueLayout TID_LAYOUT = isWindows() ? ValueLayout.JAVA_INT : ValueLayout.JAVA_LONG;
	private Comparator<byte[]> keyComparator;
	private Comparator<byte[]> dataComparator;
	private Database mainDb;  //represents the main DB used by MDBX to maintain the list of databases
	private CursorPool cursorPool;

	/**
	 * Create an environment handle and open it at the same time with default
	 * values.
	 *
	 * @param path
	 *            directory in which the database files reside. This directory must
	 *            already exist and be writable.
	 * @see com.castortech.mdbxjni.Env#open(String, int, int)
	 */
	public Env(String path) {
		super(create());
		setMaxDbs(1);
		open(path);
	}

	/** Creates an environment without opening it. Call one of the {@code open} methods next. */
	public Env() {
		super(create());
		setMaxDbs(1);
	}

	/** {@return the version of libmdbx as {@code major.minor.patch}} */
	public static String version() {
		VersionInfo vi = versionInfo();
		return "" + vi.getMajor() + '.' + vi.getMinor() + '.' + vi.getPatch(); //$NON-NLS-1$
	}

	/** {@return the version of libmdbx with details about its sources} */
	public static VersionInfo versionInfo() {
		MDBX_version_info rc = new MDBX_version_info();
		JNI.readVersion(rc);
		return new VersionInfo(rc);
	}

	/** {@return how the libmdbx library in use was built} */
	public static BuildInfo buildInfo() {
		MDBX_build_info rc = new MDBX_build_info();
		JNI.readBuild(rc);
		return new BuildInfo(rc);
	}

//	printf("mdbx_copy version %d.%d.%d.%d\n"
//      " - source: %s %s, commit %s, tree %s\n"
//      " - anchor: %s\n"
//      " - build: %s for %s by %s\n"
//      " - flags: %s\n"
//      " - options: %s\n",
//      mdbx_version.major, mdbx_version.minor, mdbx_version.release,
//      mdbx_version.revision, mdbx_version.git.describe,
//      mdbx_version.git.datetime, mdbx_version.git.commit,
//      mdbx_version.git.tree, mdbx_sourcery_anchor, mdbx_build.datetime,
//      mdbx_build.target, mdbx_build.compiler, mdbx_build.flags,
//      mdbx_build.options);

	private static long create() {
		long[] envPtr = new long[1];
		checkErrorCode(null, mdbx_env_create(envPtr));
		return envPtr[0];
	}

	/**
	 * Opens the environment with default flags.
	 *
	 * @param path the directory that holds the database files
	 * @see com.castortech.mdbxjni.Env#open(String, int, int)
	 */
	public void open(String path) {
		open(path, 0);
	}

	/**
	 * Opens the environment with file mode 0644.
	 *
	 * @param path the directory that holds the database files
	 * @param flags options from {@link EnvFlags}, combined with OR
	 * @see com.castortech.mdbxjni.Env#open(String, int, int)
	 */
	public void open(String path, int flags) {
		open(path, flags, 0644);
	}

	/**
	 * Opens the environment.
	 *
	 * @param path the directory that holds the database files
	 * @param flags options from {@link EnvFlags}, combined with OR
	 * @param mode UNIX permissions for files that are created
	 * @see JNI#mdbx_env_open(long, String, int, int)
	 */
	public void open(String path, int flags, int mode) {
		int rc;
		if (IS_WINDOWS) {
			rc = mdbx_env_openW(pointer(), path, flags, mode);
		}
		else {
			rc = mdbx_env_open(pointer(), path, flags, mode);
		}

		if (rc != 0) {
			close();
		}
		else {
			mainDb = new Database(this, 1L, MAIN_DB);
		}
		checkErrorCode(this, rc);
	}

	/**
	 * Opens the environment with the given configuration.
	 *
	 * @param path the directory that holds the database files
	 * @param config the configuration
	 */
	public void open(String path, EnvConfig config) {
		checkArgNotNull(config, "config"); //$NON-NLS-1$
		int flags = 0;

		if (config.isValidation()) {
			flags |= EnvFlags.VALIDATION;
		}

		if (config.isNoSubDir()) {
			flags |= EnvFlags.NOSUBDIR;
		}

		if (config.isReadOnly()) {
			flags |= EnvFlags.RDONLY;
		}

		if (config.isExclusive()) {
			flags |= EnvFlags.EXCLUSIVE;
		}

		if (config.isAccede()) {
			flags |= EnvFlags.ACCEDE;
		}

		if (config.isWriteMap()) {
			flags |= EnvFlags.WRITEMAP;
		}

		if (config.isNoStickyThreads()) {
			flags |= EnvFlags.NOSTICKYTHREADS;
		}

		if (config.isNoReadAhead()) {
			flags |= EnvFlags.NORDAHEAD;
		}

		if (config.isNoMemInit()) {
			flags |= EnvFlags.NOMEMINIT;
		}

		if (config.isCoalesce()) {
			flags |= EnvFlags.COALESCE;
		}

		if (config.isLifoReclaim()) {
			flags |= EnvFlags.LIFORECLAIM;
		}

		if (config.isPagePerturb()) {
			flags |= EnvFlags.PAGEPERTURB;
		}

		if (config.isSyncDurable()) {
			flags |= EnvFlags.SYNCDURABLE;
		}

		if (config.isNoMetaSync()) {
			flags |= EnvFlags.NOMETASYNC;
		}

		if (config.isSafeNoSync()) {
			flags |= EnvFlags.SAFENOSYNC;
		}

		if (config.isMapAsync()) {
			flags |= EnvFlags.MAPASYNC;
		}

		if (config.isUtterlyNoSync()) {
			flags |= EnvFlags.UTTERLY_NOSYNC;
		}

		if (config.getMaxDbs() != -1) {
			setMaxDbs(config.getMaxDbs());
		}

		if (config.getMaxReaders() != -1) {
			setMaxReaders(config.getMaxReaders());
		}

		if (config.getHandleSlowReaders() != null) {
			setHandleSlowReaders(config.getHandleSlowReaders());
		}

		if (!config.getOptions().isEmpty()) {
			setOptions(config.getOptions());
		}

		setGeometry(config.getMapLower(), config.getMapSize(), config.getMapUpper(), config.getMapGrowth(),
				config.getMapShrink(), config.getPageSize());

		int rc;
		if (IS_WINDOWS) {
			rc = mdbx_env_openW(pointer(), path, flags, config.getMode());
		}
		else {
			rc = mdbx_env_open(pointer(), path, flags, config.getMode());
		}

		if (rc != 0) {
			close();
		}
		else {
			mainDb = new Database(this, 1L, MAIN_DB);
		}

		CursorPoolConfig poolConfig = new CursorPoolConfig();
		if (config.isUsePooledCursors()) {
			poolConfig.setTimeBetweenEvictionRuns(config.getPooledCursorTimeBetweenEvictionRuns());
			poolConfig.setMaxIdlePerKey(config.getPooledCursorMaxIdle());
			poolConfig.setSoftMinEvictableIdleTime(config.getPooledCursorMinEvictableIdleTime());
			poolConfig.setCloseMaxWaitSeconds(config.getPooledCloseMaxWaitSeconds());
			cursorPool = new CursorPoolImpl(poolConfig, this);
		}
		checkErrorCode(this, rc);
	}

	@Override
	public void close() {
		if (self != 0) {
			if (getCursorPool() != null) {
				getCursorPool().close();
				cursorPool = null;
			}

			mdbx_env_close(self);
			self = 0;
		}

		if (hsrArena != null) {
			hsrArena.close();
			hsrArena = null;
			hsrStub = null;
			hsrHandler = null;
		}

		if (comparatorArena != null) {
			comparatorArena.close();
			comparatorArena = null;
			keyCmpStub = null;
			dataCmpStub = null;
		}
	}

	/**
	 * <p>
	 * Copy an MDBX environment to the specified path.
	 * </p>
	 * This function may be used to make a backup of an existing environment. No
	 * lockfile is created, since it gets recreated at need. This call can trigger
	 * significant file size growth if run in parallel with write transactions,
	 * because it employs a read-only transaction.
	 *
	 * @param path
	 *            The directory in which the copy will reside. This directory must
	 *            already exist and be writable but must otherwise be empty.
	 */
	public void copy(String path) {
		copy(path, JNI.MDBX_CP_DEFAULTS);
	}

	/**
	 * Copies the environment to the given path, for example as a backup.
	 *
	 * @param path the destination
	 * @param flags {@code MDBX_CP_*} options, combined with OR
	 */
	public void copy(String path, int flags) {
		checkArgNotNull(path, "path"); //$NON-NLS-1$
		File dest = new File(path);
		if (dest.isDirectory()) {
			dest = new File(dest, "mdbx.dat");
		}
		checkErrorCode(this, mdbx_env_copy(pointer(), dest.getPath(), flags));
	}

	/**
	 * Copies the environment to a stream, for example to compress it or send it elsewhere while the database
	 * stays in use.
	 * <p>
	 * libmdbx writes the copy into an operating-system pipe, and a daemon thread writes what comes out of the pipe
	 * to {@code out}. The stream is flushed but not closed. Like {@link #copy(String, int)}, the copy reads one
	 * snapshot, so it can make the file grow if it runs while writers commit; use
	 * {@link JNI#MDBX_CP_THROTTLE_MVCC} to let writers oust it instead.
	 * <p>
	 * libmdbx refuses to copy to a pipe a database that has leaked pages: the error comes back as an
	 * {@link MDBXException}. Libraries before 0.14.4-253 write a wrong compacting copy to a pipe (libmdbx issue
	 * 309), so {@link JNI#MDBX_CP_COMPACT} is refused with them.
	 *
	 * @param out the destination, written from another thread
	 * @param flags {@code MDBX_CP_*} options, combined with OR ({@link JNI#MDBX_CP_DISPOSE_TXN} is not allowed)
	 * @throws IOException if writing to {@code out} failed
	 * @throws UnsupportedOperationException for {@link JNI#MDBX_CP_COMPACT} with a library that gets it wrong
	 */
	public void copy(OutputStream out, int flags) throws IOException {
		checkArgNotNull(out, "out"); //$NON-NLS-1$
		PipeCopy.checkFlags(flags);
		int rc = PipeCopy.copy(out, fd -> mdbx_env_copy2fd(pointer(), fd, flags));
		checkErrorCode(this, rc);
	}

	/**
	 * Returns the state of the garbage collector and of the page usage, as seen by the given transaction. It
	 * tells why the file grows: see {@link GcInfo}.
	 * <p>
	 * This scans the whole GC, so it can take some time on a large database.
	 *
	 * @param txn a transaction, read-only or not
	 * @return the information; an empty GC gives zero GC pages
	 */
	public GcInfo gcInfo(Transaction txn) {
		checkArgNotNull(txn, "txn"); //$NON-NLS-1$
		MDBX_gc_info rc = new MDBX_gc_info();
		int code = mdbx_gc_info(txn.pointer(), rc, 0, 0, 0);
		if (code != mdbx_h.MDBX_NOTFOUND()) {
			checkErrorCode(this, code);
		}
		return GcInfo.of(rc, info(txn).getDxbPageSize());
	}

	/**
	 * <p>
	 * Flush the data buffers to disk.
	 * </p>
	 * Data is always written to disk when #mdb_txn_commit() is called, but the
	 * operating system may keep it buffered. MDBX always flushes the OS buffers
	 * upon commit as well, unless the environment was opened with
	 * {@link EnvFlags#SAFENOSYNC} or in part {@link EnvFlags#NOMETASYNC}
	 */
	public void sync() {
		checkErrorCode(this, mdbx_env_sync(pointer()));
	}

	/**
	 * Kept for backward compatibility with older versions
	 * @param force
	 *            force a synchronous flush. Otherwise if the environment has the
	 *            {@link EnvFlags#SAFENOSYNC} flag set the flushes will be omitted, and with
	 *            {@link EnvFlags#MAPASYNC} they will be asynchronous.
	 */
	public void sync(boolean force) {
		checkErrorCode(this, mdbx_env_sync_ex(pointer(), force ? 1 : 0, 0));
	}

	/**
	 * Flushes the data buffers to disk.
	 *
	 * @param force true to flush now, false to flush only if a threshold has been reached
	 * @param nonblock true to return without waiting if a write transaction is running
	 */
	public void sync(boolean force, boolean nonblock) {
		checkErrorCode(this, mdbx_env_sync_ex(pointer(), force ? 1 : 0, nonblock ? 1 : 0));
	}

	/**
	 * Flushes the data buffers to disk if a threshold has been reached, without waiting for a running write
	 * transaction.
	 */
	public void syncPoll() {
		checkErrorCode(this, mdbx_env_sync_poll(pointer()));
	}

	/**
	 * Sets the size of the memory map.
	 *
	 * @param size the size in bytes
	 * @deprecated Use {@link #setGeometry(long, long, long, long, long, long)} instead.
	 */
	@Deprecated
	public void setMapSize(long size) {
		checkErrorCode(this, mdbx_env_set_mapsize(pointer(), size));
	}

	/**
	 * \brief Set all size-related parameters of environment, including page size and the min/max size of the
	 * memory map. \ingroup c_settings
	 *
	 * In contrast to LMDB, the MDBX provide automatic size management of an database according the given
	 * parameters, including shrinking and resizing on the fly. From user point of view all of these just
	 * working. Nevertheless, it is reasonable to know some details in order to make optimal decisions when
	 * choosing parameters.
	 *
	 * \see mdbx_env_info_ex()
	 *
	 * Both \ref mdbx_env_set_geometry() and legacy \ref mdbx_env_set_mapsize() are inapplicable to read-only
	 * opened environment.
	 *
	 * Both \ref mdbx_env_set_geometry() and legacy \ref mdbx_env_set_mapsize() could be called either before or
	 * after \ref mdbx_env_open(), either within the write transaction running by current thread or not:
	 *
	 * - In case \ref mdbx_env_set_geometry() or legacy \ref mdbx_env_set_mapsize() was called BEFORE \ref
	 * mdbx_env_open(), i.e. for closed environment, then the specified parameters will be used for new database
	 * creation, or will be applied during opening if database exists and no other process using it.
	 *
	 * If the database is already exist, opened with \ref MDBX_EXCLUSIVE or not used by any other process, and
	 * parameters specified by \ref mdbx_env_set_geometry() are incompatible (i.e. for instance, different page
	 * size) then \ref mdbx_env_open() will return \ref MDBX_INCOMPATIBLE error.
	 *
	 * In another way, if database will opened read-only or will used by other process during calling \ref
	 * mdbx_env_open() that specified parameters will silently discarded (open the database with \ref
	 * MDBX_EXCLUSIVE flag to avoid this).
	 *
	 * - In case \ref mdbx_env_set_geometry() or legacy \ref mdbx_env_set_mapsize() was called after \ref
	 * mdbx_env_open() WITHIN the write transaction running by current thread, then specified parameters will be
	 * applied as a part of write transaction, i.e. will not be completely visible to any others processes until
	 * the current write transaction has been committed by the current process. However, if transaction will be
	 * aborted, then the database file will be reverted to the previous size not immediately, but when a next
	 * transaction will be committed or when the database will be opened next time.
	 *
	 * - In case \ref mdbx_env_set_geometry() or legacy \ref mdbx_env_set_mapsize() was called after \ref
	 * mdbx_env_open() but OUTSIDE a write transaction, then MDBX will execute internal pseudo-transaction to
	 * apply new parameters (but only if anything has been changed), and changes be visible to any others
	 * processes immediately after successful completion of function.
	 *
	 * Essentially a concept of "automatic size management" is simple and useful: - There are the lower and
	 * upper bounds of the database file size; - There is the growth step by which the database file will be
	 * increased, in case of lack of space; - There is the threshold for unused space, beyond which the database
	 * file will be shrunk; - The size of the memory map is also the maximum size of the database; - MDBX will
	 * automatically manage both the size of the database and the size of memory map, according to the given
	 * parameters.
	 *
	 * So, there some considerations about choosing these parameters: - The lower bound allows you to prevent
	 * database shrinking below certain reasonable size to avoid unnecessary resizing costs. - The upper bound
	 * allows you to prevent database growth above certain reasonable size. Besides, the upper bound defines the
	 * linear address space reservation in each process that opens the database. Therefore changing the upper
	 * bound is costly and may be required reopening environment in case of \ref MDBX_UNABLE_EXTEND_MAPSIZE
	 * errors, and so on. Therefore, this value should be chosen reasonable large, to accommodate future growth
	 * of the database. - The growth step must be greater than zero to allow the database to grow, but also
	 * reasonable not too small, since increasing the size by little steps will result a large overhead. - The
	 * shrink threshold must be greater than zero to allow the database to shrink but also reasonable not too
	 * small (to avoid extra overhead) and not less than growth step to avoid up-and-down flouncing. - The
	 * current size (i.e. `size_now` argument) is an auxiliary parameter for simulation legacy \ref
	 * mdbx_env_set_mapsize() and as workaround Windows issues (see below).
	 *
	 * Unfortunately, Windows has is a several issue with resizing of memory-mapped file: - Windows unable
	 * shrinking a memory-mapped file (i.e memory-mapped section) in any way except unmapping file entirely and
	 * then map again. Moreover, it is impossible in any way when a memory-mapped file is used more than one
	 * process. - Windows does not provide the usual API to augment a memory-mapped file (i.e. a memory-mapped
	 * partition), but only by using "Native API" in an undocumented way.
	 *
	 * MDBX bypasses all Windows issues, but at a cost: - Ability to resize database on the fly requires an
	 * additional lock and release `SlimReadWriteLock` during each read-only transaction. - During resize all
	 * in-process threads should be paused and then resumed. - Shrinking of database file is performed only when
	 * it used by single process, i.e. when a database closes by the last process or opened by the first. =
	 * Therefore, the size_now argument may be useful to set database size by the first process which open a
	 * database, and thus avoid expensive remapping further.
	 *
	 * For create a new database with particular parameters, including the page size, \ref
	 * mdbx_env_set_geometry() should be called after \ref mdbx_env_create() and before \ref mdbx_env_open().
	 * Once the database is created, the page size cannot be changed. If you do not specify all or some of the
	 * parameters, the corresponding default values will be used. For instance, the default for database size is
	 * 10485760 bytes.
	 *
	 * If the mapsize is increased by another process, MDBX silently and transparently adopt these changes at
	 * next transaction start. However, \ref mdbx_txn_begin() will return \ref MDBX_UNABLE_EXTEND_MAPSIZE if new
	 * mapping size could not be applied for current process (for instance if address space is busy). Therefore,
	 * in the case of \ref MDBX_UNABLE_EXTEND_MAPSIZE error you need close and reopen the environment to resolve
	 * error.
	 *
	 * \note Actual values may be different than your have specified because of rounding to specified database
	 * page size, the system page size and/or the size of the system virtual memory management unit. You can get
	 * actual values by \ref mdbx_env_info_ex() or see by using the tool `mdbx_chk` with the `-v` option.
	 *
	 * Legacy \ref mdbx_env_set_mapsize() correspond to calling \ref mdbx_env_set_geometry() with the arguments
	 * `size_lower`, `size_now`, `size_upper` equal to the `size` and `-1` (i.e. default) for all other
	 * parameters.
	 *
	 * \param [in] env An environment handle returned by \ref mdbx_env_create()
	 *
	 * \param [in] size_lower The lower bound of database size in bytes. Zero value means "minimal acceptable",
	 * and negative means "keep current or use default".
	 *
	 * \param [in] size_now The size in bytes to setup the database size for now. Zero value means "minimal
	 * acceptable", and negative means "keep current or use default". So, it is recommended always pass -1 in
	 * this argument except some special cases.
	 *
	 * \param [in] size_upper The upper bound of database size in bytes. Zero value means "minimal acceptable",
	 * and negative means "keep current or use default". It is recommended to avoid change upper bound while
	 * database is used by other processes or threaded (i.e. just pass -1 in this argument except absolutely
	 * necessary). Otherwise you must be ready for \ref MDBX_UNABLE_EXTEND_MAPSIZE error(s), unexpected pauses
	 * during remapping and/or system errors like "address busy", and so on. In other words, there is no way to
	 * handle a growth of the upper bound robustly because there may be a lack of appropriate system resources
	 * (which are extremely volatile in a multi-process multi-threaded environment).
	 *
	 * \param [in] growth_step The growth step in bytes, must be greater than zero to allow the database to
	 * grow. Negative value means "keep current or use default".
	 *
	 * \param [in] shrink_threshold The shrink threshold in bytes, must be greater than zero to allow the
	 * database to shrink and greater than growth_step to avoid shrinking right after grow. Negative value means
	 * "keep current or use default". Default is 2*growth_step.
	 *
	 * \param [in] pagesize The database page size for new database creation or -1 otherwise. Once the database
	 * is created, the page size cannot be changed. Must be power of 2 in the range between \ref
	 * MDBX_MIN_PAGESIZE and \ref MDBX_MAX_PAGESIZE. Zero value means "minimal acceptable", and negative means
	 * "keep current or use default".
	 *
	 * \returns A non-zero error value on failure and 0 on success, some possible errors are: \retval
	 * MDBX_EINVAL An invalid parameter was specified, or the environment has an active write transaction.
	 * \retval MDBX_EPERM Two specific cases for Windows: 1) Shrinking was disabled before via geometry settings
	 * and now it enabled, but there are reading threads that don't use the additional `SRWL` (which is required
	 * to avoid Windows issues). 2) Temporary close memory mapped is required to change geometry, but there read
	 * transaction(s) is running and no corresponding thread(s) could be suspended since the \ref
	 * MDBX_NOSTICKYTHREADS mode is used. \retval MDBX_EACCESS The environment opened in read-only. \retval
	 * MDBX_MAP_FULL Specified size smaller than the space already consumed by the environment. \retval
	 * MDBX_TOO_LARGE Specified size is too large, i.e. too many pages for given size, or a 32-bit process
	 * requests too much bytes for the 32-bit address space.
	 *
	 * @param lower the lower bound of the database size in bytes
	 * @param now the current size in bytes
	 * @param upper the upper bound of the database size in bytes
	 * @param growthStep the growth step in bytes
	 * @param shrinkThreshold the shrink threshold in bytes
	 * @param pageSize the page size for a new database in bytes
	 */
	public void setGeometry(long lower, long now, long upper, long growthStep, long shrinkThreshold,
			long pageSize) {
		// A growth step with no ceiling otherwise stops at about twice the current size.
		long ceiling = upper < 0 && growthStep > 0 ? Long.MAX_VALUE : upper;
		checkErrorCode(this, mdbx_env_set_geometry(pointer(), lower, now, ceiling, growthStep, shrinkThreshold,
				pageSize));
	}

	/** {@return the maximum number of named databases} */
	public long getMaxDbs() {
		long[] rc = new long[1];
		checkErrorCode(this, mdbx_env_get_maxdbs(pointer(), rc));
		return rc[0];
	}

	/** {@return the main (unnamed) database, or null if the environment has not been opened} */
	public Database getMainDb() {
		return mainDb;
	}

	/** {@return the cursor pool, or null if cursors are not pooled} */
	public CursorPool getCursorPool() {
		return cursorPool;
	}

	/** {@return true if cursors are pooled} */
	public boolean usePooledCursors() {
		return cursorPool != null;
	}

	/**
	 * <p>
	 * Set the maximum number of named databases for the environment.
	 * </p>
	 *
	 *
	 * This function is only needed if multiple databases will be used in the
	 * environment. Simpler applications that use the environment as a single
	 * unnamed database can ignore this option. This function may only be called
	 * after #mdb_env_create() and before #mdb_env_open().
	 *
	 * @param size
	 *            The maximum number of databases
	 */
	public void setMaxDbs(long size) {
		checkErrorCode(this, mdbx_env_set_maxdbs(pointer(), size));
	}

	/** {@return the maximum number of reader slots} */
	public long getMaxReaders() {
		long[] rc = new long[1];
		checkErrorCode(this, mdbx_env_get_maxreaders(pointer(), rc));
		return rc[0];
	}

	/**
	 * <p>
	 * Set the maximum number of threads/reader slots for the environment.
	 * </p>
	 *
	 * This defines the number of slots in the lock table that is used to track
	 * readers in the the environment. The default is 126. Starting a read-only
	 * transaction normally ties a lock table slot to the current thread until the
	 * environment closes or the thread exits. If
	 * {@link EnvFlags#NOSTICKYTHREADS} is in use, #mdb_txn_begin()
	 * instead ties the slot to the MDB_txn object until it or the #MDB_env object
	 * is destroyed. This function may only be called after #mdb_env_create() and
	 * before #mdb_env_open().
	 *
	 * @param size
	 *            The maximum number of reader lock table slots
	 */
	public void setMaxReaders(int size) {
		checkErrorCode(this, mdbx_env_set_maxreaders(pointer(), size));
	}

	//====================================================//
	// Long-lived readers (MVCC)
	// https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers
	//====================================================//

	/**
	 * <p>
	 * Install, replace or remove the Handle-Slow-Readers callback.
	 * </p>
	 * libmdbx calls it when a write transaction runs out of space because a long-lived reader holds an old MVCC
	 * snapshot. See {@link HandleSlowReaders} for the rules the handler must follow. It may be set at any time
	 * after the environment is created, before or after it is opened.
	 *
	 * @param handler
	 *            the handler, or {@code null} to remove it
	 */
	public void setHandleSlowReaders(HandleSlowReaders handler) {
		if (handler == null) {
			checkErrorCode(this, mdbx_env_set_hsr(pointer(), 0));
			hsrHandler = null;
			return;
		}
		if (hsrStub == null) {
			hsrArena = Arena.ofShared();
			hsrStub = hsrUpcallStub(hsrArena);
		}
		hsrHandler = handler;
		checkErrorCode(this, mdbx_env_set_hsr(pointer(), hsrStub.address()));
	}

	/** {@return the Handle-Slow-Readers callback installed through this object, or {@code null}} */
	public HandleSlowReaders getHandleSlowReaders() {
		return hsrHandler;
	}

	private MemorySegment hsrUpcallStub(Arena arena) {
		try {
			Class<?> tid = TID_LAYOUT.carrier();
			MethodHandle handle = MethodHandles.lookup()
					.findVirtual(Env.class, "hsrUpcall", MethodType.methodType(int.class, MemorySegment.class, //$NON-NLS-1$
							MemorySegment.class, int.class, tid, long.class, int.class, long.class, int.class))
					.bindTo(this);
			FunctionDescriptor descriptor = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
					ValueLayout.ADDRESS, ValueLayout.JAVA_INT, TID_LAYOUT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT,
					ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT);
			return Linker.nativeLinker().upcallStub(handle, descriptor, arena);
		}
		catch (ReflectiveOperationException failure) {
			throw new IllegalStateException(failure);
		}
	}

	@SuppressWarnings("unused") // Windows: 32-bit thread id
	private int hsrUpcall(MemorySegment env, MemorySegment txn, int pid, int tid, long laggard, int gap, long space,
			int retry) {
		return hsrUpcall(env, txn, pid, Integer.toUnsignedLong(tid), laggard, gap, space, retry);
	}

	private int hsrUpcall(MemorySegment env, MemorySegment txn, int pid, long tid, long laggard, int gap, long space,
			int retry) {
		HandleSlowReaders handler = hsrHandler;
		if (handler == null) {
			return HandleSlowReaders.Action.GIVE_UP.getCode();
		}
		try {
			HandleSlowReaders.Action action = handler.onSlowReader(new HandleSlowReaders.SlowReader(
					Integer.toUnsignedLong(pid), tid, laggard, Integer.toUnsignedLong(gap), space, retry));
			return action == null ? HandleSlowReaders.Action.GIVE_UP.getCode() : action.getCode();
		}
		catch (Throwable failure) { // An exception leaving an upcall aborts the JVM.
			try {
				log.error("Handle-Slow-Readers callback failed", failure); //$NON-NLS-1$
			}
			catch (Throwable _) {
				// nothing more can be done here
			}
			return HandleSlowReaders.Action.GIVE_UP.getCode();
		}
	}

	/**
	 * <p>
	 * Check the reader lock table for stale entries.
	 * </p>
	 * Clears the slots of readers whose process or thread has died without ending its transaction, so they no
	 * longer hold back page reuse. libmdbx also runs this check when opening the environment and before growing
	 * the database.
	 *
	 * @return the number of stale slots that were cleared
	 */
	public int readerCheck() {
		int[] dead = new int[1];
		checkErrorCode(this, mdbx_reader_check(pointer(), dead));
		return dead[0];
	}

	/**
	 * <p>
	 * List the entries of the reader lock table.
	 * </p>
	 * Use it to find long-lived readers: those with a large {@link ReaderInfo#lag()} or
	 * {@link ReaderInfo#bytesRetained()}.
	 *
	 * @return the active readers, possibly empty
	 */
	public List<ReaderInfo> readerList() {
		ReaderCollector collector = new ReaderCollector();
		try (Arena arena = Arena.ofConfined()) {
			Class<?> tid = TID_LAYOUT.carrier();
			MethodHandle handle = MethodHandles.lookup()
					.findVirtual(ReaderCollector.class, "apply", MethodType.methodType(int.class, MemorySegment.class, //$NON-NLS-1$
							int.class, int.class, int.class, tid, long.class, long.class, long.class, long.class))
					.bindTo(collector);
			FunctionDescriptor descriptor = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
					ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, TID_LAYOUT, ValueLayout.JAVA_LONG,
					ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG);
			MemorySegment stub = Linker.nativeLinker().upcallStub(handle, descriptor, arena);
			checkErrorCode(this, mdbx_reader_list(pointer(), stub.address(), 0));
		}
		catch (ReflectiveOperationException failure) {
			throw new IllegalStateException(failure);
		}
		return collector.readers;
	}

	private static final class ReaderCollector {
		final List<ReaderInfo> readers = new ArrayList<>();

		@SuppressWarnings("unused") // Windows: 32-bit thread id
		int apply(MemorySegment ctx, int num, int slot, int pid, int thread, long txnid, long lag, long used,
				long retained) {
			return apply(ctx, num, slot, pid, Integer.toUnsignedLong(thread), txnid, lag, used, retained);
		}

		int apply(MemorySegment ctx, int num, int slot, int pid, long thread, long txnid, long lag, long used,
				long retained) {
			try {
				readers.add(new ReaderInfo(num, slot, Integer.toUnsignedLong(pid), thread, txnid, lag, used, retained));
				return 0;
			}
			catch (Throwable _) { // An exception leaving an upcall aborts the JVM.
				return -1;
			}
		}
	}

	/**
	 * <p>
	 * Reserve a reader slot for the current thread ahead of time.
	 * </p>
	 * The thread's first read transaction then skips the reader-table lock.
	 *
	 * @return false if the thread was already registered
	 */
	public boolean registerThread() {
		int rc = mdbx_thread_register(pointer());
		checkErrorCode(this, rc);
		return rc == JNI.MDBX_SUCCESS;
	}

	/**
	 * Release the reader slot reserved by {@link #registerThread()}.
	 *
	 * @return false if the thread was not registered
	 */
	public boolean unregisterThread() {
		int rc = mdbx_thread_unregister(pointer());
		checkErrorCode(this, rc);
		return rc == JNI.MDBX_SUCCESS;
	}

	/**
	 * @return the maximum key size in bytes
	 * @deprecated Use {@link Env#getMaxKeySize(int)} or {@link Env#getMaxValSize(int)} instead.
	 */
	@Deprecated
	public long getMaxKeySize() {
		return mdbx_env_get_maxkeysize(pointer());
	}

	/**
	 * Returns the maximum key size.
	 *
	 * @param flags the database flags
	 * @return the size in bytes, or -1 on failure
	 */
	public long getMaxKeySize(int flags) {
		return mdbx_env_get_maxkeysize_ex(pointer(), flags);
	}

	/**
	 * Returns the maximum value size.
	 *
	 * @param flags the database flags
	 * @return the size in bytes, or -1 on failure
	 */
	public long getMaxValSize(int flags) {
		return mdbx_env_get_maxvalsize_ex(pointer(), flags);
	}

	/** {@return the flags of the environment, as defined in {@link EnvFlags}} */
	public int getFlags() {
		long[] flags = new long[1];
		checkErrorCode(this, mdbx_env_get_flags(pointer(), flags));
		return (int) flags[0];
	}

	/**
	 * Sets flags on the environment.
	 *
	 * @param flags options from {@link EnvFlags}, combined with OR
	 */
	public void addFlags(int flags) {
		checkErrorCode(this, mdbx_env_set_flags(pointer(), flags, 1));
	}

	/**
	 * Clears flags on the environment.
	 *
	 * @param flags options from {@link EnvFlags}, combined with OR
	 */
	public void removeFlags(int flags) {
		checkErrorCode(this, mdbx_env_set_flags(pointer(), flags, 0));
	}

	/**
	 * {@return pointer to user context}
	 */
	public long getUserContext() {
		return mdbx_env_get_userctx(pointer());
	}

	/**
	 * Sets the user context of this environment.
	 *
	 * @param ctx the context; ignored if null
	 */
	public void setUserContext(NativeObject ctx) {
		if (ctx != null) {
			mdbx_env_set_userctx(pointer(), ctx.pointer());
		}
	}

	/**
	 * Sets runtime options of the environment.
	 *
	 * @param options the options to set
	 */
	public void setOptions(List<EnvOption> options) {
		for (EnvOption option : options) {
			checkErrorCode(this, mdbx_env_set_option(pointer(), option.getOption(), option.getValue()));
		}
	}

	/**
	 * @return Information about the MDBX environment.
	 *
	 * @deprecated Use {@link Env#info(Transaction)} instead.
	 */
	@Deprecated
	public EnvInfo info() {
		MDBX_envinfo rc = new MDBX_envinfo();
		mdbx_env_info(pointer(), rc, JNI.SIZEOF_ENVINFO);
		return new EnvInfo(rc);
	}

	/**
	 * Version of the method that runs within a transaction. Replaces previous version from {@link Env}
	 *
	 * @param txn the transaction to read in
	 * @return Information about the MDBX environment.
	 */
	public EnvInfo info(Transaction txn) {
		MDBX_envinfo rc = new MDBX_envinfo();
		mdbx_env_info_ex(pointer(), txn.pointer(), rc, JNI.SIZEOF_ENVINFO);
		return new EnvInfo(rc);
	}

	/**
	 * @return Statistics about the MDBX environment.
	 *
	 * @deprecated Use {@link Env#stat(Transaction)} instead.
	 */
	@Deprecated
	public Stat stat() {
		MDBX_stat rc = new MDBX_stat();
		mdbx_env_stat(pointer(), rc, JNI.SIZEOF_STAT);
		return new Stat(rc);
	}

	/**
	 * Version of the method that runs within a transaction. Replaces previous version from {@link Env}
	 *
	 * @param txn the transaction to read in
	 * @return Statistics about the MDBX environment.
	 */
	public Stat stat(Transaction txn) {
		MDBX_stat rc = new MDBX_stat();
		mdbx_env_stat_ex(pointer(), txn.pointer(), rc, JNI.SIZEOF_STAT);
		return new Stat(rc);
	}

	/** {@return statistics of the cursor pool, or null if cursors are not pooled} */
	public String getPoolStats() {
		if (usePooledCursors()) {
			return cursorPool.getStats();
		}
		return null;
	}

	/**
	 * @return Percent full for the whole Db environment.
	 *
	 * @deprecated Use version with {@link Transaction} argument instead. This one can at times return erratic
	 *             results.
	 */
	@Deprecated
	public float percentageFull() {
		Stat stat2 = stat();
		EnvInfo info2 = info();

		if (stat2.ms_psize == 0) {
			return 0.0f;
		}

		long nbrPages = info2.getMapSize() / stat2.ms_psize;
		return (info2.getLastPgNo() / (float)nbrPages) * 100;
	}

	/**
	 * Returns how full the memory map is.
	 *
	 * @param txn the transaction to read in
	 * @return the last used page as a percentage of the pages in the map
	 */
	public float percentageFull(Transaction txn) {
		Stat stat2 = stat(txn);
		EnvInfo info2 = info(txn);

		if (stat2.ms_psize == 0) {
			return 0.0f;
		}

		long nbrPages = info2.getMapSize() / stat2.ms_psize;
		return (info2.getLastPgNo() / (float)nbrPages) * 100;
	}

	/**
	 * Creates a cursor that is not bound to a transaction and database yet.
	 *
	 * @return the cursor
	 */
	public Cursor createCursor() {
		try {
			return new Cursor(this, createMdbxCursor(), null, null);
		}
		catch (MDBXException e) {
			String msg = "Failed creating cursor for " + this; //$NON-NLS-1$
			throw new MDBXException(msg, e);
		}
	}

	/**
	 * Creates a cursor for a secondary database that is not bound to a transaction and database yet.
	 *
	 * @return the cursor, a {@link SecondaryCursor}
	 */
	public Cursor createSecondaryCursor() {
		try {
			return new SecondaryCursor(this, createMdbxCursor(), null, null);
		}
		catch (MDBXException e) {
			String msg = "Failed creating secondary cursor for " + this; //$NON-NLS-1$
			throw new MDBXException(msg, e);
		}
	}

	private long createMdbxCursor() {
		if (log.isTraceEnabled())
			log.trace("Calling cursor open for {}", this); //$NON-NLS-1$
		long cursorPtr = mdbx_cursor_create(0);
		if (cursorPtr == 0) {
			throw new MDBXException("Create cursor returned null"); //$NON-NLS-1$
		}
		return cursorPtr;
	}

	/**
	 * Starts a write transaction.
	 *
	 * @return the transaction
	 */
	public Transaction createTransaction() {
		return createTransaction(null, false);
	}

	/**
	 * Starts a transaction.
	 *
	 * @param readOnly true for a read-only transaction
	 * @return the transaction
	 */
	public Transaction createTransaction(boolean readOnly) {
		return createTransaction(null, readOnly);
	}

	/**
	 * Starts a read-only transaction.
	 *
	 * @return the transaction
	 * @see com.castortech.mdbxjni.Env#createTransaction(Transaction, boolean)
	 */
	public Transaction createReadTransaction() {
		return createTransaction(null, true);
	}

	/**
	 * Starts a write transaction.
	 *
	 * @return the transaction
	 * @see com.castortech.mdbxjni.Env#createTransaction(Transaction, boolean)
	 */
	public Transaction createWriteTransaction() {
		return createTransaction(null, false);
	}

	/**
	 * Starts a write transaction, nested in another one if a parent is given.
	 *
	 * @param parent the parent transaction, or null for none
	 * @return the transaction
	 * @see com.castortech.mdbxjni.Env#createTransaction(Transaction, boolean)
	 */
	public Transaction createTransaction(Transaction parent) {
		return createTransaction(parent, false);
	}

	/**
	 * <p>
	 * Create a transaction for use with the environment.
	 * </p>
	 * <p>
	 * The transaction handle may be discarded using #mdb_txn_abort() or
	 * #mdb_txn_commit().
	 * </p>
	 * <p>
	 * A transaction and its cursors must only be used by a single thread, and a
	 * thread may only have a single transaction at a time. If MDB_NOTLS is in use,
	 * this does not apply to read-only transactions. Cursors may not span
	 * transactions.
	 * </p>
	 *
	 * @param parent
	 *            If this parameter is non-NULL, the new transaction will be a
	 *            nested transaction, with the transaction indicated by \b parent as
	 *            its parent. Transactions may be nested to any level. A parent
	 *            transaction and its cursors may not issue any other operations
	 *            than mdb_txn_commit and mdb_txn_abort while it has active child
	 *            transactions.
	 * @param readOnly
	 *            This transaction will not perform any write operations.
	 * @return transaction handle
	 * <b>Note</b> A transaction and its cursors must only be used by a single thread, and
	 *       a thread may only have a single transaction at a time. If {@link EnvFlags#NOSTICKYTHREADS} is in
	 *       use, this does not apply to read-only transactions.
	 * <b>Note</b> Cursors may not span transactions.
	 */
	public Transaction createTransaction(Transaction parent, boolean readOnly) {
		long[] txpointer = new long[1];
		checkErrorCode(this, mdbx_txn_begin(pointer(),
				parent == null ? 0 : parent.pointer(), readOnly ? MDBX_RDONLY : 0, txpointer));
		return new Transaction(this, txpointer[0], readOnly);
	}

	/**
	 * Starts a transaction with a user context.
	 *
	 * @param parent the parent transaction, or null for none
	 * @param readOnly true for a read-only transaction
	 * @param ctx the user context, not null
	 * @return the transaction
	 * @see Transaction#getUserContext()
	 */
	public Transaction createTransaction(Transaction parent, boolean readOnly, NativeObject ctx) {
		long[] txpointer = new long[1];
		checkErrorCode(this, mdbx_txn_begin_ex(pointer(),
				parent == null ? 0 : parent.pointer(), readOnly ? MDBX_RDONLY : 0, txpointer, ctx.pointer()));
		return new Transaction(this, txpointer[0], readOnly);
	}

	/**
	 * <p>
	 * Open a database in the environment.
	 * </p>
	 * <p>
	 * A database handle denotes the name and parameters of a database,
	 * independently of whether such a database exists. The database handle may be
	 * discarded by calling #mdb_dbi_close(). The old database handle is returned if
	 * the database was already open. The handle may only be closed once. The
	 * database handle will be private to the current transaction until the
	 * transaction is successfully committed. If the transaction is aborted the
	 * handle will be closed automatically. After a successful commit the handle
	 * will reside in the shared environment, and may be used by other transactions.
	 * This function must not be called from multiple concurrent transactions. A
	 * transaction that uses this function must finish (either commit or abort)
	 * before any other transaction may use this function.
	 * </p>
	 * To use named databases (with name != NULL), #mdb_env_set_maxdbs() must be
	 * called before opening the environment. Database names are kept as keys in the
	 * unnamed database.
	 *
	 * @param tx
	 *            A transaction handle.
	 * @param name
	 *            The name of the database to open. If only a single database is
	 *            needed in the environment, this value may be NULL.
	 * @param flags
	 *            Special options for this database. This parameter must be set to 0
	 *            or by bitwise OR'ing together one or more of the values described
	 *            here.
	 *            <ul>
	 *            <li>{@link com.castortech.mdbxjni.Constants#REVERSEKEY} Keys are
	 *            strings to be compared in reverse order, from the end of the
	 *            strings to the beginning. By default, Keys are treated as strings
	 *            and compared from beginning to end.
	 *            <li>{@link com.castortech.mdbxjni.Constants#DUPSORT} Duplicate
	 *            keys may be used in the database. (Or, from another perspective,
	 *            keys may have multiple data items, stored in sorted order.) By
	 *            default keys must be unique and may have only a single data item.
	 *            <li>{@link com.castortech.mdbxjni.Constants#INTEGERKEY} Keys are
	 *            binary integers in native byte order. Setting this option requires
	 *            all keys to be the same size, typically sizeof(int) or
	 *            sizeof(size_t).
	 *            <li>{@link com.castortech.mdbxjni.Constants#DUPFIXED} This flag
	 *            may only be used in combination with
	 *            {@link com.castortech.mdbxjni.Constants#DUPSORT}. This option
	 *            tells the library that the data items for this database are all
	 *            the same size, which allows further optimizations in storage and
	 *            retrieval. When all data items are the same size, the
	 *            #MDB_GET_MULTIPLE and #MDB_NEXT_MULTIPLE cursor operations may be
	 *            used to retrieve multiple items at once.
	 *            <li>{@link com.castortech.mdbxjni.Constants#INTEGERDUP} This
	 *            option specifies that duplicate data items are also integers, and
	 *            should be sorted as such.
	 *            <li>{@link com.castortech.mdbxjni.Constants#REVERSEDUP} This
	 *            option specifies that duplicate data items should be compared as
	 *            strings in reverse order.
	 *            <li>{@link com.castortech.mdbxjni.Constants#CREATE} Create the
	 *            named database if it doesn't exist. This option is not allowed in
	 *            a read-only transaction or a read-only environment.
	 *            </ul>
	 * @return A database handle.
	 */
	public Database openDatabase(Transaction tx, String name, int flags) {
		if (tx == null) {
			return openDatabase(name, flags);
		}

		checkArgNotNull(tx, "tx"); //$NON-NLS-1$
		// checkArgNotNull(name, "name");
		long[] dbi = new long[1];
		checkErrorCode(this, tx, mdbx_dbi_open(tx.pointer(), name, flags, dbi));
		return new Database(this, dbi[0], name);
	}

	/**
	 * Opens a database with the given configuration.
	 *
	 * @param tx transaction handle, or null to use a transaction of its own
	 * @param name the name, or null for the main database
	 * @param config the configuration
	 * @return the database
	 */
	public Database openDatabase(Transaction tx, String name, DatabaseConfig config) {
		checkArgNotNull(config, "config"); //$NON-NLS-1$

		if (tx == null) {
			return openDatabase(name, config);
		}

		checkArgNotNull(tx, "tx"); //$NON-NLS-1$
		int flags = setFlags(config);

		if (config.getKeyComparator() != null || config.getDataComparator() != null) {
			return openDatabase(tx, name, flags, config.getKeyComparator(), config.getDataComparator());
		}

		return openDatabase(tx, name, flags);
	}

	/**
	 * Opens the main (unnamed) database.
	 *
	 * @return the database
	 * @see #openDatabase(Transaction, String, int)
	 */
	public Database openDatabase() {
		return openDatabase(null, Constants.CREATE);
	}

	/**
	 * Opens a database with its own ordering under the name {@code mdbxjni.compared}, and creates it if it
	 * does not exist.
	 *
	 * @param keyComp the comparator for keys, or null for the default order
	 * @param dataComp the comparator for duplicate values, or null for the default order
	 * @return the database
	 */
	public Database openDatabase(Comparator<byte[]> keyComp, Comparator<byte[]> dataComp) {
		return openDatabase(null, Constants.CREATE, keyComp, dataComp);
	}

	/**
	 * Opens a database in a transaction of its own, and creates it if it does not exist.
	 *
	 * @param name the name, or null for the main database
	 * @return the database
	 * @see #openDatabase(Transaction, String, int)
	 */
	public Database openDatabase(String name) {
		return openDatabase(name, Constants.CREATE);
	}

	/**
	 * Opens a database with its own ordering, and creates it if it does not exist.
	 *
	 * @param name the name, or null
	 * @param keyComp the comparator for keys, or null for the default order
	 * @param dataComp the comparator for duplicate values, or null for the default order
	 * @return the database
	 */
	public Database openDatabase(String name, Comparator<byte[]> keyComp, Comparator<byte[]> dataComp) {
		return openDatabase(name, Constants.CREATE, keyComp, dataComp);
	}

	/**
	 * Opens a database in a transaction of its own.
	 *
	 * @param name the name, or null for the main database
	 * @param flags options as for {@link #openDatabase(Transaction, String, int)}
	 * @return the database
	 */
	public Database openDatabase(String name, int flags) {
		// checkArgNotNull(name, "name");
		try (Transaction tx = createTransaction()) {
			Database result = openDatabase(tx, name, flags);
			tx.commit();
			return result;
		}
	}

	/**
	 * Opens a database with its own ordering, in a transaction of its own.
	 *
	 * @param name the name, or null
	 * @param flags options as for {@link #openDatabase(Transaction, String, int)}
	 * @param keyComp the comparator for keys, or null for the default order
	 * @param dataComp the comparator for duplicate values, or null for the default order
	 * @return the database
	 */
	public Database openDatabase(String name, int flags, Comparator<byte[]> keyComp,
			Comparator<byte[]> dataComp) {
		// checkArgNotNull(name, "name");
		try (Transaction tx = createTransaction()) {
			Database result = openDatabase(tx, name, flags, keyComp, dataComp);
			tx.commit();
			return result;
		}
	}

	/**
	 * Opens a database with the given configuration, in a transaction of its own.
	 *
	 * @param name the name, or null for the main database
	 * @param config the configuration
	 * @return the database
	 */
	public Database openDatabase(String name, DatabaseConfig config) {
		try (Transaction tx = createTransaction()) {
			Database result = openDatabase(tx, name, config);
			tx.commit();
			return result;
		}
	}

	/**
	 * Opens a database with its own ordering. The comparators must give the same order each time the database
	 * is opened. A database without a name is opened as {@code mdbxjni.compared}.
	 *
	 * @param tx transaction handle
	 * @param name the name, or null
	 * @param flags options as for {@link #openDatabase(Transaction, String, int)}
	 * @param keyComp the comparator for keys, or null for the default order
	 * @param dataComp the comparator for duplicate values, or null for the default order
	 * @return the database
	 */
	public Database openDatabase(Transaction tx, String name, int flags, Comparator<byte[]> keyComp,
			Comparator<byte[]> dataComp) {
		// The main table already has its comparator once the environment is open.
		if (name == null && (keyComp != null || dataComp != null)) {
			name = "mdbxjni.compared"; //$NON-NLS-1$
		}
		if (log.isDebugEnabled())
			log.debug("Opening database for {} with flags:{}", name, flags); //$NON-NLS-1$

		if (tx == null) {
			return openDatabase(name, flags, keyComp, dataComp);
		}

		long keyCmpAddr = 0L;
		long dataCmpAddr = 0L;

		checkArgNotNull(tx, "tx"); //$NON-NLS-1$
		// checkArgNotNull(name, "name");
		long[] dbi = new long[1];

		if (keyComp != null) {
			keyComparator = keyComp;
			keyCmpStub = comparatorStub(this::compareKeyUpcall);
			keyCmpAddr = keyCmpStub.address();
		}

		if (dataComp != null) {
			dataComparator = dataComp;
			dataCmpStub = comparatorStub(this::compareDataUpcall);
			dataCmpAddr = dataCmpStub.address();
		}

		checkErrorCode(this, tx, mdbx_dbi_open_ex(tx.pointer(), name, flags, dbi, keyCmpAddr, dataCmpAddr));
		return new Database(this, dbi[0], name);
	}

	private int compareKeyUpcall(MemorySegment left, MemorySegment right) {
		try {
			return (int) compareKey(left.address(), right.address());
		}
		catch (RuntimeException failure) {
			return -1;
		}
	}

	private int compareDataUpcall(MemorySegment left, MemorySegment right) {
		try {
			return (int) compareData(left.address(), right.address());
		}
		catch (RuntimeException failure) {
			return -1;
		}
	}

	private MemorySegment comparatorStub(NativeCompare compare) {
		try {
			if (comparatorArena == null) {
				comparatorArena = Arena.ofShared();
			}
			MethodHandle handle = MethodHandles.lookup().findVirtual(NativeCompare.class, "compare", //$NON-NLS-1$
					MethodType.methodType(int.class, MemorySegment.class, MemorySegment.class)).bindTo(compare);
			FunctionDescriptor descriptor = FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
					ValueLayout.ADDRESS);
			return Linker.nativeLinker().upcallStub(handle, descriptor, comparatorArena);
		}
		catch (ReflectiveOperationException failure) {
			throw new IllegalStateException(failure);
		}
	}

	@FunctionalInterface
	private interface NativeCompare {
		int compare(MemorySegment left, MemorySegment right);
	}

	/**
	 * Compares two keys for libmdbx. Not meant to be called by applications.
	 *
	 * @param o1 pointer to the first key
	 * @param o2 pointer to the second key
	 * @return a negative number, 0 or a positive number
	 */
	public long compareKey(long o1, long o2) {  //NOUCD: Called via Callback constructor in openDatabase
		Value v1 = new Value();
		map_val(o1, v1);

		Value v2 = new Value();
		map_val(o2, v2);

		byte[] key1 = v1.toByteArray();
		byte[] key2 = v2.toByteArray();

		return keyComparator.compare(key1, key2);
	}

	/**
	 * Compares two values for libmdbx. Not meant to be called by applications.
	 *
	 * @param o1 pointer to the first value
	 * @param o2 pointer to the second value
	 * @return a negative number, 0 or a positive number
	 */
	public long compareData(long o1, long o2) {  //NOUCD: Called via Callback constructor in openDatabase
		Value v1 = new Value();
		map_val(o1, v1);

		Value v2 = new Value();
		map_val(o2, v2);

		byte[] key1 = v1.toByteArray();
		byte[] key2 = v2.toByteArray();

		return dataComparator.compare(key1, key2);
	}

	/**
	 * Opens a secondary database in a transaction of its own, and creates it if it does not exist. The whole
	 * primary value is the secondary key.
	 *
	 * @param primary the primary database
	 * @param name the name of the secondary database
	 * @return the secondary database
	 */
	public SecondaryDatabase openSecondaryDatabase(Database primary, String name) {
		return openSecondaryDatabase(primary, name, Constants.CREATE);
	}

	/**
	 * Opens a secondary database in a transaction of its own. The whole primary value is the secondary key.
	 *
	 * @param primary the primary database
	 * @param name the name of the secondary database
	 * @param flags options as for {@link #openDatabase(Transaction, String, int)}
	 * @return the secondary database
	 */
	public SecondaryDatabase openSecondaryDatabase(Database primary, String name, int flags) {
		try (Transaction tx = createTransaction()) {
			SecondaryDatabase result = openSecondaryDatabase(tx, primary, name, flags);
			try {
				tx.commit();
			}
			catch (RuntimeException e) {
				primary.dissociate(result);
				throw e;
			}
			return result;
		}
	}

	/**
	 * Opens a secondary database. The whole primary value is the secondary key. Records already in the primary
	 * database are not indexed.
	 *
	 * @param tx transaction handle, or null to use a transaction of its own
	 * @param primary the primary database
	 * @param name the name of the secondary database
	 * @param flags options as for {@link #openDatabase(Transaction, String, int)}
	 * @return the secondary database
	 */
	public SecondaryDatabase openSecondaryDatabase(Transaction tx, Database primary, String name, int flags) {
		if (tx == null) {
			return openSecondaryDatabase(primary, name, flags);
		}

		checkArgNotNull(tx, "tx"); //$NON-NLS-1$
		checkArgNotNull(primary, "primary"); //$NON-NLS-1$
		// checkArgNotNull(name, "name");
		long[] dbi = new long[1];
		checkErrorCode(this, tx, mdbx_dbi_open(tx.pointer(), name, flags, dbi));
		SecondaryDbConfig config = new SecondaryDbConfig();
		SecondaryDatabase secDb = new SecondaryDatabase(this, primary, dbi[0], name, config);

		if (associateDbs(tx, primary, secDb)) {
			return secDb;
		}
		else {
			throw new MDBXException("Error associating databases");
		}
	}

	/**
	 * Opens a secondary database with the given configuration, in a transaction of its own.
	 *
	 * @param primary the primary database
	 * @param name the name of the secondary database
	 * @param config the configuration, with the key creator
	 * @return the secondary database
	 */
	public SecondaryDatabase openSecondaryDatabase(Database primary, String name, SecondaryDbConfig config) {
		try (Transaction tx = createTransaction()) {
			SecondaryDatabase result = openSecondaryDatabase(tx, primary, name, config);
			try {
				tx.commit();
			}
			catch (RuntimeException e) {
				primary.dissociate(result);
				throw e;
			}
			return result;
		}
	}

	/**
	 * Opens a secondary database with the given configuration. Records already in the primary database are not
	 * indexed.
	 *
	 * @param tx transaction handle, or null to use a transaction of its own
	 * @param primary the primary database
	 * @param name the name of the secondary database
	 * @param config the configuration, with the key creator
	 * @return the secondary database
	 */
	public SecondaryDatabase openSecondaryDatabase(Transaction tx, Database primary, String name,
			SecondaryDbConfig config) {
		if (tx == null) {
			return openSecondaryDatabase(primary, name, config);
		}

		checkArgNotNull(tx, "tx"); //$NON-NLS-1$
		checkArgNotNull(primary, "primary"); //$NON-NLS-1$
		checkArgNotNull(config, "config"); //$NON-NLS-1$

		int flags = setFlags(config);
		long[] dbi = new long[1];
		checkErrorCode(this, tx, mdbx_dbi_open(tx.pointer(), name, flags, dbi));
		SecondaryDatabase secDb = new SecondaryDatabase(this, primary, dbi[0], name, config);

		if (associateDbs(tx, primary, secDb)) {
			return secDb;
		}
		else {
			throw new MDBXException("Error associating databases");
		}
	}

	private boolean associateDbs(Transaction tx, Database primary, SecondaryDatabase secondary) {
		boolean succeeded = false;
		try {
			primary.associate(tx, secondary);
			succeeded = true;
		}
		finally {
			if (!succeeded)
				try {
					primary.close();
				}
				catch (Exception e) {
					// Ignore it -- there is already an exception in flight.
				}
		}
		return succeeded;
	}

	/**
	 * Lists the names in the main database, which are those of the named databases.
	 *
	 * @param tx transaction handle
	 * @return the names
	 */
	public List<String> listDatabases(Transaction tx) {
		List<String> dbNames = new ArrayList<>();

		try (Cursor cursor = getMainDb().openCursor(tx)) {
			while (true) {
				byte[] key = new byte[1];
				Entry entry = cursor.get(NEXT_NODUP, key, null);
				if (entry == null) {
					break;
				}
				String keyVal = string(entry.getKey());
				dbNames.add(keyVal);
			}
		}
		return dbNames;
	}

	/**
	 * Makes this thread take its native buffers from a memory pool until {@link #popMemoryPool()} is called.
	 *
	 * @param size the size of the pool in bytes
	 */
	public static void pushMemoryPool(int size) {
		NativeBuffer.pushMemoryPool(size);
	}

	/** Ends the use of the memory pool started with {@link #pushMemoryPool(int)} on this thread. */
	public static void popMemoryPool() {
		NativeBuffer.popMemoryPool();
	}

	private int setFlags(DatabaseConfig config) {
		int flags = 0;

		if (config.isReverseKey()) {
			flags |= Constants.REVERSEKEY;
		}

		if (config.isDupSort()) {
			flags |= Constants.DUPSORT;
		}

		if (config.isIntegerKey()) {
			flags |= Constants.INTEGERKEY;
		}

		if (config.isDupFixed()) {
			flags |= Constants.DUPFIXED;
		}

		if (config.isIntegerDup()) {
			flags |= Constants.INTEGERDUP;
		}

		if (config.isReverseDup()) {
			flags |= Constants.REVERSEDUP;
		}

		if (config.isCreate()) {
			flags |= Constants.CREATE;
		}

		if (config.isAccede()) {
			flags |= Constants.DBACCEDE;
		}

		return flags;
	}

	/**
	 * Sets the log level and debug flags of libmdbx for the whole process, and sends its messages to the
	 * logger of this class.
	 *
	 * @param logLevel the log level
	 * @param debugFlags {@code MDBX_DBG_*} flags, combined with OR
	 * @return the settings before the call
	 */
	public DebugState setupDebug(MdbxLogLevel logLevel, int debugFlags) {
		installLogger();
		int rc = mdbx_h.mdbx_setup_debug_nofmt(logLevel.getValue(), debugFlags, loggerStub, loggerBuffer,
				loggerBuffer.byteSize());
		return new DebugState(rc);
	}

	private static void installLogger() {
		if (loggerStub != null) {
			return;
		}
		try {
			loggerBuffer = Arena.global().allocate(1024);
			MethodHandle handle = MethodHandles.lookup().findStatic(Env.class, "logNofmt", //$NON-NLS-1$
					MethodType.methodType(void.class, int.class, long.class, int.class, long.class, int.class));
			FunctionDescriptor descriptor = FunctionDescriptor.ofVoid(ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG,
					ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT);
			loggerStub = Linker.nativeLinker().upcallStub(handle, descriptor, Arena.global());
		}
		catch (ReflectiveOperationException failure) {
			throw new IllegalStateException(failure);
		}
	}

	private static void logNofmt(int level, long function, int line, long message, int length) {
		try {
			String name = function == 0 ? "" : MemorySegment.ofAddress(function).reinterpret(256).getString(0); //$NON-NLS-1$
			String text = ""; //$NON-NLS-1$
			if (message != 0 && length > 0) {
				byte[] raw = MemorySegment.ofAddress(message).reinterpret(Integer.toUnsignedLong(length))
						.toArray(ValueLayout.JAVA_BYTE);
				text = new String(raw, StandardCharsets.UTF_8);
			}
			if (text.contains("MDBX_NOTFOUND")) { //$NON-NLS-1$
				return;
			}
			MdbxLogLevel.log(level, log, "Function:{}, line:{}, msg:{}", name, line, text); //$NON-NLS-1$
		}
		catch (RuntimeException _) {
			// An exception leaving an upcall aborts the JVM.
		}
	}


	/**
	 * Receives log entries from libmdbx. Not meant to be called by applications.
	 *
	 * @param level the {@code MDBX_LOG_*} level
	 * @param fctnNamePtr pointer to the name of the native function
	 * @param line the source line
	 * @param formatPtr pointer to the message format
	 * @param argsPtr pointer to the message arguments
	 * @return always 0
	 */
	public long logDebug(long level, long fctnNamePtr, long line, long formatPtr, long argsPtr) {  //NOUCD: Called via Callback constructor in openDatabase
		String fctnName = Util.string(fctnNamePtr);
		NativeBuffer buffer = NativeBuffer.create(1024);
		map_printf(buffer.self, 1024, formatPtr, argsPtr);
		String msg = Util.string(buffer.self);
		buffer.delete();

		if (msg != null && msg.contains("MDBX_NOTFOUND")) { //$NON-NLS-1$
			return 0;
		}

		MdbxLogLevel.log((int)level, log, "Function:{}, line:{}, msg:{}", fctnName, line, msg); //$NON-NLS-1$
		return 0;
	}
}