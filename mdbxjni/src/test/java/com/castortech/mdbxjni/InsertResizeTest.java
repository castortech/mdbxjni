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

import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

import static org.junit.Assert.assertEquals;

/** Values that get bigger with every commit, up to 100 kB and 800 kB. The file has to grow for them. */
@SuppressWarnings("nls")
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class InsertResizeTest extends AbstractInsertTest {
	/** Reaches the same sizes with fewer commits. */
	private static final int STEP = Math.max(1, 1000 / I_CNT);

	@Test
	public void M_longSequential_Resize() {
		long start = start("longSequential_Resize");
		for (int i = 0; i < I_CNT; i++) {
			int commit = i;
			long startCommit = System.nanoTime();
			putAndCommit(j -> longToBytes((long)commit * J_CNT + j), j -> size(commit, j));
			if (TIMING) {
				System.out.println("Completed " + i + " in " + TimeUtils.elapsedSinceNano(startCommit) + ", last Size:"
						+ size(i, J_CNT - 1));
			}
		}
		completed(start);

		long totSize = 0;
		try (Transaction tx = env.createReadTransaction()) {
			for (int i = 0; i < I_CNT; i++) {
				byte[] value = db.get(tx, longToBytes((long)i * J_CNT + J_CNT - 1));
				assertEquals(size(i, J_CNT - 1), value.length);
				totSize += value.length;
			}
		}
		System.out.println("Last values together " + totSize);
	}

	@Test
	public void N_UpdateResize() {
		byte[] key = longToBytes(200);
		long start = start("UpdateResize");
		for (int i = 0; i < I_CNT; i++) {
			int commit = i;
			putAndCommit(j -> key, j -> 32 + commit * 800 * STEP + j * 8);
		}
		completed(start);

		assertEquals(32 + (I_CNT - 1) * 800 * STEP + (J_CNT - 1) * 8, db.get(key).length);
	}

	private static int size(int commit, int record) {
		return 2 + commit * 100 * STEP + record;
	}
}
