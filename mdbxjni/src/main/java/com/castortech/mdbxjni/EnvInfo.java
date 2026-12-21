package com.castortech.mdbxjni;

/**
 * Information about the MDBX environment.
 */
public class EnvInfo {
	private final Geo geo;
	private final long mapSize;
	private final long dxbFileSize;
	private final long dxbAllocated;
	private final long lastPgNo;
	private final long recentTxnId;
	private final long latterReaderTxnId;
	private final long selfLatterReaderTxnId;
	private final long meta0TxnId;
	private final long meta0Sign;
	private final long meta1TxnId;
	private final long meta1Sign;
	private final long meta2TxnId;
	private final long meta2Sign;
	private final long maxReaders;
	private final long numReaders;
	private final long dxbPageSize;
	private final long sysPageSize;
	private final long sysUpcBlock;
	private final long sysIoBlock;
	private final BootId bootId;
	private final long unsyncVolume;
	private final long autosyncThreshold;
	private final long sinceSyncSeconds16dot16;
	private final long autosyncPeriodSeconds16dot16;
	private final long sinceReaderCheckSeconds16dot16;
	private final long mode;
	private final PgopStat pgopStat;
	private final Point dxbId;

	EnvInfo(JNI.MDBX_envinfo rc) {
		geo = new Geo(rc.mi_geo_lower, rc.mi_geo_upper, rc.mi_geo_current, rc.mi_geo_shrink, rc.mi_geo_grow);
		mapSize = rc.mi_mapsize;
		dxbFileSize = rc.mi_dxb_fsize;
		dxbAllocated = rc.mi_dxb_fallocated;
		lastPgNo = rc.mi_last_pgno;
		recentTxnId = rc.mi_recent_txnid;
		latterReaderTxnId = rc.mi_latter_reader_txnid;
		selfLatterReaderTxnId = rc.mi_self_latter_reader_txnid;
		meta0TxnId = rc.mi_meta0_txnid;
		meta0Sign = rc.mi_meta0_sign;
		meta1TxnId = rc.mi_meta1_txnid;
		meta1Sign = rc.mi_meta1_sign;
		meta2TxnId = rc.mi_meta2_txnid;
		meta2Sign = rc.mi_meta2_sign;
		maxReaders = rc.mi_maxreaders;
		numReaders = rc.mi_numreaders;
		dxbPageSize = rc.mi_dxb_pagesize;
		sysPageSize = rc.mi_sys_pagesize;
		sysUpcBlock = rc.mi_sys_upcblk;
		sysIoBlock = rc.mi_sys_ioblk;

		Point current = new Point(rc.mi_bootid_current_x, rc.mi_bootid_current_y);
		Point meta0 = new Point(rc.mi_bootid_meta0_x, rc.mi_bootid_meta0_y);
		Point meta1 = new Point(rc.mi_bootid_meta1_x, rc.mi_bootid_meta1_y);
		Point meta2 = new Point(rc.mi_bootid_meta2_x, rc.mi_bootid_meta2_y);
		bootId = new BootId(current, meta0, meta1, meta2);
		unsyncVolume = rc.mi_unsync_volume;
		autosyncThreshold = rc.mi_autosync_threshold;
		sinceSyncSeconds16dot16 = rc.mi_since_sync_seconds16dot16;
		autosyncPeriodSeconds16dot16 = rc.mi_autosync_period_seconds16dot16;
		sinceReaderCheckSeconds16dot16 = rc.mi_since_reader_check_seconds16dot16;
		mode = rc.mi_mode;

		pgopStat =  new PgopStat(rc.mi_pgop_stat_newly, rc.mi_pgop_stat_cow, rc.mi_pgop_stat_clone,
				rc.mi_pgop_stat_split, rc.mi_pgop_stat_merge, rc.mi_pgop_stat_spill, rc.mi_pgop_stat_unspill,
				rc.mi_pgop_stat_wops, rc.mi_pgop_stat_prefault, rc.mi_pgop_stat_mincore, rc.mi_pgop_stat_msync,
				rc.mi_pgop_stat_fsync);
		dxbId = new Point(rc.mi_dxbid_x, rc.mi_dxbid_y);
	}

