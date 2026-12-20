package com.castortech.mdbxjni;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The libmdbx facilities for long-lived readers: parking, refresh, the reader table and the Handle-Slow-Readers
 * callback.
 *
 * @see <a href="https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers">MVCC
 *      and long-lived readers</a>
 */
public class LongLivedReaderTest {
	static {
		Setup.setLibraryPaths();
	}

	private static final long MAP_SIZE = 1L << 20; // fixed 1 MiB, so lagging readers fill it quickly
	private static final int PAGE_SIZE = 4096;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Read transactions are bound to their thread, and one thread cannot overlap a read and a write. */
	private ExecutorService readerThread;
	private Env env;
	private Database db;

	@Before
	public void before() {
		readerThread = Executors.newSingleThreadExecutor();
	}

	@After
	public void after() {
		readerThread.shutdownNow();
		if (db != null) {
			db.close();
		}
		if (env != null) {
			env.close();
		}
	}

	private void open(HandleSlowReaders hsr) throws IOException {
		env = new Env();
		env.setGeometry(MAP_SIZE, MAP_SIZE, MAP_SIZE, 0, 0, PAGE_SIZE);
		if (hsr != null) {
			env.setHandleSlowReaders(hsr);
		}
		env.open(tmp.newFolder().getCanonicalPath());
		db = env.openDatabase();
	}

	private <T> T onReader(Callable<T> task) throws Exception {
		return readerThread.submit(task).get();
	}

	/** Rewrites every key in its own commit, retiring pages that a lagging reader keeps from being reused. */
	private void churn(int commits) {
		byte[] value = new byte[1024];
		for (int i = 0; i < commits; i++) {
			try (Transaction tx = env.createWriteTransaction()) {
				for (int k = 0; k < 64; k++) {
					value[0] = (byte) i;
					db.put(tx, new byte[] { (byte) k }, value);
				}
				tx.commit();
			}
		}
	}

	@Test
	public void readerListAndCheck() throws Exception {
		open(null);
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		try {
			long snapshot = onReader(reader::getId);
			churn(3);

			List<ReaderInfo> readers = env.readerList();
			ReaderInfo mine = readers.stream().filter(r -> r.txnId() == snapshot).findFirst()
					.orElseThrow(() -> new AssertionError("reader not listed: " + readers));
			assertEquals(ProcessHandle.current().pid(), mine.pid());
			assertTrue("lag " + mine.lag(), mine.lag() >= 3);
			assertTrue(mine.bytesRetained() > 0);
			assertEquals(0, env.readerCheck());
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
	}

	@Test
	public void refreshMovesToLatestSnapshot() throws Exception {
		open(null);
		byte[] key = { 7 };
		Transaction reader = onReader(env::createReadTransaction);
		try {
			db.put(key, new byte[] { 1 });
			assertNull(onReader(() -> db.get(reader, key)));
			assertTrue(onReader(reader::refresh));
			assertArrayEquals(new byte[] { 1 }, onReader(() -> db.get(reader, key)));
			assertFalse(onReader(reader::refresh));
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
	}

	@Test
	public void parkAndUnpark() throws Exception {
		open(null);
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		try {
			onReader(() -> {
				assertFalse(reader.isParked());
				reader.park(false);
				assertTrue(reader.isParked());
				assertFalse(reader.isAutoUnpark());
				assertFalse("not ousted, so not restarted", reader.unpark(true));
				assertFalse(reader.isParked());

				reader.park(true);
				assertTrue(reader.isAutoUnpark());
				assertArrayEquals(new byte[] { 1 }, db.get(reader, new byte[] { 1 }));
				assertFalse(reader.isParked());
				return null;
			});
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
	}

	@Test
	public void parkedReaderIsOustedInsteadOfFillingTheMap() throws Exception {
		open(null);
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		try {
			long before = onReader(() -> {
				long id = reader.getId();
				reader.park(false);
				return id;
			});

			churn(200); // would hit MAP_FULL if the parked reader still pinned its snapshot

			onReader(() -> {
				assertTrue(reader.isOusted());
				try {
					reader.unpark(false);
					fail("expected OUSTED");
				}
				catch (MDBXException e) {
					assertEquals(JNI.MDBX_OUSTED, e.getErrorCode());
				}
				reader.renew();
				assertTrue(reader.getId() > before);
				return null;
			});
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}
	}

	@Test
	public void handleSlowReadersIsCalledForLaggingReader() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		AtomicReference<HandleSlowReaders.SlowReader> seen = new AtomicReference<>();
		open(reader -> {
			calls.incrementAndGet();
			seen.compareAndSet(null, reader);
			return HandleSlowReaders.Action.GIVE_UP;
		});

		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		long snapshot = onReader(reader::getId);
		try {
			churn(200);
			fail("expected MAP_FULL while the reader pins its snapshot");
		}
		catch (MDBXException e) {
			assertEquals(JNI.MDBX_MAP_FULL, e.getErrorCode());
		}
		finally {
			onReader(() -> {
				reader.abort();
				return null;
			});
		}

		assertTrue("HSR callback not called", calls.get() > 0);
		HandleSlowReaders.SlowReader slow = seen.get();
		assertEquals(snapshot, slow.laggardTxnId());
		assertEquals(ProcessHandle.current().pid(), slow.pid());
		assertTrue(slow.gap() > 0);

		churn(200); // the reader is gone, so pages are reused again
		assertEquals(0, env.readerCheck()); // nothing stale
		env.setHandleSlowReaders(null);
		assertNull(env.getHandleSlowReaders());
	}

	@Test
	public void threadRegistration() throws Exception {
		open(null);
		onReader(() -> {
			assertTrue(env.registerThread());
			assertFalse(env.registerThread());
			assertTrue(env.unregisterThread());
			assertFalse(env.unregisterThread());
			return null;
		});
	}
}
