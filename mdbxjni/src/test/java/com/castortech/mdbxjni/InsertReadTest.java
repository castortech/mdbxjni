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

import java.util.Map;
import java.util.Map.Entry;

import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import static org.junit.Assert.assertArrayEquals;

/** Inserts and updates 3 kB values, and reads each of them back after its commit. */
@SuppressWarnings("nls")
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class InsertReadTest extends AbstractInsertTest {
	@Test
	public void H_longSequential_3kBytes_withUpdate() {
		for (String step : new String[] { "inserts", "updates" }) {
			long start = start("longSequential_3kBytes_withUpdate, " + step);
			Map<Long, byte[]> entries = Map.of();
			for (int i = 0; i < I_CNT / 2; i++) {
				int first = i * J_CNT;
				entries = putRandomValues(j -> (long)first + j);
			}
			System.out.println("Completed " + step + " in " + TimeUtils.elapsedSinceNano(start));
			entries.entrySet().forEach(entry -> assertStored(null, entry));
		}
	}

	@Test
	public void I_longSequential_3kBytes_withGet() {
		long start = start("longSequential_3kBytes_withGet");
		for (int i = 0; i < I_CNT; i++) {
			int first = i * J_CNT;
			Map<Long, byte[]> entries = putRandomValues(j -> (long)first + j);
			entries.entrySet().forEach(entry -> assertStored(null, entry));
		}
		completed(start);
	}

	@Test
	public void J_longSequential_3kBytes_withGetParallel() {
		long start = start("longSequential_3kBytes_withGetParallel");
		for (int i = 0; i < I_CNT; i++) {
			int first = i * J_CNT;
			Map<Long, byte[]> entries = putRandomValues(j -> (long)first + j);
			entries.entrySet().parallelStream().forEach(entry -> assertStored(null, entry));
		}
		completed(start);
	}

	@Test
	public void K_longSequential_3kBytes_withGetInSingleTransact() {
		long start = start("longSequential_3kBytes_withGetInSingleTransact");
		for (int i = 0; i < I_CNT; i++) {
			int first = i * J_CNT;
			Map<Long, byte[]> entries = putRandomValues(j -> (long)first + j);
			try (Transaction tx = env.createReadTransaction()) {
				entries.entrySet().forEach(entry -> assertStored(tx, entry));
			}
		}
		completed(start);
	}

	@Test
	public void L_longRandom_3kBytes_withGetInSingleTransact() {
		long start = start("longRandom_3kBytes_withGetInSingleTransact");
		for (int i = 0; i < I_CNT; i++) {
			Map<Long, byte[]> entries = putRandomValues(j -> random.nextLong());
			try (Transaction tx = env.createReadTransaction()) {
				entries.entrySet().forEach(entry -> assertStored(tx, entry));
			}
		}
		completed(start);
	}

	/** Reads in the given transaction, or in one of its own when that is null. */
	private void assertStored(Transaction tx, Entry<Long, byte[]> entry) {
		byte[] key = longToBytes(entry.getKey());
		assertArrayEquals(entry.getValue(), tx == null ? db.get(key) : db.get(tx, key));
	}
}
