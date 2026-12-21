package com.castortech.mdbxjni.ffm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.lang.foreign.GroupLayout;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.PaddingLayout;
import java.lang.foreign.SequenceLayout;
import java.lang.foreign.SymbolLookup;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.BeforeClass;
import org.junit.Test;

import com.castortech.mdbxjni.JNI;
import com.castortech.mdbxjni.Setup;
import com.castortech.mdbxjni.ffm.gen.*;

/**
 * Compares the bindings, which jextract generates on Windows, with what the C compiler of this system makes of
 * mdbx.h. {@code src/test/c/layout.c} prints the sizes, offsets and error codes to {@code layout.txt}, next to the
 * library under test. The build on GitHub always makes that file; without it those checks are skipped.
 */
@SuppressWarnings("nls")
public class NativeLayoutTest {
	private static File library;

	@BeforeClass
	public static void load() {
		Setup.setLibraryPaths();
		MdbxLibrary.load();
		library = new File(System.getProperty("mdbx.lib"));
	}

	private static Map<String, GroupLayout> structs() {
		Map<String, GroupLayout> structs = new LinkedHashMap<>();
		structs.put("MDBX_build_info", MDBX_build_info.layout());
		structs.put("MDBX_cache_entry", MDBX_cache_entry.layout());
		structs.put("MDBX_cache_result", MDBX_cache_result.layout());
		structs.put("MDBX_canary", MDBX_canary.layout());
		structs.put("MDBX_chk_histogram", MDBX_chk_histogram.layout());
		structs.put("MDBX_commit_latency", MDBX_commit_latency.layout());
		structs.put("MDBX_defrag_result", DefragLayout.LAYOUT);
		structs.put("MDBX_envinfo", MDBX_envinfo.layout());
		structs.put("MDBX_gc_info", MDBX_gc_info.layout());
		structs.put("MDBX_stat", MDBX_stat.layout());
		structs.put("MDBX_txn_info", MDBX_txn_info.layout());
		structs.put("MDBX_val", iovec.layout());
		structs.put("MDBX_version_info", MDBX_version_info.layout());
		return structs;
	}

	private static Map<String, String> javaLayouts() {
		Map<String, String> lines = new TreeMap<>();
		structs().forEach((name, layout) -> {
			lines.put(name, "size " + layout.byteSize());
			collect(name + " ", layout, 0, lines);
		});
		return lines;
	}

	private static void collect(String path, MemoryLayout layout, long offset, Map<String, String> lines) {
		if (layout instanceof GroupLayout group) {
			long position = offset;
			for (MemoryLayout member : group.memberLayouts()) {
				if (!(member instanceof PaddingLayout)) {
					String separator = path.endsWith(" ") ? "" : ".";
					collect(path + member.name().map(name -> separator + name).orElse(""), member, position, lines);
				}
				if (group instanceof java.lang.foreign.StructLayout) {
					position += member.byteSize();
				}
			}
		}
		else if (layout instanceof SequenceLayout sequence && sequence.elementLayout() instanceof GroupLayout) {
			for (long i = 0; i < sequence.elementCount(); i++) {
				collect(path + "[" + i + "]", sequence.elementLayout(), offset + i * sequence.elementLayout().byteSize(),
						lines);
			}
		}
		else {
			lines.put(path, "offset " + offset + " size " + layout.byteSize());
		}
	}

	private static Map<String, String> nativeLines(String kind) throws IOException {
		File file = new File(library.getParentFile(), "layout.txt");
		if (System.getenv("CI") == null) {
			assumeTrue("no " + file, file.isFile());
		}
		Map<String, String> lines = new TreeMap<>();
		for (String line : Files.readAllLines(file.toPath())) {
			String[] parts = line.trim().split("=");
			if (parts[0].startsWith(kind + ":")) {
				lines.put(parts[0].substring(kind.length() + 1), parts[1]);
			}
		}
		assertFalse("nothing of kind " + kind + " in " + file, lines.isEmpty());
		return lines;
	}

	private static String text(Map<String, String> lines) {
		StringBuilder text = new StringBuilder();
		lines.forEach((name, value) -> text.append(name).append(" = ").append(value).append('\n'));
		return text.toString();
	}

	@Test
	public void structsMatchTheHeader() throws IOException {
		assertEquals(text(nativeLines("struct")), text(javaLayouts()));
	}

	@Test
	public void errorCodesMatchTheHeader() throws Exception {
		Map<String, String> codes = new TreeMap<>();
		Map<String, String> expected = nativeLines("error");
		// Any use of JNI assigns the codes of this system.
		JNI.mdbx_strerror(0);
		for (String name : expected.keySet()) {
			codes.put(name, String.valueOf(JNI.class.getField(name).getInt(null)));
		}
		assertEquals(text(expected), text(codes));
	}

	@Test
	public void everyBoundFunctionIsExported() throws IOException {
		String prefix = "--include-function ";
		List<String> missing = new ArrayList<>();
		for (String line : Files.readAllLines(Path.of("../src/ffm/mdbx.includes"))) {
			if (!line.startsWith(prefix)) {
				continue;
			}
			String name = line.substring(prefix.length()).trim();
			if ((Setup.isWindows() || !isWindowsOnly(name)) && SymbolLookup.loaderLookup().find(name).isEmpty()) {
				missing.add(name);
			}
		}
		assertEquals(List.of(), missing);
	}

	/** The wide character variants and the console code page calls exist on Windows only. */
	static boolean isWindowsOnly(String function) {
		return function.endsWith("W") || function.endsWith("_ANSI2OEM");
	}

	/** Prints the struct part of layout.c, to be updated when the bindings are generated again. */
	public static void main(String[] args) {
		for (String name : javaLayouts().keySet()) {
			int space = name.indexOf(' ');
			System.out.println(space < 0 ? "\tSTRUCT(" + name + ");"
					: "\tFIELD(" + name.substring(0, space) + ", " + name.substring(space + 1) + ");");
		}
	}
}
