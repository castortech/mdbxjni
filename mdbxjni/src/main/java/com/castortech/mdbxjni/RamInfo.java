package com.castortech.mdbxjni;

/** Size and use of the system memory. */
public class RamInfo {
	private final long pageSize;
	private final long totalPages;
	private final long availPages;

	/**
	 * Creates a result.
	 *
	 * @param pageSize the system page size in bytes
	 * @param totalPages the number of memory pages
	 * @param availPages the number of free memory pages
	 */
	public RamInfo(long pageSize, long totalPages, long availPages) {
		super();
		this.pageSize = pageSize;
		this.totalPages = totalPages;
		this.availPages = availPages;
	}

	/** {@return the system page size in bytes} */
	public long getPageSize() {
		return pageSize;
	}

	/** {@return the number of memory pages} */
	public long getTotalPages() {
		return totalPages;
	}

	/** {@return the number of free memory pages} */
	public long getAvailPages() {
		return availPages;
	}

	@SuppressWarnings("nls")
	@Override
	public String toString() {
		return "RamInfo [" +
				"pageSize=" + pageSize +
				", totalPages=" + totalPages +
				", availPages=" + availPages +
				"]";
	}
}