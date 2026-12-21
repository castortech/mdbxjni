package com.castortech.mdbxjni;

import java.util.ArrayList;
import java.util.List;

import com.castortech.mdbxjni.JNI.MDBX_chk_histogram;
import com.castortech.mdbxjni.JNI.MDBX_gc_info;

/**
 * State of the garbage collector (the list of freed pages) and of the page usage, as returned by
 * {@link Env#gcInfo(Transaction)}.
 * <p>
 * The file grows when a write transaction needs pages that the GC cannot give. Comparing {@link #pagesGc()} with
 * {@link #reclaimablePages()} tells why: pages that are in the GC but not reclaimable are held by a reader of an
 * older snapshot (the readers and what each holds now are in {@link Env#readerList()}); a GC that is nearly empty
 * means real data growth; reclaimable pages whose runs ({@link #spanHistogram()}) are all shorter than a large
 * value mean fragmentation.
 *
 * @param pageSize
 *            size of a database page, in bytes
 * @param pagesTotal
 *            total number of pages, which is the upper limit set by the geometry
 * @param pagesBacked
 *            number of pages backed by the database file
 * @param pagesAllocated
 *            number of pages allocated
 * @param pagesGc
 *            number of pages in the GC, including the pages of the GC's own B-tree
 * @param reclaimablePages
 *            number of pages in the GC that can be reused now
 * @param spanHistogram
 *            lengths of the runs of adjacent reclaimable pages
 * @param pgnoDistribution
 *            distribution of the reclaimable pages over the file
 * @param maxReaderLag
 *            highest lag of the oldest reader seen by writers since the lock file was created, in transactions: a
 *            high-water mark, not the current state; older libraries leave it at zero
 * @param maxRetainedPages
 *            highest number of pages the oldest reader kept from reuse, seen by writers since the lock file was
 *            created: a high-water mark, not the current state; older libraries leave it at zero
 * @see JNI#mdbx_gc_info(long, JNI.MDBX_gc_info, long, long, long)
 */
public record GcInfo(long pageSize, long pagesTotal, long pagesBacked, long pagesAllocated, long pagesGc,
		long reclaimablePages, Histogram spanHistogram, Histogram pgnoDistribution, long maxReaderLag,
		long maxRetainedPages) {

	/**
	 * {@return the pages in the GC that cannot be reused now} They are mostly held by readers of older snapshots;
	 * the count also includes the pages of the GC's own B-tree.
	 */
	public long unreclaimablePages() {
		return Math.max(0, pagesGc - reclaimablePages);
	}

	static GcInfo of(MDBX_gc_info info, long pageSize) {
		return new GcInfo(pageSize, info.pages_total, info.pages_backed, info.pages_allocated, info.pages_gc,
				info.gc_reclaimable_pages, Histogram.of(info.gc_reclaimable_span_histogram),
				Histogram.of(info.gc_reclaimable_pgno_distribution), info.max_reader_lag, info.max_retained_pages);
	}

	/**
	 * A histogram of the GC.
	 *
	 * @param amount
	 *            sum of all values
	 * @param count
	 *            number of values
	 * @param le1Amount
	 *            sum of the values up to one
	 * @param le1Count
	 *            number of values up to one
	 * @param ranges
	 *            the ranges that hold at least one value, in order
	 */
	public record Histogram(long amount, long count, long le1Amount, long le1Count, List<Range> ranges) {

		/** Makes the list unmodifiable. */
		public Histogram {
			ranges = List.copyOf(ranges);
		}

		static Histogram of(MDBX_chk_histogram histogram) {
			List<Range> ranges = new ArrayList<>();
			if (histogram == null) {
				return new Histogram(0, 0, 0, 0, ranges);
			}
			for (int i = 0; i < histogram.range_count.length; i++) {
				if (histogram.range_count[i] != 0) {
					ranges.add(new Range(histogram.range_begin[i], histogram.range_end[i], histogram.range_amount[i],
							histogram.range_count[i]));
				}
			}
			return new Histogram(histogram.amount, histogram.count, histogram.le1_amount, histogram.le1_count,
					ranges);
		}
	}

	/**
	 * One range of a {@link Histogram}.
	 *
	 * @param begin
	 *            lower bound of the values in this range
	 * @param end
	 *            upper bound of the values in this range
	 * @param amount
	 *            sum of the values in this range
	 * @param count
	 *            number of values in this range
	 */
	public record Range(long begin, long end, long amount, long count) {
	}
}
