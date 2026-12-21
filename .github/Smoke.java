import com.castortech.mdbxjni.Database;
import com.castortech.mdbxjni.Env;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/** Uses the all-in-one jar the way an application does: the library must come out of the jar by itself. */
public class Smoke {
	public static void main(String[] args) throws Exception {
		File folder = Files.createTempDirectory("mdbx-smoke").toFile();
		try (Env env = new Env()) {
			env.open(folder.getPath());
			try (Database db = env.openDatabase()) {
				db.put("key".getBytes(), "value".getBytes());
				if (!Arrays.equals("value".getBytes(), db.get("key".getBytes()))) {
					throw new AssertionError("the value was not read back");
				}
			}
		}
		System.out.println("OK: libmdbx " + Env.version() + " on " + System.getProperty("os.name") + " "
				+ System.getProperty("os.arch"));
	}
}
