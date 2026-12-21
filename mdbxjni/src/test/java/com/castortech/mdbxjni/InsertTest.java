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

import java.util.UUID;

import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

/**
 * Inserts with sequential and random keys, and values that are smaller than, about as big as, and bigger than a page.
 *
 * @author <a href="http://hiramchirino.com">Hiram Chirino</a>
 */
@SuppressWarnings("nls")
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class InsertTest extends AbstractInsertTest {
	@Test
	public void A_uuidRandom_100Bytes() {
		insert("uuidRandom_100Bytes", false, i -> UuidAdapter.getBytesFromUUID(UUID.randomUUID()), 100);
	}

	@Test
	public void B_longSequential_100Bytes() {
		insert("longSequential_100Bytes", true, i -> longToBytes(i), 100);
	}

	@Test
	public void C_longRandom_100Bytes() {
		insert("longRandom_100Bytes", false, i -> longToBytes(random.nextLong()), 100);
	}

	@Test
	public void D_longSequential_4kBytes() {
		insert("longSequential_4kBytes", true, i -> longToBytes(i), 4096);
	}

	@Test
	public void E_longSequential_3kBytes() {
		insert("longSequential_3kBytes", true, i -> longToBytes(i), 3072);
	}

	@Test
	public void F_longRandom_4kBytes() {
		insert("longRandom_4kBytes", false, i -> longToBytes(random.nextLong()), 4096);
	}

	@Test
	public void F_uuidRandom_4kBytes() {
		insert("uuidRandom_4kBytes", false, i -> UuidAdapter.getBytesFromUUID(UUID.randomUUID()), 4096);
	}

	@Test
	public void G_longRandom_3kBytes() {
		insert("longRandom_3kBytes", false, i -> longToBytes(random.nextLong()), 3072);
	}
}