	/** {@return the size settings of the database file} */
	public Geo getGeo() {
		return geo;
	}

	/**
	 * {@return the size of the data memory map}
	 */
	public long getMapSize() {
		return mapSize;
	}

	/**
	 * {@return the current database file size}
	 */
	public long getDxbFileSize() {
		return dxbFileSize;
	}

	/**
	 * {@return the space allocated for the database file in the filesystem}
	 */
	public long getDxbAllocated() {
		return dxbAllocated;
	}

	/**
	 * {@return the ID of the last used page}
	 */
	public long getLastPgNo() {
		return lastPgNo;
	}

	/**
	 * {@return the ID of the last committed transaction}
	 */
	public long getLastTxnId() {
		return recentTxnId;
	}

	/** {@return the id of the last reader transaction} */
	public long getLatterReaderTxnId() {
		return latterReaderTxnId;
	}

	/** {@return the id of the last reader transaction of this process} */
	public long getSelfLatterReaderTxnId() {
		return selfLatterReaderTxnId;
	}

	/** {@return the transaction id of meta page 0} */
	public long getMeta0TxnId() {
		return meta0TxnId;
	}

	/** {@return the signature of meta page 0} */
	public long getMeta0Sign() {
		return meta0Sign;
	}

	/** {@return the transaction id of meta page 1} */
	public long getMeta1TxnId() {
		return meta1TxnId;
	}

	/** {@return the signature of meta page 1} */
	public long getMeta1Sign() {
		return meta1Sign;
	}

	/** {@return the transaction id of meta page 2} */
	public long getMeta2TxnId() {
		return meta2TxnId;
	}

	/** {@return the signature of meta page 2} */
	public long getMeta2Sign() {
		return meta2Sign;
	}

	/** {@return the database page size in bytes} */
	public long getDxbPageSize() {
		return dxbPageSize;
	}

	/** {@return the system page size in bytes} */
	public long getSysPageSize() {
		return sysPageSize;
	}

	/**
	 * {@return the system unified page-cache block size}
	 */
	public long getSysUpcBlock() {
		return sysUpcBlock;
	}

	/**
	 * {@return the filesystem I/O block size}
	 */
	public long getSysIoBlock() {
		return sysIoBlock;
	}

	/**
	 * {@return the number of reader slots in the environment}
	 */
	public long getMaxReaders() {
		return maxReaders;
	}

	/**
	 * {@return the highest number of reader slots used in the environment}
	 */
	public long getNumReaders() {
		return numReaders;
	}

	/** {@return the id of the last committed transaction} */
	public long getRecentTxnId() {
		return recentTxnId;
	}

	/** {@return the boot ids} */
	public BootId getBootId() {
		return bootId;
	}

	/** {@return the number of bytes not explicitly synchronized to disk} */
	public long getUnsyncVolume() {
		return unsyncVolume;
	}

	/** {@return the volume of unsynchronized data that triggers a flush, in bytes} */
	public long getAutosyncThreshold() {
		return autosyncThreshold;
	}

	/**
	 * {@return the time since the last commit that was not steady, in 1/65536 of a second, or 0 if it was
	 * steady}
	 */
	public long getSinceSyncSeconds16dot16() {
		return sinceSyncSeconds16dot16;
	}

	/** {@return the period after which data is flushed automatically, in 1/65536 of a second} */
	public long getAutosyncPeriodSeconds16dot16() {
		return autosyncPeriodSeconds16dot16;
	}

	/** {@return the time since the last check for stale readers, in 1/65536 of a second} */
	public long getSinceReaderCheckSeconds16dot16() {
		return sinceReaderCheckSeconds16dot16;
	}

	/** {@return the environment flags, as {@link Env#getFlags()} returns them} */
	public long getMode() {
		return mode;
	}

	/** {@return the counts of page operations} */
	public PgopStat getPgopStat() {
		return pgopStat;
	}

