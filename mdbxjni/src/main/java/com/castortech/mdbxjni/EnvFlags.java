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

import static com.castortech.mdbxjni.JNI.*;

/**
 * Environment values from libmdbx
 *
 * @see JNI#MDBX_ENV_DEFAULTS
 * @author Alain Picard
 */
public class EnvFlags {
	//====================================================//
	// Environment Flags
	//====================================================//
	/**
	 * No options: durable commits and default behaviour.
	 *
	 * @see JNI#MDBX_ENV_DEFAULTS
	 */
	public static final int ENVDEFAULTS     = MDBX_ENV_DEFAULTS   ;
	/**
	 * Extra checks of the structure and content of pages.
	 *
	 * @see JNI#MDBX_VALIDATION
	 */
	public static final int VALIDATION      = MDBX_VALIDATION     ;
	/**
	 * The path names the database file itself instead of a directory.
	 *
	 * @see JNI#MDBX_NOSUBDIR
	 */
	public static final int NOSUBDIR        = MDBX_NOSUBDIR       ;
	/**
	 * Open read-only.
	 *
	 * @see JNI#MDBX_RDONLY
	 */
	public static final int RDONLY          = MDBX_RDONLY         ;
	/**
	 * Open for this process only.
	 *
	 * @see JNI#MDBX_EXCLUSIVE
	 */
	public static final int EXCLUSIVE       = MDBX_EXCLUSIVE      ;
	/**
	 * Join an environment that is already open with the flags it is using.
	 *
	 * @see JNI#MDBX_ACCEDE
	 */
	public static final int ACCEDE          = MDBX_ACCEDE         ;
	/**
	 * Write data through a writable memory map.
	 *
	 * @see JNI#MDBX_WRITEMAP
	 */
	public static final int WRITEMAP        = MDBX_WRITEMAP       ;
	/**
	 * Do not tie transactions to the thread that started them.
	 *
	 * @see JNI#MDBX_NOSTICKYTHREADS
	 */
	public static final int NOSTICKYTHREADS = MDBX_NOSTICKYTHREADS;
	/**
	 * Turn off the read-ahead of the operating system.
	 *
	 * @see JNI#MDBX_NORDAHEAD
	 */
	public static final int NORDAHEAD       = MDBX_NORDAHEAD      ;
	/**
	 * Do not clear memory before it is written to the data file.
	 *
	 * @see JNI#MDBX_NOMEMINIT
	 */
	public static final int NOMEMINIT       = MDBX_NOMEMINIT      ;
	/**
	 * Merge free pages when they are reclaimed.
	 *
	 * @see JNI#MDBX_COALESCE
	 */
	@Deprecated
	public static final int COALESCE        = MDBX_COALESCE       ;
	/**
	 * Reuse the most recently freed pages first.
	 *
	 * @see JNI#MDBX_LIFORECLAIM
	 */
	public static final int LIFORECLAIM     = MDBX_LIFORECLAIM    ;
	/**
	 * Fill released pages with garbage, for debugging.
	 *
	 * @see JNI#MDBX_PAGEPERTURB
	 */
	public static final int PAGEPERTURB     = MDBX_PAGEPERTURB    ;
	/**
	 * Flush each commit to disk. This is the default.
	 *
	 * @see JNI#MDBX_SYNC_DURABLE
	 */
	public static final int SYNCDURABLE     = MDBX_SYNC_DURABLE   ;
	/**
	 * Leave out the flush of the meta page after a commit.
	 *
	 * @see JNI#MDBX_NOMETASYNC
	 */
	public static final int NOMETASYNC      = MDBX_NOMETASYNC     ;
	/**
	 * Do not flush commits at once, but keep the last steady state intact.
	 *
	 * @see JNI#MDBX_SAFE_NOSYNC
	 */
	public static final int SAFENOSYNC      = MDBX_SAFE_NOSYNC    ;
	/**
	 * Use asynchronous flushes with a writable map.
	 *
	 * @see JNI#MDBX_MAPASYNC
	 */
	@Deprecated
	public static final int MAPASYNC        = MDBX_MAPASYNC       ;
	/**
	 * Flush nothing. A system crash can destroy the database.
	 *
	 * @see JNI#MDBX_UTTERLY_NOSYNC
	 */
	public static final int UTTERLY_NOSYNC  = MDBX_UTTERLY_NOSYNC ;
}