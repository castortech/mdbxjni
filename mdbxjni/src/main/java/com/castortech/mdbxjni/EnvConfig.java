package com.castortech.mdbxjni;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Options for {@link Env#open(String, EnvConfig)}. Sizes and limits set to -1 keep the current value or the
 * libmdbx default.
 */
public class EnvConfig implements Cloneable {
	/** Extra validation of DB structure and pages content. */
	private boolean validation = false;
	private boolean noSubDir = false;
	private boolean readOnly = false;
	private boolean exclusive = false;
	private boolean accede = false;
	private boolean writeMap = false;
	private boolean noTLS = false;
	private boolean noReadAhead = false;
	private boolean noMemInit = false;
	private boolean coalesce = false;
	/** @see JNI#MDBX_LIFORECLAIM */
	private boolean lifoReclaim = false;
	/** @see JNI#MDBX_PAGEPERTURB */
	private boolean pagePerturb = false;
	private boolean syncDurable = false;
	private boolean noMetaSync = false;
	private boolean safeNoSync = false;
	private boolean mapAsync = false;
	private boolean utterlyNoSync = false;

	private List<EnvOption> options = new ArrayList<>();

	private int mode = 0644;  //this is octal
	private int maxReaders = -1;
	/** @see Env#setHandleSlowReaders(HandleSlowReaders) */
	private HandleSlowReaders handleSlowReaders;
	private long maxDbs = -1;
	private long pageSize = -1;

	private long mapLower = -1;
	private long mapSize = -1;  //represents geo now
	private long mapUpper = -1;
	private long mapGrowth = -1;
	private long mapShrink = -1;

	//Section of local settings (i.e. not part of what is configured mdbx but this library)

	/** True if cursors should be pooled and use bind/renew instead of standard open/close */
	private boolean usePooledCursors = false;

	/** Time between runs of the evictor thread */
	private Duration pooledCursorTimeBetweenEvictionRuns = Duration.ofMinutes(3);

	/** Maximum number of idle cursors to maintain in the pool */
	private int pooledCursorMaxIdle = 100;

	/** Minimum time that a cursor has to be idle before it can be discarded/closed */
	private Duration pooledCursorMinEvictableIdleTime = Duration.ofMinutes(1);

	/** Maximum number of seconds to wait for active cursors to be released when the pool is closing */
	private int pooledCloseMaxWaitSeconds = 10;

	/** {@return the UNIX permissions for files that are created} */
	public int getMode() {
		return mode;
	}

	/**
	 * Sets the UNIX permissions for files that are created.
	 *
	 * @param mode the permission bits
	 */
	public void setMode(int mode) {
		this.mode = mode;
	}

	/** {@return the maximum number of reader slots} */
	public int getMaxReaders() {
		return maxReaders;
	}

	/**
	 * Sets the maximum number of reader slots.
	 *
	 * @param maxReaders the number of slots
	 */
	public void setMaxReaders(int maxReaders) {
		this.maxReaders = maxReaders;
	}

	/**
	 * {@return the Handle-Slow-Readers callback, or null}
	 *
	 * @see Env#setHandleSlowReaders(HandleSlowReaders)
	 */
	public HandleSlowReaders getHandleSlowReaders() {
		return handleSlowReaders;
	}

	/**
	 * Install a Handle-Slow-Readers callback when the environment is opened.
	 *
	 * @param handleSlowReaders the callback, or null for none
	 * @see Env#setHandleSlowReaders(HandleSlowReaders)
	 */
	public void setHandleSlowReaders(HandleSlowReaders handleSlowReaders) {
		this.handleSlowReaders = handleSlowReaders;
	}

	/** {@return the maximum number of named databases} */
	public long getMaxDbs() {
		return maxDbs;
	}

	/**
	 * Sets the maximum number of named databases.
	 *
	 * @param maxDbs the number of databases
	 */
	public void setMaxDbs(long maxDbs) {
		this.maxDbs = maxDbs;
	}

	/** {@return the page size for a new database in bytes} */
	public long getPageSize() {
		return pageSize;
	}

	/**
	 * Sets the page size for a new database in bytes.
	 *
	 * @param pageSize the size in bytes
	 */
	public void setPageSize(long pageSize) {
		this.pageSize = pageSize;
	}

	/** {@return the lower bound of the database size in bytes} */
	public long getMapLower() {
		return mapLower;
	}

	/**
	 * Sets the lower bound of the database size in bytes.
	 *
	 * @param mapLower the size in bytes
	 */
	public void setMapLower(long mapLower) {
		this.mapLower = mapLower;
	}

	/** {@return the current database size in bytes} */
	public long getMapSize() {
		return mapSize;
	}

	/**
	 * Sets the current database size in bytes.
	 *
	 * @param mapSize the size in bytes
	 */
	public void setMapSize(long mapSize) {
		this.mapSize = mapSize;
	}

	/** {@return the upper bound of the database size in bytes} */
	public long getMapUpper() {
		return mapUpper;
	}

	/**
	 * Sets the upper bound of the database size in bytes.
	 *
	 * @param mapUpper the size in bytes
	 */
	public void setMapUpper(long mapUpper) {
		this.mapUpper = mapUpper;
	}

	/** {@return the growth step of the database file in bytes} */
	public long getMapGrowth() {
		return mapGrowth;
	}

	/**
	 * Sets the growth step of the database file in bytes.
	 *
	 * @param mapGrowth the size in bytes
	 */
	public void setMapGrowth(long mapGrowth) {
		this.mapGrowth = mapGrowth;
	}

	/** {@return the shrink threshold of the database file in bytes} */
	public long getMapShrink() {
		return mapShrink;
	}

	/**
	 * Sets the shrink threshold of the database file in bytes.
	 *
	 * @param mapShrink the size in bytes
	 */
	public void setMapShrink(long mapShrink) {
		this.mapShrink = mapShrink;
	}

	/**
	 * {@return true if extra checks are made on the structure and content of pages}
	 *
	 * @see JNI#MDBX_VALIDATION
	 */
	public boolean isValidation() {
		return validation;
	}

	/**
	 * Sets whether extra checks are made on the structure and content of pages.
	 *
	 * @param validation true to turn this on
	 * @see JNI#MDBX_VALIDATION
	 */
	public void setValidation(boolean validation) {
		this.validation = validation;
	}

	/**
	 * {@return true if the path names the database file itself instead of a directory}
	 *
	 * @see JNI#MDBX_NOSUBDIR
	 */
	public boolean isNoSubDir() {
		return noSubDir;
	}

	/**
	 * Sets whether the path names the database file itself instead of a directory.
	 *
	 * @param noSubDir true to turn this on
	 * @see JNI#MDBX_NOSUBDIR
	 */
	public void setNoSubDir(boolean noSubDir) {
		this.noSubDir = noSubDir;
	}

	/**
	 * {@return true if the environment is opened read-only}
	 *
	 * @see JNI#MDBX_RDONLY
	 */
	public boolean isReadOnly() {
		return readOnly;
	}

	/**
	 * Sets whether the environment is opened read-only.
	 *
	 * @param readOnly true to turn this on
	 * @see JNI#MDBX_RDONLY
	 */
	public void setReadOnly(boolean readOnly) {
		this.readOnly = readOnly;
	}

	/**
	 * {@return true if data is written through a writable memory map}
	 *
	 * @see JNI#MDBX_WRITEMAP
	 */
	public boolean isWriteMap() {
		return writeMap;
	}

	/**
	 * Sets whether data is written through a writable memory map.
	 *
	 * @param writeMap true to turn this on
	 * @see JNI#MDBX_WRITEMAP
	 */
	public void setWriteMap(boolean writeMap) {
		this.writeMap = writeMap;
	}

	/**
	 * {@return true if the flush of the meta page after a commit is left out}
	 *
	 * @see JNI#MDBX_NOMETASYNC
	 */
	public boolean isNoMetaSync() {
		return noMetaSync;
	}

	/**
	 * Sets whether the flush of the meta page after a commit is left out.
	 *
	 * @param noMetaSync true to turn this on
	 * @see JNI#MDBX_NOMETASYNC
	 */
	public void setNoMetaSync(boolean noMetaSync) {
		this.noMetaSync = noMetaSync;
	}

	/**
	 * {@return true if safe no-sync mode is on}
	 *
	 * @deprecated This method has been renamed to {@link EnvConfig#isSafeNoSync()}.
	 */
	@Deprecated
	public boolean isNoSync() {
		return isSafeNoSync();
	}

	/**
	 * Turns safe no-sync mode on or off.
	 *
	 * @param noSync true to turn it on
	 * @deprecated This method has been renamed to {@link EnvConfig#setSafeNoSync(boolean)}.
	 */
	@Deprecated
	public void setNoSync(boolean noSync) {
		setSafeNoSync(noSync);
	}

	/**
	 * {@return true if asynchronous flushes are used with a writable map}
	 *
	 * @see JNI#MDBX_MAPASYNC
	 */
	public boolean isMapAsync() {
		return mapAsync;
	}

	/**
	 * Sets whether asynchronous flushes are used with a writable map.
	 *
	 * @param mapAsync true to turn this on
	 * @see JNI#MDBX_MAPASYNC
	 */
	public void setMapAsync(boolean mapAsync) {
		this.mapAsync = mapAsync;
	}

	/**
	 * {@return true if transactions are not tied to the thread that started them}
	 *
	 * @deprecated Use {@link #isNoStickyThreads()} instead.
	 */
	@Deprecated
	public boolean isNoTLS() {
		return noTLS;
	}

	/**
	 * Sets whether transactions are not tied to the thread that started them.
	 *
	 * @param noTLS true to turn this on
	 * @deprecated Use {@link #setNoStickyThreads(boolean)} instead.
	 */
	@Deprecated
	public void setNoTLS(boolean noTLS) {
		this.noTLS = noTLS;
	}

	/**
	 * {@return true if transactions are not tied to the thread that started them}
	 *
	 * @see JNI#MDBX_NOSTICKYTHREADS
	 */
	public boolean isNoStickyThreads() {
		return noTLS;
	}

	/**
	 * Sets whether transactions are not tied to the thread that started them.
	 *
	 * @param noTLS true to turn this on
	 * @see JNI#MDBX_NOSTICKYTHREADS
	 */
	public void setNoStickyThreads(boolean noTLS) {
		this.noTLS = noTLS;
	}

	/**
	 * {@return true if the read-ahead of the operating system is turned off}
	 *
	 * @see JNI#MDBX_NORDAHEAD
	 */
	public boolean isNoReadAhead() {
		return noReadAhead;
	}

	/**
	 * Sets whether the read-ahead of the operating system is turned off.
	 *
	 * @param noReadAhead true to turn this on
	 * @see JNI#MDBX_NORDAHEAD
	 */
	public void setNoReadAhead(boolean noReadAhead) {
		this.noReadAhead = noReadAhead;
	}

	/**
	 * {@return true if memory is not cleared before it is written to the data file}
	 *
	 * @see JNI#MDBX_NOMEMINIT
	 */
	public boolean isNoMemInit() {
		return noMemInit;
	}

	/**
	 * Sets whether memory is not cleared before it is written to the data file.
	 *
	 * @param noMemInit true to turn this on
	 * @see JNI#MDBX_NOMEMINIT
	 */
	public void setNoMemInit(boolean noMemInit) {
		this.noMemInit = noMemInit;
	}

	/**
	 * {@return true if free pages are merged when they are reclaimed}
	 *
	 * @see JNI#MDBX_COALESCE
	 */
	public boolean isCoalesce() {
		return coalesce;
	}

	/**
	 * Sets whether free pages are merged when they are reclaimed.
	 *
	 * @param coalesce true to turn this on
	 * @see JNI#MDBX_COALESCE
	 */
	public void setCoalesce(boolean coalesce) {
		this.coalesce = coalesce;
	}

	/**
	 * {@return true if the most recently freed pages are reused first}
	 *
	 * @see JNI#MDBX_LIFORECLAIM
	 */
	public boolean isLifoReclaim() {
		return lifoReclaim;
	}

	/**
	 * Sets whether the most recently freed pages are reused first.
	 *
	 * @param lifoReclaim true to turn this on
	 * @see JNI#MDBX_LIFORECLAIM
	 */
	public void setLifoReclaim(boolean lifoReclaim) {
		this.lifoReclaim = lifoReclaim;
	}

	/**
	 * {@return true if nothing is flushed, so a system crash can destroy the database}
	 *
	 * @see JNI#MDBX_UTTERLY_NOSYNC
	 */
	public boolean isUtterlyNoSync() {
		return utterlyNoSync;
	}

	/**
	 * Sets whether nothing is flushed, so a system crash can destroy the database.
	 *
	 * @param utterlyNoSync true to turn this on
	 * @see JNI#MDBX_UTTERLY_NOSYNC
	 */
	public void setUtterlyNoSync(boolean utterlyNoSync) {
		this.utterlyNoSync = utterlyNoSync;
	}

	/**
	 * {@return true if released pages are filled with garbage, for debugging}
	 *
	 * @see JNI#MDBX_PAGEPERTURB
	 */
	public boolean isPagePerturb() {
		return pagePerturb;
	}

	/**
	 * Sets whether released pages are filled with garbage, for debugging.
	 *
	 * @param pagePerturb true to turn this on
	 * @see JNI#MDBX_PAGEPERTURB
	 */
	public void setPagePerturb(boolean pagePerturb) {
		this.pagePerturb = pagePerturb;
	}

	/**
	 * {@return true if the environment is opened for this process only}
	 *
	 * @see JNI#MDBX_EXCLUSIVE
	 */
	public boolean isExclusive() {
		return exclusive;
	}

	/**
	 * Sets whether the environment is opened for this process only.
	 *
	 * @param exclusive true to turn this on
	 * @see JNI#MDBX_EXCLUSIVE
	 */
	public void setExclusive(boolean exclusive) {
		this.exclusive = exclusive;
	}

	/**
	 * {@return true if an environment that is already open is joined with the flags it is using}
	 *
	 * @see JNI#MDBX_ACCEDE
	 */
	public boolean isAccede() {
		return accede;
	}

	/**
	 * Sets whether an environment that is already open is joined with the flags it is using.
	 *
	 * @param accede true to turn this on
	 * @see JNI#MDBX_ACCEDE
	 */
	public void setAccede(boolean accede) {
		this.accede = accede;
	}

	/**
	 * {@return true if each commit is flushed to disk, which is the default}
	 *
	 * @see JNI#MDBX_SYNC_DURABLE
	 */
	public boolean isSyncDurable() {
		return syncDurable;
	}

	/**
	 * Sets whether each commit is flushed to disk, which is the default.
	 *
	 * @param syncDurable true to turn this on
	 * @see JNI#MDBX_SYNC_DURABLE
	 */
	public void setSyncDurable(boolean syncDurable) {
		this.syncDurable = syncDurable;
	}

	/**
	 * {@return true if commits are not flushed at once, but the last steady state stays intact}
	 *
	 * @see JNI#MDBX_SAFE_NOSYNC
	 */
	public boolean isSafeNoSync() {
		return safeNoSync;
	}

	/**
	 * Sets whether commits are not flushed at once, but the last steady state stays intact.
	 *
	 * @param safeNoSync true to turn this on
	 * @see JNI#MDBX_SAFE_NOSYNC
	 */
	public void setSafeNoSync(boolean safeNoSync) {
		this.safeNoSync = safeNoSync;
	}

	/** {@return true if cursors are pooled and reused} */
	public boolean isUsePooledCursors() {
		return usePooledCursors;
	}

	/**
	 * Sets whether cursors are pooled and reused instead of opened and closed each time.
	 *
	 * @param usePooledCursors true to pool cursors
	 */
	public void setUsePooledCursors(boolean usePooledCursors) {
		this.usePooledCursors = usePooledCursors;
	}

	/** {@return the time between two searches for idle cursors to close} */
	public Duration getPooledCursorTimeBetweenEvictionRuns() {
		return pooledCursorTimeBetweenEvictionRuns;
	}

	/**
	 * Sets the time between two searches for idle cursors to close.
	 *
	 * @param pooledCursorTimeBetweenEvictionRuns the time
	 */
	public void setPooledCursorTimeBetweenEvictionRuns(Duration pooledCursorTimeBetweenEvictionRuns) {
		this.pooledCursorTimeBetweenEvictionRuns = pooledCursorTimeBetweenEvictionRuns;
	}

	/** {@return the maximum number of idle cursors the pool keeps per key} */
	public int getPooledCursorMaxIdle() {
		return pooledCursorMaxIdle;
	}

	/**
	 * Sets the maximum number of idle cursors the pool keeps per key.
	 *
	 * @param pooledCursorMaxIdle the number of cursors
	 */
	public void setPooledCursorMaxIdle(int pooledCursorMaxIdle) {
		this.pooledCursorMaxIdle = pooledCursorMaxIdle;
	}

	/** {@return the time a cursor must be idle before it can be closed} */
	public Duration getPooledCursorMinEvictableIdleTime() {
		return pooledCursorMinEvictableIdleTime;
	}

	/**
	 * Sets the time a cursor must be idle before it can be closed.
	 *
	 * @param pooledCursorMinEvictableIdleTime the idle time
	 */
	public void setPooledCursorMinEvictableIdleTime(Duration pooledCursorMinEvictableIdleTime) {
		this.pooledCursorMinEvictableIdleTime = pooledCursorMinEvictableIdleTime;
	}

	/** {@return the maximum number of seconds to wait for cursors in use when the pool closes} */
	public int getPooledCloseMaxWaitSeconds() {
		return pooledCloseMaxWaitSeconds;
	}

	/**
	 * Sets the maximum number of seconds to wait for cursors in use when the pool closes.
	 *
	 * @param pooledCloseMaxWaitSeconds the number of seconds
	 */
	public void setPooledCloseMaxWaitSeconds(int pooledCloseMaxWaitSeconds) {
		this.pooledCloseMaxWaitSeconds = pooledCloseMaxWaitSeconds;
	}

	/** {@return the runtime options to set before opening} */
	public List<EnvOption> getOptions() {
		return options;
	}

	/**
	 * Sets the runtime options to set before opening.
	 *
	 * @param options the options
	 */
	public void setOptions(List<EnvOption> options) {
		this.options = options;
	}

	/**
	 * Returns a copy of this configuration object.
	 *
	 * @return the copy
	 */
	public EnvConfig cloneConfig() {
		try {
			return (EnvConfig)super.clone();
		}
		catch (CloneNotSupportedException _) {
			return null;
		}
	}
}