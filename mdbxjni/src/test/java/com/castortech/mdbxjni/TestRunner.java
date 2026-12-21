package com.castortech.mdbxjni;

import org.junit.runner.JUnitCore;

/** Runs the insert tests for timing. See {@link AbstractInsertTest} for the options. */
public class TestRunner {
	@SuppressWarnings("nls")
	public static void main(String[] args) {
		if (System.getProperty("timing") == null) {
			System.setProperty("timing", "true");
		}
		JUnitCore.main("com.castortech.mdbxjni.InsertTest", "com.castortech.mdbxjni.InsertReadTest",
				"com.castortech.mdbxjni.InsertResizeTest");
	}
}
