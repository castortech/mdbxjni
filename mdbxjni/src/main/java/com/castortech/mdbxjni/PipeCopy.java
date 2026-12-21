package com.castortech.mdbxjni;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.util.function.LongToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Copies a database to an {@link OutputStream} through an operating-system pipe: libmdbx writes the copy into one
 * end ({@code mdbx_env_copy2fd} or {@code mdbx_txn_copy2fd}), and a daemon thread reads the other end and writes
 * to the stream.
 * <p>
 * The copy itself runs on the calling thread, because a read transaction belongs to the thread that started it.
 */
final class PipeCopy {
	private static final int BUFFER_SIZE = 1 << 20;
	private static final OsPipe PIPE = Env.IS_WINDOWS ? new WindowsPipe() : new PosixPipe();

	/** The first library verified to write a correct compacting copy to a pipe (libmdbx issue 309). */
	private static final String COMPACT_FIXED_IN = "0.14.4-253"; //$NON-NLS-1$
	private static final Pattern COMMITS_AFTER_TAG = Pattern.compile("-(\\d+)-g"); //$NON-NLS-1$

	private PipeCopy() {
	}

	/**
	 * Refuses {@code MDBX_CP_COMPACT} with a library older than {@value #COMPACT_FIXED_IN}: those write a compacting
	 * copy to a pipe with a wrong root page and report success, so records are lost.
	 *
	 * @param flags the {@code MDBX_CP_*} options of the copy
	 * @throws UnsupportedOperationException if the copy would be wrong
	 */
	static void checkFlags(int flags) {
		if ((flags & JNI.MDBX_CP_COMPACT) != 0 && !compactIsSafe(Env.versionInfo())) {
			throw new UnsupportedOperationException("libmdbx " + Env.version() //$NON-NLS-1$
					+ " writes a wrong compacting copy to a stream; it needs " + COMPACT_FIXED_IN //$NON-NLS-1$
					+ " or later. Copy to a file, or leave out MDBX_CP_COMPACT."); //$NON-NLS-1$
		}
	}

	/**
	 * @param version the library version
	 * @return whether a compacting copy to a pipe is correct with that library
	 */
	static boolean compactIsSafe(VersionInfo version) {
		long release = version.getMajor() * 1_000_000L + version.getMinor() * 1_000L + version.getPatch();
		if (release != 14_004L) {
			return release > 14_004L;
		}
		// 0.14.4 builds: the number of commits after the tag, from "v0.14.4-253-g7ef781eb"
		String describe = version.getGit_describe();
		Matcher commits = COMMITS_AFTER_TAG.matcher(String.valueOf(describe));
		return commits.find() && Integer.parseInt(commits.group(1)) >= 253;
	}

	/**
	 * Runs {@code copier} with the writing end of a new pipe, and copies everything written there to {@code out}.
	 *
	 * @param out
	 *            the destination
	 * @param copier
	 *            receives the native handle of the writing end, and returns the libmdbx result code
	 * @return the result code of {@code copier}
	 * @throws IOException
	 *             if writing to {@code out} failed; libmdbx then stops with a write error
	 */
	static int copy(OutputStream out, LongToIntFunction copier) throws IOException {
		long[] ends = PIPE.open();
		Drain drain = new Drain(ends[0], out);
		Thread drainer = Thread.ofPlatform().daemon().name("mdbx-copy-drain").start(drain); //$NON-NLS-1$
		int rc;
		try {
			rc = copier.applyAsInt(ends[1]);
		}
		finally {
			PIPE.close(ends[1]);
			joinUninterruptibly(drainer);
		}
		if (drain.failure != null) {
			throw drain.failure;
		}
		return rc;
	}

	private static void joinUninterruptibly(Thread thread) {
		boolean interrupted = false;
		while (true) {
			try {
				thread.join();
				break;
			}
			catch (InterruptedException e) {
				interrupted = true;
			}
		}
		if (interrupted) {
			Thread.currentThread().interrupt();
		}
	}

	private static final class Drain implements Runnable {
		private final long readEnd;
		private final OutputStream out;
		volatile IOException failure;

		Drain(long readEnd, OutputStream out) {
			this.readEnd = readEnd;
			this.out = out;
		}

		@Override
		public void run() {
			try (Arena arena = Arena.ofConfined()) {
				MemorySegment buffer = arena.allocate(BUFFER_SIZE);
				byte[] bytes = new byte[BUFFER_SIZE];
				int count;
				while ((count = PIPE.read(readEnd, buffer)) >= 0) {
					MemorySegment.copy(buffer, ValueLayout.JAVA_BYTE, 0, bytes, 0, count);
					out.write(bytes, 0, count);
				}
				out.flush();
			}
			catch (IOException e) {
				failure = e;
			}
			catch (RuntimeException | Error e) {
				failure = new IOException("Reading the copy from the pipe failed", e); //$NON-NLS-1$
			}
			finally {
				// Closing the reading end early makes the writer fail instead of blocking on a full pipe.
				PIPE.close(readEnd);
			}
		}
	}

	/** A pipe of the operating system, with its ends as native handles. */
	private interface OsPipe {
		/** {@return the reading end and the writing end} */
		long[] open() throws IOException;

		/** Reads into {@code buffer}; {@return the number of bytes read, or -1 at the end} */
		int read(long handle, MemorySegment buffer) throws IOException;

		void close(long handle);
	}

	private static MethodHandle downcall(SymbolLookup lookup, String name, FunctionDescriptor descriptor,
			Linker.Option... options) {
		MemorySegment symbol = lookup.find(name)
				.orElseThrow(() -> new IllegalStateException("Symbol was not found: " + name)); //$NON-NLS-1$
		return Linker.nativeLinker().downcallHandle(symbol, descriptor, options);
	}

