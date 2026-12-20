package com.castortech.mdbxjni;

/**
 * Child process for {@link LongLivedReaderTest}: opens a database, starts a read transaction, reports
 * {@code READY <pid> <snapshot>} on standard output and then waits to be killed, so its reader slot goes stale.
 */
public final class StaleReaderChild {
	static final String READY = "READY"; //$NON-NLS-1$

	private StaleReaderChild() {
	}

	public static void main(String[] args) throws Exception {
		Setup.setLibraryPaths();
		Env env = new Env();
		env.open(args[0]);
		Transaction txn = env.createReadTransaction();
		System.out.println(READY + ' ' + ProcessHandle.current().pid() + ' ' + txn.getId());
		System.out.flush();
		Thread.sleep(Long.MAX_VALUE);
	}
}
