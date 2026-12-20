package com.castortech.mdbxjni;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The get-cached scenario from {@code 31-get-cached.c++}.
 * One {@link CacheEntry} is held for the one key and passed into every call.
 */
public class CacheGetTest {
	static {
		Setup.setLibraryPaths();
	}

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Env env;
	private Database db;

	@Before
	public void before() throws Exception {
		String path = tmp.newFolder().getCanonicalPath();
		env = new Env(path);
		db = env.openDatabase();
	}

	@After
	public void after() {
		db.close();
		env.close();
	}

	@Test
	public void getCachedReusesTheEntry() {
		scenario(false);
	}

	@Test
	public void getCachedParallelReusesTheEntry() {
		scenario(true);
	}

	private void scenario(boolean parallel) {
		byte[] key = bytes("key");
		db.put(key, bytes("v1"));
		CacheEntry entry = new CacheEntry();

		try (Transaction read = env.createReadTransaction()) {
			CacheLookup first = lookup(read, key, entry, parallel);
			assertEquals(CacheStatus.REFRESHED, first.getStatus());
			assertEquals("REFRESHED", first.getStatus().toString());
			assertArrayEquals(bytes("v1"), first.getValue());

			CacheLookup second = lookup(read, key, entry, parallel);
			assertEquals(CacheStatus.HIT, second.getStatus());
			assertEquals("HIT", second.getStatus().toString());
			assertArrayEquals(bytes("v1"), second.getValue());
		}

		try (Transaction write = env.createWriteTransaction()) {
			db.put(write, key, bytes("v2"));
			write.commit();
		}

		try (Transaction read = env.createReadTransaction()) {
			CacheLookup committed = lookup(read, key, entry, parallel);
			assertTrue(committed.getStatus() == CacheStatus.CONFIRMED
					|| committed.getStatus() == CacheStatus.REFRESHED);
			assertTrue("CONFIRMED".equals(committed.getStatus().toString())
					|| "REFRESHED".equals(committed.getStatus().toString()));
			assertArrayEquals(bytes("v2"), committed.getValue());
		}

		try (Transaction write = env.createWriteTransaction()) {
			db.put(write, key, bytes("v3"));
			CacheLookup dirty = lookup(write, key, entry, parallel);
			assertEquals(CacheStatus.DIRTY, dirty.getStatus());
			assertEquals("DIRTY", dirty.getStatus().toString());
			assertArrayEquals(bytes("v3"), dirty.getValue());
		}
	}

	private CacheLookup lookup(Transaction tx, byte[] key, CacheEntry entry, boolean parallel) {
		if (parallel) {
			return db.getCachedParallel(tx, key, entry);
		}
		return db.getCached(tx, key, entry);
	}

	private static byte[] bytes(String text) {
		return text.getBytes(StandardCharsets.UTF_8);
	}
}