	/**
	 * {@return the GUID of the database file, as two 64-bit halves}
	 */
	public Point getDxbId() {
		return dxbId;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "EnvInfo [" +
				"geo=" + geo +
				", mapSize=" + mapSize +
				", dxbFileSize=" + dxbFileSize +
				", dxbAllocated=" + dxbAllocated +
				", lastPgNo=" + lastPgNo +
				", lastTxnId=" + recentTxnId +
				", latterReaderTxnId=" + latterReaderTxnId +
				", SelfLatterReaderTxnId=" + selfLatterReaderTxnId +
				", meta0TxnId=" + meta0TxnId +
				", meta0Sign=" + meta0Sign +
				", meta1TxnId=" + meta1TxnId +
				", meta1Sign=" + meta1Sign +
				", meta2TxnId=" + meta2TxnId +
				", meta2Sign=" + meta2Sign +
				", maxReaders=" + maxReaders +
				", numReaders=" + numReaders +
				", dxbPageSize=" + dxbPageSize +
				", sysPageSize=" + sysPageSize +
				", sysUpcBlock=" + sysUpcBlock +
				", sysIoBlock=" + sysIoBlock +
				", bootId=" + bootId +
				", unsyncVolume=" + unsyncVolume +
				", autosyncThreshold=" + autosyncThreshold +
				", sinceSyncSeconds16dot16=" + sinceSyncSeconds16dot16 +
				", autosyncPeriodSeconds16dot16=" + autosyncPeriodSeconds16dot16 +
				", sinceReaderCheckSeconds16dot16=" + sinceReaderCheckSeconds16dot16 +
				", mode=" + mode +
				", pgopStat=" + pgopStat +
				", dxbId=" + dxbId +
				"]";
	}

	/** Size settings of the database file, in bytes. */
	public class Geo {
		private final long lower;			/* lower limit for datafile size */
		private final long upper;			/* upper limit for datafile size */
		private final long current;		/* current datafile size */
		private final long shrink;		/* shrink treshold for datafile */
		private final long grow;			/* growth step for datafile */

		/**
		 * Creates the size settings.
		 *
		 * @param lower the lower limit
		 * @param upper the upper limit
		 * @param current the current size
		 * @param shrink the shrink threshold
		 * @param grow the growth step
		 */
		public Geo(long lower, long upper, long current, long shrink, long grow) {
			super();
			this.lower = lower;
			this.upper = upper;
			this.current = current;
			this.shrink = shrink;
			this.grow = grow;
		}

		/** {@return the lower limit} */
		public long getLower() {
			return lower;
		}

		/** {@return the upper limit} */
		public long getUpper() {
			return upper;
		}

		/** {@return the current size} */
		public long getCurrent() {
			return current;
		}

		/** {@return the shrink threshold} */
		public long getShrink() {
			return shrink;
		}

		/** {@return the growth step} */
		public long getGrow() {
			return grow;
		}

		@SuppressWarnings("nls")
		@Override
		public String toString() {
			return "{" +
					"lower=" + lower +
					", upper=" + upper +
					", current=" + current +
					", shrink=" + shrink +
					", grow=" + grow +
					'}';
		}
	}

	/** A 128-bit value as two 64-bit halves. */
	public class Point {
		private final long x;
		private final long y;

		/**
		 * Creates a value.
		 *
		 * @param x the first half
		 * @param y the second half
		 */
		public Point(long x, long y) {
			super();
			this.x = x;
			this.y = y;
		}

		/** {@return the first half} */
		public long getX() {
			return x;
		}

		/** {@return the second half} */
		public long getY() {
			return y;
		}

		@SuppressWarnings("nls")
		@Override
		public String toString() {
			return "{" +
					"x=" + x +
					", y=" + y +
					'}';
		}
	}

	/**
	 * Ids of the system boot, now and as stored in each meta page. libmdbx compares them to decide if it must
	 * roll back to the last steady sync.
	 */
	public class BootId {
		private final Point current;
		private final Point meta0;
		private final Point meta1;
		private final Point meta2;

