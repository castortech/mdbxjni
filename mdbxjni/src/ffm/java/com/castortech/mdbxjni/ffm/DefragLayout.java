package com.castortech.mdbxjni.ffm;

import java.lang.foreign.GroupLayout;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemoryLayout.PathElement;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.ArrayList;
import java.util.List;

import com.castortech.mdbxjni.JNI.MDBX_defrag_result;

/**
 * {@code MDBX_defrag_result} as this system lays it out. The generated class is only right on Windows, where a thread
 * id has 4 bytes. It has 8 on Linux and macOS, which moves the fields after it.
 */
final class DefragLayout {
	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().contains("win");

	/** The thread id: 4 bytes on Windows, 8 elsewhere. */
	private static final ValueLayout TID = WINDOWS ? ValueLayout.JAVA_INT : ValueLayout.JAVA_LONG;

	static final GroupLayout LAYOUT = layout();

	private DefragLayout() {
	}

	private static GroupLayout layout() {
		List<MemoryLayout> members = new ArrayList<>(List.of(
				ValueLayout.JAVA_LONG.withName("pages_shrinked"),
				ValueLayout.JAVA_LONG.withName("pages_moved"),
				ValueLayout.JAVA_LONG.withName("pages_scheduled"),
				ValueLayout.JAVA_LONG.withName("pages_retained"),
				ValueLayout.JAVA_LONG.withName("pages_left"),
				ValueLayout.JAVA_LONG.withName("pages_whole"),
				ValueLayout.JAVA_LONG.withName("obstructed_pgno"),
				ValueLayout.JAVA_LONG.withName("obstructed_span"),
				ValueLayout.JAVA_LONG.withName("obstructed_txnid"),
				TID.withName("obstructor_tid"),
				ValueLayout.JAVA_INT.withName("obstructor_pid"),
				ValueLayout.JAVA_INT.withName("rough_estimation_cycle_progress_permille"),
				ValueLayout.JAVA_INT.withName("cycles"),
				ValueLayout.JAVA_INT.withName("stopping_reasons")));
		if (WINDOWS) {
			members.add(MemoryLayout.paddingLayout(4));
		}
		members.add(ValueLayout.JAVA_LONG.withName("spent_time_dot16"));
		return MemoryLayout.structLayout(members.toArray(MemoryLayout[]::new));
	}

	static void copy(MemorySegment segment, MDBX_defrag_result result) {
		result.pages_shrinked = longAt(segment, "pages_shrinked");
		result.pages_moved = longAt(segment, "pages_moved");
		result.pages_scheduled = longAt(segment, "pages_scheduled");
		result.pages_retained = longAt(segment, "pages_retained");
		result.pages_left = longAt(segment, "pages_left");
		result.pages_whole = longAt(segment, "pages_whole");
		result.obstructed_pgno = longAt(segment, "obstructed_pgno");
		result.obstructed_span = longAt(segment, "obstructed_span");
		result.obstructed_txnid = longAt(segment, "obstructed_txnid");
		result.obstructor_tid = WINDOWS ? intAt(segment, "obstructor_tid") : longAt(segment, "obstructor_tid");
		result.obstructor_pid = intAt(segment, "obstructor_pid");
		result.rough_estimation_cycle_progress_permille = intAt(segment, "rough_estimation_cycle_progress_permille");
		result.cycles = intAt(segment, "cycles");
		result.stopping_reasons = intAt(segment, "stopping_reasons");
		result.spent_time_dot16 = longAt(segment, "spent_time_dot16");
	}

	private static long longAt(MemorySegment segment, String field) {
		return segment.get(ValueLayout.JAVA_LONG, LAYOUT.byteOffset(PathElement.groupElement(field)));
	}

	private static long intAt(MemorySegment segment, String field) {
		return Integer.toUnsignedLong(
				segment.get(ValueLayout.JAVA_INT, LAYOUT.byteOffset(PathElement.groupElement(field))));
	}
}
