package com.castortech.mdbxjni;

import static org.junit.Assert.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** A database that release 0.14.4-3 wrote on Windows (libmdbx v0.14.4-89) can be read and changed. */
@SuppressWarnings("nls")
public class OldDatabaseTest {
	static {
		Setup.setLibraryPaths();
	}

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void readAndWrite() throws IOException {
		Path file = tmp.getRoot().toPath().resolve("old.mdbx");
		try (InputStream in = OldDatabaseTest.class.getResourceAsStream("written-by-0.14.4-3.mdbx")) {
			Files.copy(in, file);
		}
		for (int run = 0; run < 2; run++) {  // the second time, it reads what this version wrote
			try (Env env = new Env()) {
				env.setMaxDbs(3);
				env.open(file.toString(), EnvFlags.NOSUBDIR);
				try (Database plain = env.openDatabase("plain", 0);
						Database dups = env.openDatabase("dups", Constants.DUPSORT)) {
					assertEquals(500 + run, plain.stat().ms_entries);
					assertEquals(1200 - run, dups.stat().ms_entries);
					for (int i = 0; i < 500; i++) {
						assertArrayEquals(Constants.bytes("value-" + i), plain.get(Constants.bytes(String.format("key-%04d", i))));
					}
					assertEquals(run == 0, dups.delete(Constants.bytes("key1"), Constants.bytes("value-0200")));
					plain.put(Constants.bytes("new"), Constants.bytes("value"));
				}
			}
		}
	}
}