	private static final class PosixPipe implements OsPipe {
		private static final int EINTR = 4;
		private static final StructLayout STATE = Linker.Option.captureStateLayout();
		private static final VarHandle ERRNO = STATE.varHandle(MemoryLayout.PathElement.groupElement("errno")); //$NON-NLS-1$
		private final MethodHandle pipe;
		private final MethodHandle read;
		private final MethodHandle close;

		PosixPipe() {
			SymbolLookup libc = Linker.nativeLinker().defaultLookup();
			Linker.Option errno = Linker.Option.captureCallState("errno"); //$NON-NLS-1$
			pipe = downcall(libc, "pipe", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), errno); //$NON-NLS-1$
			read = downcall(libc, "read", FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.JAVA_INT, //$NON-NLS-1$
					ValueLayout.ADDRESS, ValueLayout.JAVA_LONG), errno);
			close = downcall(libc, "close", FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT)); //$NON-NLS-1$
		}

		@Override
		public long[] open() throws IOException {
			try (Arena arena = Arena.ofConfined()) {
				MemorySegment state = arena.allocate(STATE);
				MemorySegment fds = arena.allocate(ValueLayout.JAVA_INT, 2);
				int rc = (int) pipe.invokeExact(state, fds);
				if (rc != 0) {
					throw new IOException("pipe() failed, errno " + (int) ERRNO.get(state, 0L)); //$NON-NLS-1$
				}
				return new long[] { fds.getAtIndex(ValueLayout.JAVA_INT, 0), fds.getAtIndex(ValueLayout.JAVA_INT, 1) };
			}
			catch (IOException | RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public int read(long handle, MemorySegment buffer) throws IOException {
			try (Arena arena = Arena.ofConfined()) {
				MemorySegment state = arena.allocate(STATE);
				while (true) {
					long count = (long) read.invokeExact(state, (int) handle, buffer, buffer.byteSize());
					if (count > 0) {
						return (int) count;
					}
					if (count == 0) {
						return -1;
					}
					int errno = (int) ERRNO.get(state, 0L);
					if (errno != EINTR) {
						throw new IOException("read() from the pipe failed, errno " + errno); //$NON-NLS-1$
					}
				}
			}
			catch (IOException | RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public void close(long handle) {
			try {
				int ignored = (int) close.invokeExact((int) handle);
			}
			catch (RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}
	}

	private static final class WindowsPipe implements OsPipe {
		private static final int ERROR_BROKEN_PIPE = 109;
		private static final StructLayout STATE = Linker.Option.captureStateLayout();
		private static final VarHandle LAST_ERROR = STATE
				.varHandle(MemoryLayout.PathElement.groupElement("GetLastError")); //$NON-NLS-1$
		private final MethodHandle createPipe;
		private final MethodHandle readFile;
		private final MethodHandle closeHandle;

		WindowsPipe() {
			SymbolLookup kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global()); //$NON-NLS-1$
			Linker.Option lastError = Linker.Option.captureCallState("GetLastError"); //$NON-NLS-1$
			createPipe = downcall(kernel32, "CreatePipe", FunctionDescriptor.of(ValueLayout.JAVA_INT, //$NON-NLS-1$
					ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT), lastError);
			readFile = downcall(kernel32, "ReadFile", FunctionDescriptor.of(ValueLayout.JAVA_INT, //$NON-NLS-1$
					ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
					ValueLayout.ADDRESS), lastError);
			closeHandle = downcall(kernel32, "CloseHandle", //$NON-NLS-1$
					FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
		}

		@Override
		public long[] open() throws IOException {
			try (Arena arena = Arena.ofConfined()) {
				MemorySegment state = arena.allocate(STATE);
				MemorySegment readEnd = arena.allocate(ValueLayout.ADDRESS);
				MemorySegment writeEnd = arena.allocate(ValueLayout.ADDRESS);
				int ok = (int) createPipe.invokeExact(state, readEnd, writeEnd, MemorySegment.NULL, BUFFER_SIZE);
				if (ok == 0) {
					throw new IOException("CreatePipe failed, error " + (int) LAST_ERROR.get(state, 0L)); //$NON-NLS-1$
				}
				return new long[] { readEnd.get(ValueLayout.ADDRESS, 0).address(),
						writeEnd.get(ValueLayout.ADDRESS, 0).address() };
			}
			catch (IOException | RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public int read(long handle, MemorySegment buffer) throws IOException {
			try (Arena arena = Arena.ofConfined()) {
				MemorySegment state = arena.allocate(STATE);
				MemorySegment count = arena.allocate(ValueLayout.JAVA_INT);
				while (true) {
					int ok = (int) readFile.invokeExact(state, MemorySegment.ofAddress(handle), buffer,
							(int) buffer.byteSize(), count, MemorySegment.NULL);
					if (ok == 0) {
						int error = (int) LAST_ERROR.get(state, 0L);
						if (error == ERROR_BROKEN_PIPE) {
							return -1; // the writing end was closed
						}
						throw new IOException("ReadFile from the pipe failed, error " + error); //$NON-NLS-1$
					}
					int read = count.get(ValueLayout.JAVA_INT, 0);
					if (read > 0) {
						return read;
					}
				}
			}
			catch (IOException | RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}

		@Override
		public void close(long handle) {
			try {
				int ignored = (int) closeHandle.invokeExact(MemorySegment.ofAddress(handle));
			}
			catch (RuntimeException | Error e) {
				throw e;
			}
			catch (Throwable e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
