package com.castortech.mdbxjni;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.TreeSet;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Deletes and writes through cursors in a table with duplicate values. libmdbx fixed several bugs here after 0.14.4 that
 * lost or damaged data (upstream issues 301, 304 and 305), so each test compares the whole table with a copy in Java.
 */
@SuppressWarnings("nls")
public class DupCursorTest {
	static {
		Setup.setLibraryPaths();
	}

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Env env;
	private Database db;
	private final TreeMap<String, TreeSet<String>> model = new TreeMap<>();

	@Before
	public void before() throws IOException {
		env = new Env();
		env.setMaxDbs(2);
		env.open(tmp.newFolder().getCanonicalPath());
		db = env.openDatabase("dups", Constants.CREATE | Constants.DUPSORT);
	}

	@After
	public void after() {
		db.close();
		env.close();
	}

	/**
	 * After the last duplicate of a key is deleted, deleting again must not touch any other value. A key with one value is
	 * left out: deleting that value removes the key, and the cursor is then on the next key.
	 */
	@Test
	public void repeatedDeleteAfterLastDuplicate() {
		for (int dups : new int[] { 2, 5, 400 }) {
			fill(3, dups);
			try (Transaction tx = env.createWriteTransaction()) {
				try (Cursor cursor = db.openCursor(tx)) {
					cursor.get(CursorOp.SET_KEY, Constants.bytes(key(1)));
					assertNotNull(cursor.get(CursorOp.LAST_DUP));
					cursor.delete();
					model.get(key(1)).remove(value(dups - 1));
					for (int i = 0; i < 3; i++) {
						tryDelete(cursor);
					}
				}
				check(tx, "dups " + dups);
				tx.commit();
			}
			checkCommitted("dups " + dups);
		}
	}

	/** A delete after a search that found nothing must not delete anything. */
	@Test
	public void deleteAfterFailedSearch() {
		for (int dups : new int[] { 2, 5, 400 }) {
			for (CursorOp op : new CursorOp[] { CursorOp.GET_BOTH, CursorOp.GET_BOTH_RANGE }) {
				fill(3, dups);
				try (Transaction tx = env.createWriteTransaction()) {
					try (Cursor cursor = db.openCursor(tx)) {
						assertNull(cursor.get(op, Constants.bytes(key(1)), Constants.bytes("zzz")));
						tryDelete(cursor);
						tryDelete(cursor);
					}
					check(tx, op + " dups " + dups);
					tx.commit();
				}
				checkCommitted(op + " dups " + dups);
			}
		}
	}

	/** A value is added to the key that a cursor is on, and then that cursor deletes the value it is on. */
	@Test
	public void deleteAfterPutToSameKey() {
		for (int dups : new int[] { 5, 400 }) {
			fill(3, dups);
			Random random = new Random(dups);
			try (Transaction tx = env.createWriteTransaction()) {
				for (int i = 0; i < 1000; i++) {
					String key = key(random.nextInt(3));
					String from = value(random.nextInt(700));
					String added = value(random.nextInt(700));
					try (Cursor cursor = db.openCursor(tx)) {
						Entry entry = cursor.get(CursorOp.GET_BOTH_RANGE, Constants.bytes(key), Constants.bytes(from));
						if (entry != null) {
							db.put(tx, Constants.bytes(key), Constants.bytes(added));
							model.get(key).add(added);
							cursor.delete();
							model.get(key).remove(Constants.string(entry.getValue()));
						}
					}
				}
				check(tx, "dups " + dups);
				tx.commit();
			}
			checkCommitted("dups " + dups);
		}
	}

	/** Two cursors work on the same few keys in a random order; each delete must remove only the value it is on. */
	@Test
	public void twoCursorsAgainstModel() {
		for (int seed = 0; seed < 60; seed++) {
			Random random = new Random(seed);
			fill(1 + random.nextInt(4), 1 + random.nextInt(seed % 3 == 0 ? 600 : 12));
			for (int round = 0; round < 3; round++) {
				String what = "seed " + seed + " round " + round;
				try (Transaction tx = env.createWriteTransaction()) {
					try (Cursor first = db.openCursor(tx); Cursor second = db.openCursor(tx)) {
						Cursor[] cursors = { first, second };
						for (int step = 0; step < 150; step++) {
							step(cursors[random.nextInt(2)], random);
						}
					}
					check(tx, what);
					tx.commit();
				}
				checkCommitted(what);
			}
		}
	}

	private void step(Cursor cursor, Random random) {
		String key = key(random.nextInt(4));
		String value = value(random.nextInt(700));
		switch (random.nextInt(6)) {
			case 0:
			case 1:
				cursor.put(Constants.bytes(key), Constants.bytes(value), 0);
				model.computeIfAbsent(key, k -> new TreeSet<>()).add(value);
				break;
			case 2:
				cursor.get(CursorOp.GET_BOTH_RANGE, Constants.bytes(key), Constants.bytes(value));
				break;
			case 3:
				move(cursor, random.nextBoolean() ? CursorOp.NEXT : CursorOp.PREV);
				break;
			default:
				// The entry that the cursor is on is the only one that may go.
				Entry entry = move(cursor, CursorOp.GET_CURRENT);
				if (entry != null && tryDelete(cursor)) {
					String k = Constants.string(entry.getKey());
					assertTrue("cursor on a value that is not there", model.containsKey(k)
							&& model.get(k).remove(Constants.string(entry.getValue())));
				}
		}
	}

	private static Entry move(Cursor cursor, CursorOp op) {
		try {
			return cursor.get(op);
		}
		catch (MDBXException notPositioned) {
			return null;
		}
	}

	/** Deletes where there may be nothing to delete: libmdbx may refuse that or do nothing. */
	private static boolean tryDelete(Cursor cursor) {
		try {
			cursor.delete();
			return true;
		}
		catch (MDBXException refused) {
			// Allowed, as long as the data stays the same.
			return false;
		}
	}

	private void fill(int keys, int dups) {
		model.clear();
		try (Transaction tx = env.createWriteTransaction()) {
			db.drop(tx, false);
			for (int k = 0; k < keys; k++) {
				TreeSet<String> values = new TreeSet<>();
				for (int d = 0; d < dups; d++) {
					values.add(value(d));
					db.put(tx, Constants.bytes(key(k)), Constants.bytes(value(d)));
				}
				model.put(key(k), values);
			}
			tx.commit();
		}
	}

	private void checkCommitted(String what) {
		try (Transaction tx = env.createReadTransaction()) {
			check(tx, what + " after commit");
		}
	}

	private void check(Transaction tx, String what) {
		List<String> expected = new ArrayList<>();
		for (Map.Entry<String, TreeSet<String>> entry : model.entrySet()) {
			for (String value : entry.getValue()) {
				expected.add(entry.getKey() + "=" + value);
			}
		}
		List<String> found = new ArrayList<>();
		try (Cursor cursor = db.openCursor(tx)) {
			for (Entry e = cursor.get(CursorOp.FIRST); e != null; e = cursor.get(CursorOp.NEXT)) {
				found.add(Constants.string(e.getKey()) + "=" + Constants.string(e.getValue()));
			}
		}
		assertEquals(what, expected, found);
		assertEquals(what, expected.size(), db.stat(tx).ms_entries);
	}

	private static String key(int k) {
		return "key" + k;
	}

	private static String value(int v) {
		return String.format("value-%04d", v);
	}
}
