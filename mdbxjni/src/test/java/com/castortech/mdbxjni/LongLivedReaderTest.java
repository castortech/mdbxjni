package com.castortech.mdbxjni;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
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
	private String dbPath;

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
		dbPath = tmp.newFolder().getCanonicalPath();
		env.open(dbPath);
		db = env.openDatabase();
	}

	private void abortOnReader(Transaction reader) throws Exception {
		onReader(() -> {
			reader.abort();
			return null;
		});
	}

	/**
	 * Holds a read transaction on the reader thread while writers churn, and expects {@code MAP_FULL}.
	 *
	 * @return the snapshot the reader held
	 */
	private long expectMapFullWhileReaderLags() throws Exception {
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
			abortOnReader(reader);
		}
		return snapshot;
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

	// ---------------------------------------------------------------------------------------------
	// Gaps: see plans/2026-12-20-long-lived-readers-test-gaps.md
	// ---------------------------------------------------------------------------------------------

	@Test
	public void unparkRestartsOustedReaderOnNewerSnapshot() throws Exception {
		open(null);
		db.put(new byte[] { 1 }, new byte[] { 1 });
		byte[] later = { 100 };
		Transaction reader = onReader(env::createReadTransaction);
		try {
			long before = onReader(() -> {
				long id = reader.getId();
				reader.park(false);
				return id;
			});
			churn(200);
			db.put(later, new byte[] { 2 });

			onReader(() -> {
				assertTrue(reader.isOusted());
				assertTrue("ousted, so restarted", reader.unpark(true));
				assertFalse(reader.isParked());
				assertFalse(reader.isOusted());
				assertTrue(reader.getId() > before);
				assertArrayEquals("sees data committed after parking", new byte[] { 2 }, db.get(reader, later));
				return null;
			});
		}
		finally {
			abortOnReader(reader);
		}
	}

	@Test
	public void handleSlowReadersFromEnvConfig() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		HandleSlowReaders handler = reader -> {
			calls.incrementAndGet();
			return HandleSlowReaders.Action.GIVE_UP;
		};
		EnvConfig config = new EnvConfig();
		config.setMapLower(MAP_SIZE);
		config.setMapSize(MAP_SIZE);
		config.setMapUpper(MAP_SIZE);
		config.setMapGrowth(0);
		config.setMapShrink(0);
		config.setPageSize(PAGE_SIZE);
		config.setHandleSlowReaders(handler);

		env = new Env();
		dbPath = tmp.newFolder().getCanonicalPath();
		env.open(dbPath, config);
		db = env.openDatabase();
		assertTrue(env.getHandleSlowReaders() == handler);

		expectMapFullWhileReaderLags();
		assertTrue("HSR from EnvConfig not called", calls.get() > 0);
	}

	@Test
	public void throwingHandlerCountsAsGiveUp() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		open(reader -> {
			calls.incrementAndGet();
			throw new IllegalStateException("handler failure (expected by the test)");
		});
		expectMapFullWhileReaderLags(); // the JVM survives, and the write fails like GIVE_UP
		assertTrue(calls.get() > 0);
		churn(50); // the environment is still usable
	}

	@Test
	public void nullAnswerCountsAsGiveUp() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		open(reader -> {
			calls.incrementAndGet();
			return null;
		});
		expectMapFullWhileReaderLags();
		assertTrue(calls.get() > 0);
	}

	@Test
	public void retryAfterReaderFinishesThenFinalNotification() throws Exception {
		List<Integer> retries = Collections.synchronizedList(new ArrayList<>());
		AtomicReference<Transaction> lagging = new AtomicReference<>();
		open(reader -> {
			retries.add(reader.retry());
			if (reader.isFinalNotification()) {
				return HandleSlowReaders.Action.RETRY; // ignored by libmdbx
			}
			if (reader.retry() == 0) {
				try {
					// The handler may wait for the reader; it must not call this Env itself.
					abortOnReader(lagging.get());
				}
				catch (Exception e) {
					throw new IllegalStateException(e);
				}
				return HandleSlowReaders.Action.RETRY;
			}
			return HandleSlowReaders.Action.GIVE_UP;
		});

		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		lagging.set(reader);
		try {
			churn(200); // succeeds: the handler made the reader finish, then asked libmdbx to retry
		}
		finally {
			abortOnReader(reader); // no-op if the handler already aborted it
		}

		assertTrue("retries " + retries, retries.contains(0));
		assertTrue("no closing call with a negative retry: " + retries, retries.stream().anyMatch(r -> r < 0));
	}

	@Test
	public void readerInfoFieldsAndThreadIdsAgree() throws Exception {
		AtomicReference<HandleSlowReaders.SlowReader> seen = new AtomicReference<>();
		open(reader -> {
			seen.compareAndSet(null, reader);
			return HandleSlowReaders.Action.GIVE_UP;
		});
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		try {
			long snapshot = onReader(reader::getId);
			List<ReaderInfo> readers = env.readerList();
			assertEquals(1, readers.get(0).num());
			ReaderInfo mine = readers.stream().filter(r -> r.txnId() == snapshot).findFirst().orElseThrow();
			assertTrue(mine.slot() >= 0);
			assertTrue(mine.bytesUsed() > 0);
			assertTrue("thread id " + mine.thread(), mine.thread() != 0);

			try {
				churn(200);
				fail("expected MAP_FULL");
			}
			catch (MDBXException e) {
				assertEquals(JNI.MDBX_MAP_FULL, e.getErrorCode());
			}
			HandleSlowReaders.SlowReader slow = seen.get();
			assertEquals(snapshot, slow.laggardTxnId());
			assertEquals("HSR and reader table report the same thread", mine.thread(), slow.tid());
			assertTrue(slow.retainedBytes() > 0);
		}
		finally {
			abortOnReader(reader);
		}
	}

	@Test
	public void laggardReaderErrorCode() {
		assertEquals(-30409, JNI.MDBX_LAGGARD_READER);
		assertEquals(MDBXException.Status.LAGGARD_READER,
				MDBXException.Status.fromStatusCode(JNI.MDBX_LAGGARD_READER));
	}

	@Test
	public void replacingTheHandlerCallsOnlyTheNewOne() throws Exception {
		AtomicInteger first = new AtomicInteger();
		AtomicInteger second = new AtomicInteger();
		HandleSlowReaders a = reader -> {
			first.incrementAndGet();
			return HandleSlowReaders.Action.GIVE_UP;
		};
		HandleSlowReaders b = reader -> {
			second.incrementAndGet();
			return HandleSlowReaders.Action.GIVE_UP;
		};
		open(a);
		env.setHandleSlowReaders(b);
		expectMapFullWhileReaderLags();
		assertEquals(0, first.get());
		assertTrue(second.get() > 0);

		env.setHandleSlowReaders(a); // and back again, through the same upcall stub
		int before = second.get();
		expectMapFullWhileReaderLags();
		assertTrue(first.get() > 0);
		assertEquals(before, second.get());
	}

	/**
	 * {@code READER_ABORTED} tells libmdbx the reader will never touch its transaction again, so it may only be
	 * given for a reader whose owner is stopped for good. An in-process reader cannot honour that: aborting its
	 * handle afterwards trips libmdbx's {@code ro_slot_clean} assertion in a debug build. The reader here is in a
	 * child process, which is killed afterwards without ever using its transaction.
	 */
	@Test
	public void readerAbortedAnswerReleasesTheSlot() throws Exception {
		List<HandleSlowReaders.SlowReader> seen = Collections.synchronizedList(new ArrayList<>());
		long[] child = new long[2];
		open(reader -> {
			seen.add(reader);
			return reader.pid() == child[0] ? HandleSlowReaders.Action.READER_ABORTED
					: HandleSlowReaders.Action.GIVE_UP;
		});
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Process process = startReaderProcess(child);
		try {
			assertTrue(process.isAlive());
			churn(200); // succeeds: libmdbx released the child's snapshot on our word
			assertTrue("HSR not asked about the child: " + seen, seen.stream().anyMatch(r -> r.pid() == child[0]));
			// The slot stays registered to the child's process, with no snapshot (txnId 0).
			List<ReaderInfo> after = env.readerList();
			ReaderInfo slot = after.stream().filter(r -> r.pid() == child[0]).findFirst()
					.orElseThrow(() -> new AssertionError("child slot gone: " + after));
			assertEquals("child still holds its snapshot", 0, slot.txnId());
			assertEquals(0, slot.bytesRetained());
			assertTrue("child must still be alive, so this was not a dead-process cleanup", process.isAlive());
		}
		finally {
			process.destroyForcibly();
			process.waitFor(30, TimeUnit.SECONDS);
		}
	}

	@Test
	public void failedAnswerFailsTheWrite() throws Exception {
		AtomicInteger calls = new AtomicInteger();
		open(reader -> {
			calls.incrementAndGet();
			return HandleSlowReaders.Action.FAILED;
		});
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Transaction reader = onReader(env::createReadTransaction);
		try {
			churn(200);
			fail("expected the write to fail");
		}
		catch (MDBXException e) {
			System.out.println("write error after FAILED: " + e.getErrorCode() + " " + e.getMessage());
		}
		finally {
			abortOnReader(reader);
		}
		assertTrue(calls.get() > 0);
	}

	/** Starts {@link StaleReaderChild} on {@link #dbPath} and waits until it holds a read transaction. */
	private Process startReaderProcess(long[] pidAndSnapshot) throws Exception {
		String java = Paths.get(System.getProperty("java.home"), "bin", "java").toString();
		List<String> command = new ArrayList<>(List.of(java, "--enable-native-access=ALL-UNNAMED", "-cp",
				System.getProperty("java.class.path")));
		for (String key : List.of("mdbx.lib", "library.mdbx.path", "mdbx.lib.dir")) {
			String value = System.getProperty(key);
			if (value != null) {
				command.add("-D" + key + "=" + value);
			}
		}
		command.add(StaleReaderChild.class.getName());
		command.add(dbPath);
		Process child = new ProcessBuilder(command).directory(new File(System.getProperty("user.dir")))
				.redirectErrorStream(true).start();

		ExecutorService pump = Executors.newSingleThreadExecutor();
		try {
			Future<String> ready = pump.submit(() -> {
				BufferedReader out = new BufferedReader(
						new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8));
				StringBuilder seen = new StringBuilder();
				for (String line; (line = out.readLine()) != null;) {
					if (line.startsWith(StaleReaderChild.READY)) {
						return line;
					}
					seen.append(line).append('\n');
				}
				throw new IllegalStateException("child ended before it was ready:\n" + seen);
			});
			String[] parts = ready.get(60, TimeUnit.SECONDS).split(" ");
			pidAndSnapshot[0] = Long.parseLong(parts[1]);
			pidAndSnapshot[1] = Long.parseLong(parts[2]);
			return child;
		}
		catch (Exception e) {
			child.destroyForcibly();
			throw e;
		}
		finally {
			pump.shutdown(); // the reading task ends when the child's output closes
		}
	}

	@Test
	public void deadReaderProcessIsClearedByReaderCheck() throws Exception {
		open(null);
		db.put(new byte[] { 1 }, new byte[] { 1 });
		long[] child = new long[2];
		Process process = startReaderProcess(child);
		try {
			assertEquals(process.pid(), child[0]);
			assertTrue("child reader listed", env.readerList().stream().anyMatch(r -> r.pid() == child[0]));
			assertEquals("a live reader is not stale", 0, env.readerCheck());
		}
		finally {
			process.destroyForcibly();
			process.waitFor(30, TimeUnit.SECONDS);
		}

		List<ReaderInfo> afterKill = env.readerList();
		System.out.println("reader table after kill: " + afterKill);
		assertTrue("the dead reader still holds its slot",
				afterKill.stream().anyMatch(r -> r.pid() == child[0]));
		assertTrue("readerCheck cleared nothing", env.readerCheck() >= 1);
		assertTrue("dead reader still listed", env.readerList().stream().noneMatch(r -> r.pid() == child[0]));
	}

	@Test
	public void deadReaderProcessDoesNotFillTheMap() throws Exception {
		List<HandleSlowReaders.SlowReader> seen = Collections.synchronizedList(new ArrayList<>());
		long[] child = new long[2];
		open(reader -> {
			seen.add(reader);
			boolean dead = reader.pid() == child[0]
					&& ProcessHandle.of(reader.pid()).map(p -> !p.isAlive()).orElse(true);
			return dead ? HandleSlowReaders.Action.READER_KILLED : HandleSlowReaders.Action.GIVE_UP;
		});
		db.put(new byte[] { 1 }, new byte[] { 1 });
		Process process = startReaderProcess(child);
		process.destroyForcibly();
		process.waitFor(30, TimeUnit.SECONDS);

		churn(200); // succeeds: either libmdbx finds the dead reader itself, or the handler reports it killed
		System.out.println("HSR calls for a dead reader process: " + seen);
		assertTrue("the handler was asked about a live reader: " + seen,
				seen.stream().allMatch(r -> r.pid() == child[0]));
		assertTrue("dead reader still listed", env.readerList().stream().noneMatch(r -> r.pid() == child[0]));
	}
}