		/**
		 * Creates the set of boot ids.
		 *
		 * @param current the id of the current boot
		 * @param meta0 the id in meta page 0
		 * @param meta1 the id in meta page 1
		 * @param meta2 the id in meta page 2
		 */
		public BootId(Point current, Point meta0, Point meta1, Point meta2) {
			super();
			this.current = current;
			this.meta0 = meta0;
			this.meta1 = meta1;
			this.meta2 = meta2;
		}

		/** {@return the id of the current boot} */
		public Point getCurrent() {
			return current;
		}

		/** {@return the id in meta page 0} */
		public Point getMeta0() {
			return meta0;
		}

		/** {@return the id in meta page 1} */
		public Point getMeta1() {
			return meta1;
		}

		/** {@return the id in meta page 2} */
		public Point getMeta2() {
			return meta2;
		}

		@SuppressWarnings("nls")
		@Override
		public String toString() {
			return "{" +
					"current=" + current +
					", meta0=" + meta0 +
					", meta1=" + meta1 +
					", meta2=" + meta2 +
					'}';
		}
	}

	/** Counts of page operations by all transactions since the database was first opened by a process. */
	public class PgopStat {
		private final long newly;
		private final long cow;
		private final long clone;
		private final long split;
		private final long merge;
		private final long spill;
		private final long unspill;
		private final long wops;
		private final long prefault;
		private final long mincore;
		private final long msync;
		private final long fsync;

		/**
		 * Creates the counts.
		 *
		 * @param newly new pages added
		 * @param cow pages copied for update
		 * @param clone dirty pages of a parent cloned for nested transactions
		 * @param split page splits
		 * @param merge page merges
		 * @param spill dirty pages spilled
		 * @param unspill pages reloaded after a spill
		 * @param wops explicit write operations to disk
		 * @param prefault prefault write operations
		 * @param mincore {@code mincore()} calls
		 * @param msync explicit msync operations
		 * @param fsync explicit fsync operations
		 */
		public PgopStat(long newly, long cow, long clone, long split, long merge, long spill, long unspill,
				long wops, long prefault, long mincore, long msync, long fsync) {
			super();
			this.newly = newly;
			this.cow = cow;
			this.clone = clone;
			this.split = split;
			this.merge = merge;
			this.spill = spill;
			this.unspill = unspill;
			this.wops = wops;
			this.prefault = prefault;
			this.mincore = mincore;
			this.msync = msync;
			this.fsync = fsync;
		}

		/** {@return the number of new pages added} */
		public long getNewly() {
			return newly;
		}

		/** {@return the number of pages copied for update} */
		public long getCow() {
			return cow;
		}

		/** {@return the number of dirty pages of a parent cloned for nested transactions} */
		public long getClone() {
			return clone;
		}

		/** {@return the number of page splits} */
		public long getSplit() {
			return split;
		}

		/** {@return the number of page merges} */
		public long getMerge() {
			return merge;
		}

		/** {@return the number of dirty pages spilled} */
		public long getSpill() {
			return spill;
		}

		/** {@return the number of pages reloaded after a spill} */
		public long getUnspill() {
			return unspill;
		}

		/** {@return the number of explicit write operations to disk} */
		public long getWops() {
			return wops;
		}

		/** {@return the number of prefault write operations} */
		public long getPrefault() {
			return prefault;
		}

		/** {@return the number of {@code mincore()} calls} */
		public long getMincore() {
			return mincore;
		}

		/** {@return the number of explicit msync operations} */
		public long getMsync() {
			return msync;
		}

		/** {@return the number of explicit fsync operations} */
		public long getFsync() {
			return fsync;
		}

		@SuppressWarnings("nls")
		@Override
		public String toString() {
			return "{" +
					"newly=" + newly +
					", cow=" + cow +
					", clone=" + clone +
					", split=" + split +
					", merge=" + merge +
					", spill=" + spill +
					", unspill=" + unspill +
					", wops=" + wops +
					", prefault=" + prefault +
					", mincore=" + mincore +
					", msync=" + msync +
					", fsync=" + fsync +
					"}";
		}
	}
}