/**
 * Copyright (C) 2013, RedHat, Inc.
 *
 *		http://www.redhat.com/
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *		http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castortech.mdbxjni;

import com.google.common.primitives.UnsignedBytes;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.function.IntUnaryOperator;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

/**
 * What the insert tests share. Each test makes {@code I_CNT} durable commits of {@code J_CNT} records.
 * <p>
 * By default they are short. For timing, run {@link TestRunner}, or add {@code -Dtiming=true}: that makes 1000 commits per
 * test, in a map that starts at 2 GB, after a warm-up. {@code -Dcnt.i}, {@code -Dcnt.j} and {@code -Dpg.size} change the
 * number of commits, the records in each, and the page size.
 */
@SuppressWarnings("nls")
public abstract class AbstractInsertTest {
	private static final long MB = 1024L * 1024;

	static final boolean TIMING = Boolean.getBoolean("timing");
	static final int I_CNT = Integer.getInteger("cnt.i", TIMING ? 1000 : 200);
	static final int J_CNT = Integer.getInteger("cnt.j", 100);
	private static final long PAGE_SIZE = Long.getLong("pg.size", -1);

	static {
		Setup.setLibraryPaths();
	}

	Env env;
	Database db;
	final Random random = new Random();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Before
	public void before() throws Exception {
		String path = tmp.newFolder().getCanonicalPath();
		System.out.println("Using path:" + path);

		EnvConfig envConfig = new EnvConfig();
		envConfig.setLifoReclaim(true);
		// Start small in the short run, so that the file still has to grow many times.
		envConfig.setMapSize(TIMING ? 2000 * MB : 16 * MB);
		envConfig.setMapGrowth(TIMING ? 1000 * MB : 16 * MB);
		// The default limit depends on the RAM of the machine; longSequential_Resize writes 5gb when timing.
		envConfig.setMapUpper(16 * 1024 * MB);
		envConfig.setPageSize(PAGE_SIZE);

		env = new Env();
		env.setMaxDbs(2);
		Env.pushMemoryPool(1024 * 512);
		env.open(path, envConfig);
		db = env.openDatabase("primary", UnsignedBytes.lexicographicalComparator(), null);

		if (TIMING) {
			for (int i = 0; i < I_CNT; i++) {
				int commit = i;
				putAndCommit(j -> longToBytes((long)commit * J_CNT + j), j -> 100);
			}
		}
	}

	@After
	public void after() {
		db.close();
		Env.popMemoryPool();
		env.close();
	}

	/** Puts records with zeros as value, and checks afterwards that they are all there. */
	void insert(String name, boolean sequential, IntFunction<byte[]> keys, int size) {
		long before = entries();
		long start = start(name);
		for (int i = 0; i < I_CNT; i++) {
			int first = i * J_CNT;
			putAndCommit(j -> keys.apply(first + j), j -> size);
		}
		completed(start);

		// Sequential keys overwrite those of the warm-up.
		long count = (long)I_CNT * J_CNT;
		assertEquals(sequential ? Math.max(before, count) : before + count, entries());
	}

	void putAndCommit(IntFunction<byte[]> keys, IntUnaryOperator sizes) {
		try (Transaction tx = env.createWriteTransaction()) {
			for (int j = 0; j < J_CNT; j++) {
				db.put(tx, keys.apply(j), new byte[sizes.applyAsInt(j)]);
			}
			tx.commit();
		}
	}

	/** Puts and commits records with random values, and returns them. */
	Map<Long, byte[]> putRandomValues(IntFunction<Long> keys) {
		Map<Long, byte[]> entries = new HashMap<>();
		try (Transaction tx = env.createWriteTransaction()) {
			for (int j = 0; j < J_CNT; j++) {
				long l = keys.apply(j);
				byte[] b = new byte[3072];
				random.nextBytes(b);
				db.put(tx, longToBytes(l), b);
				entries.put(l, b);
			}
			tx.commit();
		}
		return entries;
	}

	long entries() {
		try (Transaction tx = env.createReadTransaction()) {
			return db.stat(tx).ms_entries;
		}
	}

	static long start(String name) {
		System.out.println("Starting " + name);
		return System.nanoTime();
	}

	static void completed(long start) {
		System.out.println("Completed " + I_CNT + " in " + TimeUtils.elapsedSinceNano(start));
	}

	static byte[] longToBytes(long x) {
		return ByteBuffer.allocate(Long.BYTES).putLong(x).array();
	}
}
