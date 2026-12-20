/**
 * Copyright (C) 2013, RedHat, Inc.
 *
 *    http://www.redhat.com/
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.castortech.mdbxjni;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.castortech.mdbxjni.JNI.mdbx_strerror;
import static com.castortech.mdbxjni.JNI.strlen;

/**
 * Some miscellaneous utility functions.
 *
 * @author <a href="http://hiramchirino.com">Hiram Chirino</a>
 */
@SuppressWarnings("nls")
class Util {
	private static final Logger log = LoggerFactory.getLogger(Util.class);

	public static final boolean isAndroid = isAndroid();

	private Util() { }

	/**
	 * Provide access to standard C errno functoin
	 * @return error number
	 */
	public static int errno() {
		return JNI.errno();
	}

	public static String strerror() {
		return string(JNI.strerror(errno()));
	}

	public static String string(long ptr) {
		if (ptr == 0)
			return null;
		return new String(NativeBuffer.create(ptr, strlen(ptr)).toByteArray(), Charset.defaultCharset());
	}

	public static void checkErrorCode(Env env, int rc) {
		if (rc != JNI.MDBX_SUCCESS && rc != JNI.MDBX_RESULT_TRUE) {
			String msg = string(mdbx_strerror(rc));
			if (env != null) {
				log.info("MDBX Exception. Msg:{}, Env:{}", msg, env.info().toString());
			}
			throw new MDBXException(msg, rc);
		}
	}

	public static void checkErrorCode(Env env, Transaction txn, int rc) {
		if (rc != JNI.MDBX_SUCCESS && rc != JNI.MDBX_RESULT_TRUE) {
			String msg = string(mdbx_strerror(rc));
			if (env != null) {
				log.info("MDBX Exception. Msg:{}, Env:{}", msg, env.info(txn).toString());
			}
			throw new MDBXException(msg, rc);
		}
	}

	public static void checkSize(final Env env, final Value val) {
		long size = val.getOffendingSize(env.getMaxKeySize());

		if (size >= 0) {
			String msg = format("Key size ({}) is too short or too long.", size);
			throw new MDBXException(msg, JNI.MDBX_BAD_VALSIZE);
		}
	}

	/**
	 * Shorten a key that is longer than the environment maximum and keep that prefix.
	 * A key that is absent still fails.
	 */
	public static void fitKey(final Env env, final Value key) {
		long max = env.getMaxKeySize();
		if (key.iov_base == 0 || max <= 0 || key.iov_len <= max) {
			checkSize(env, key);
			return;
		}
		byte[] full = key.toByteArray();
		log.warn("Truncating key from {} bytes to max key size {}. Key: {}", full.length, max,
				new String(full, StandardCharsets.UTF_8));
		key.iov_len = max;
	}

	public static void checkArgNotNull(Object value, String name) {
		if (value == null) {
			throw new IllegalArgumentException("The " + name + " argument cannot be null");
		}
	}

	static boolean isAndroid() {
		try {
			Class.forName("android.os.Process"); //$NON-NLS-1$
			return true;
		}
		catch (Exception ignored) {
			return false;
		}
	}

	public static String format(String format, Object... params) {
		if (format == null || params == null || params.length == 0) {
			return format;
		}
		StringBuilder out = new StringBuilder(format.length() + 16);
		int arg = 0;
		for (int i = 0; i < format.length(); i++) {
			if (arg < params.length && format.charAt(i) == '{' && i + 1 < format.length() && format.charAt(i + 1) == '}') {
				out.append(params[arg++]);
				i++;
			}
			else {
				out.append(format.charAt(i));
			}
		}
		return out.toString();
	}
}