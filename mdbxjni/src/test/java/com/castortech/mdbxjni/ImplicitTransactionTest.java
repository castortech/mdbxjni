package com.castortech.mdbxjni;

import static com.castortech.mdbxjni.Constants.bytes;
import static com.castortech.mdbxjni.Constants.string;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Calls that run in a transaction of their own must not commit when they fail, and closing a secondary database must
 * leave its primary usable.
 */
public class ImplicitTransactionTest {
	static {
		Setup.setLibraryPaths();
	}

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final RuntimeException failure = new IllegalStateException("key creator failed");
	private boolean failing;
	private Env env;
	private Database db;
	private SecondaryDatabase index;

	@Before
	public void setUp() throws Exception {
		open(false);
	}

	@After
	public void tearDown() {
		env.close();
	}

	private void open(boolean pooledCursors) throws Exception {
		EnvConfig config = new EnvConfig();
		config.setMaxDbs(4);
		config.setUsePooledCursors(pooledCursors);
		env = new Env();
		env.open(tmp.newFolder().getCanonicalPath(), config);
		db = env.openDatabase("primary");
		index = openIndex();
	}

	private SecondaryDatabase openIndex() {
		SecondaryDbConfig config = new SecondaryDbConfig();
		config.setCreate(true);
		config.setDupSort(true);
		config.setKeyCreator((secondary, key, value) -> {
			if (failing) {
				throw failure;
			}
			return value;
		});
		return env.openSecondaryDatabase(db, "index", config);
	}

	private boolean indexed(String value) {
		try (Transaction tx = env.createReadTransaction(); SecondaryCursor cursor = index.openSecondaryCursor(tx)) {
			return cursor.get(CursorOp.SET, new DatabaseEntry(bytes(value)), new DatabaseEntry(),
					new DatabaseEntry()) == OperationStatus.SUCCESS;
		}
	}

	private void assertFails(Runnable call) {
		failing = true;
		try {
			assertSame(failure, assertThrows(IllegalStateException.class, call::run));
		}
		finally {
			failing = false;
		}
	}

	@Test
	public void failedPutIsNotSaved() {
		assertFails(() -> db.put(bytes("k"), bytes("v")));
		assertNull(db.get(bytes("k")));

		db.put(bytes("k"), bytes("v2"));
		assertEquals("v2", string(db.get(bytes("k"))));
		assertTrue(indexed("v2"));
	}

	@Test
	public void failedReplaceAndDeleteKeepTheRecord() {
		db.put(bytes("k"), bytes("v"));

		assertFails(() -> db.replace(bytes("k"), bytes("v2")));
		assertFails(() -> db.delete(bytes("k")));

		assertEquals("v", string(db.get(bytes("k"))));
		assertTrue(indexed("v"));
		assertFalse(indexed("v2"));
	}

	@Test
	public void failedCallsReleasePooledCursors() throws Exception {
		env.close();
		open(true);
		db.put(bytes("k"), bytes("v"));
		for (int i = 0; i < 200; i++) {
			assertFails(() -> db.put(bytes("k"), bytes("v2")));
			assertFails(() -> db.delete(bytes("k")));
		}
		assertEquals("v", string(db.get(bytes("k"))));
		db.put(bytes("k"), bytes("v3"));
		assertTrue(indexed("v3"));
		assertFalse(indexed("v"));
	}

	@Test
	public void rejectedDuplicateIsStillReturned() {
		db.put(bytes("k"), bytes("v"));
		assertEquals("v", string(db.put(bytes("k"), bytes("v2"), Constants.NOOVERWRITE)));
		assertEquals("v", string(db.get(bytes("k"))));
	}

	@Test
	public void failedOpenLeavesTheEnvUsable() {
		assertThrows(MDBXException.class, () -> env.openDatabase("missing", 0));
		db.put(bytes("k"), bytes("v"));
		assertEquals("v", string(db.get(bytes("k"))));
	}

	@Test
	public void primaryIsUsableAfterClosingItsSecondary() {
		db.put(bytes("k"), bytes("v"));
		index.close();
		assertTrue(db.getSecondaries().isEmpty());

		db.put(bytes("k2"), bytes("v2"));
		db.replace(bytes("k2"), bytes("v3"));
		assertEquals("v3", string(db.get(bytes("k2"))));
		assertTrue(db.delete(bytes("k2")));

		index = openIndex();
		db.put(bytes("k4"), bytes("v4"));
		assertTrue(indexed("v"));
		assertTrue(indexed("v4"));
		assertFalse("written while the index was closed", indexed("v2"));
	}

	@Test
	public void primaryIsUsableAfterDroppingItsSecondary() {
		index.drop(true);
		db.put(bytes("k"), bytes("v"));
		assertEquals("v", string(db.get(bytes("k"))));
	}
}
