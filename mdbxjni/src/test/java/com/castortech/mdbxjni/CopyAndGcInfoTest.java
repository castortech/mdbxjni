package com.castortech.mdbxjni;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * {@link Env#gcInfo(Transaction)}, the copies of a transaction's snapshot, and the copies to a stream.
 */
public class CopyAndGcInfoTest {
	static {
		Setup.setLibraryPaths();
	}

	/**
	 * A fixed size: before 0.14.4-253, a commit that grows the file hangs on Windows while another thread holds a
	 * reader (libmdbx issue 154).
	 */
	private static final long MAP_SIZE = 32L << 20;
	private static final int PAGE_SIZE = 4096;
	private static final int KEYS = 300;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Read transactions are bound to their thread, and one thread cannot overlap a read and a write. */
	private ExecutorService readerThread;
	private Env env;
	private Database db;

	@Before
	public void before() throws IOException {
		readerThread = Executors.newSingleThreadExecutor();
		env = new Env();
		env.setGeometry(MAP_SIZE, MAP_SIZE, MAP_SIZE, 0, 0, PAGE_SIZE);
		env.open(tmp.newFolder().getCanonicalPath());
		db = env.openDatabase();
	}

	@After
	public void after() {
		readerThread.shutdownNow();
		db.close();
		env.close();
	}

	private <T> T onReader(Callable<T> task) throws Exception {
		return readerThread.submit(task).get();
	}

	private static byte[] key(int i) {
		return String.format("key-%04d", i).getBytes(StandardCharsets.UTF_8); //$NON-NLS-1$
	}

	private static byte[] value(int i, int round) {
		byte[] value = new byte[1000];
		value[0] = (byte) i;
		value[1] = (byte) round;
		return value;
	}

	/** Rewrites every key, one commit per key, so each commit retires pages. */
	private void rewriteAll(int round) {
		for (int i = 0; i < KEYS; i++) {
			db.put(key(i), value(i, round));
		}
	}

	private GcInfo gcInfo() {
		try (Transaction txn = env.createReadTransaction()) {
			return env.gcInfo(txn);
		}
	}

	/** Opens a copy and checks it holds round {@code round} of the keys. */
	private static void checkCopy(File file, int round) throws IOException {
		File dir = file.getParentFile();
		if (!file.getName().equals("mdbx.dat")) { //$NON-NLS-1$
			dir = Files.createTempDirectory(file.getParentFile().toPath(), "open").toFile(); //$NON-NLS-1$
			Files.copy(file.toPath(), new File(dir, "mdbx.dat").toPath()); //$NON-NLS-1$
		}
		try (Env copy = new Env()) {
			copy.open(dir.getCanonicalPath());
			try (Database copyDb = copy.openDatabase()) {
				for (int i = 0; i < KEYS; i++) {
					assertArrayEquals("key " + i, value(i, round), copyDb.get(key(i))); //$NON-NLS-1$
				}
				assertNull(copyDb.get(key(KEYS)));
			}
		}
	}

	@Test
	public void gcInfoOfNewDatabase() {
		db.put(key(0), value(0, 0));
		GcInfo info = gcInfo();
		assertEquals(PAGE_SIZE, info.pageSize());
		assertTrue(info.pagesAllocated() > 0);
		assertTrue(info.pagesBacked() >= info.pagesAllocated());
		assertTrue(info.pagesTotal() >= info.pagesBacked());
		assertTrue(info.reclaimablePages() <= info.pagesGc());
	}

	@Test
	public void gcInfoShowsWhatAReaderHolds() throws Exception {
		rewriteAll(0);
		Transaction reader = onReader(env::createReadTransaction);
		GcInfo held;
		try {
			rewriteAll(1);
			rewriteAll(2);
			held = gcInfo();
			assertTrue("unreclaimable pages " + held, held.unreclaimablePages() > 0); //$NON-NLS-1$
			long readerSnapshot = onReader(reader::getId);
			ReaderInfo holder = env.readerList().stream().filter(r -> r.txnId() == readerSnapshot).findFirst()
					.orElseThrow();
			assertTrue("retained bytes " + holder, holder.bytesRetained() > 0); //$NON-NLS-1$
			assertTrue("lag " + holder, holder.lag() > 0); //$NON-NLS-1$
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
		GcInfo released = gcInfo();
		assertTrue("reclaimable pages " + held + " then " + released, //$NON-NLS-1$ //$NON-NLS-2$
				released.reclaimablePages() > held.reclaimablePages());
		assertTrue(released.spanHistogram().count() > 0);
		assertFalse(released.spanHistogram().ranges().isEmpty());
	}

	@Test
	public void envCopyToStream() throws Exception {
		rewriteAll(0);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		env.copy(out, JNI.MDBX_CP_DEFAULTS);
		assertTrue(out.size() > KEYS * 1000);
		File file = tmp.newFile("stream.mdbx"); //$NON-NLS-1$
		Files.write(file.toPath(), out.toByteArray());
		checkCopy(file, 0);
	}

	@Test
	public void compactingCopyToStream() throws Exception {
		rewriteAll(0);
		rewriteAll(1);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!PipeCopy.compactIsSafe(Env.versionInfo())) {
			// libmdbx issue 309: these libraries write a wrong root page and lose records.
			try {
				env.copy(out, JNI.MDBX_CP_COMPACT);
				fail("expected the compacting copy to a stream to be refused with " + Env.version()); //$NON-NLS-1$
			}
			catch (UnsupportedOperationException expected) {
				assertEquals(0, out.size());
			}
			return;
		}
		env.copy(out, JNI.MDBX_CP_COMPACT);
		File file = tmp.newFile("compact.mdbx"); //$NON-NLS-1$
		Files.write(file.toPath(), out.toByteArray());
		checkCopy(file, 1);
	}

	@Test
	public void transactionCopiesItsSnapshot() throws Exception {
		rewriteAll(0);
		Transaction reader = onReader(env::createReadTransaction);
		try {
			rewriteAll(1);
			db.put(key(KEYS), value(KEYS, 1));

			File toFile = new File(tmp.newFolder(), "mdbx.dat"); //$NON-NLS-1$
			onReader(() -> {
				reader.copy(toFile.getPath(), JNI.MDBX_CP_COMPACT); // to a file, compacting is right with any library
				return null;
			});
			checkCopy(toFile, 0);

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			onReader(() -> {
				reader.copy(out, JNI.MDBX_CP_DEFAULTS);
				return null;
			});
			File streamed = tmp.newFile("streamed.mdbx"); //$NON-NLS-1$
			Files.write(streamed.toPath(), out.toByteArray());
			checkCopy(streamed, 0);
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
	}

	@Test
	public void disposeEndsTheTransaction() throws Exception {
		rewriteAll(0);
		Transaction reader = onReader(env::createReadTransaction);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		onReader(() -> {
			reader.copy(out, JNI.MDBX_CP_DISPOSE_TXN);
			return null;
		});
		assertFalse(reader.isAllocated());
		onReader(() -> {
			reader.close(); // must not free it a second time
			return null;
		});
		File streamed = tmp.newFile("disposed.mdbx"); //$NON-NLS-1$
		Files.write(streamed.toPath(), out.toByteArray());
		checkCopy(streamed, 0);
	}

	@Test
	public void failingStreamStopsTheCopy() {
		rewriteAll(0);
		rewriteAll(1); // larger than the pipe buffer, so libmdbx is still writing when the stream fails
		OutputStream failing = new OutputStream() {
			private long written;

			@Override
			public void write(int b) throws IOException {
				write(new byte[] { (byte) b }, 0, 1);
			}

			@Override
			public void write(byte[] b, int off, int len) throws IOException {
				written += len;
				if (written > 64 * 1024) {
					throw new IOException("disk full"); //$NON-NLS-1$
				}
			}
		};
		try {
			env.copy(failing, JNI.MDBX_CP_DEFAULTS);
			fail("expected the stream's IOException"); //$NON-NLS-1$
		}
		catch (IOException e) {
			assertEquals("disk full", e.getMessage()); //$NON-NLS-1$
		}
		// The environment is still usable.
		db.put(key(KEYS), value(KEYS, 2));
		assertArrayEquals(value(KEYS, 2), db.get(key(KEYS)));
	}
}
