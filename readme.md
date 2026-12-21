# MDBX FFM

MDBX FFM is a Java interface to [libmdbx](https://libmdbx.dqdkfa.ru/), a fast, compact, embedded key-value
database with ACID transactions. Keys and values are byte arrays, and keys are kept in order.

It calls libmdbx through Java's Foreign Function and Memory API (FFM). There is no JNI code and no C glue library to
build: the jars contain Java classes and the unmodified libmdbx shared library.

## Requirements

- Java 25 or later.
- Windows on x86-64, Linux on x86-64 with glibc 2.28 or later (RHEL 8, Debian 10, Ubuntu 20.04), or macOS 13 or later on
  Intel or Apple silicon. Release `0.14.4-2` had no macOS library, and its Linux library needed glibc 2.38.
- `--enable-native-access=ALL-UNNAMED` on the `java` command line. Java warns when it is missing, and a future Java
  release will refuse the native calls without it.

## Getting it

From Maven Central:

```xml
<dependency>
  <groupId>com.castortech.mdbx</groupId>
  <artifactId>mdbx-ffm-all</artifactId>
  <version>0.14.4-3</version>
</dependency>
```

| Artifact | Contents |
|---|---|
| `mdbx-ffm-all` | The Java classes and the native libraries for all platforms. The simplest choice. |
| `mdbx-ffm` | The Java classes only. |
| `mdbx-ffm-win64` | `mdbx.dll`, and depends on `mdbx-ffm`. |
| `mdbx-ffm-linux64` | `libmdbx.so`, and depends on `mdbx-ffm`. |
| `mdbx-ffm-osx64` | `libmdbx.dylib`, and depends on `mdbx-ffm`. |

The version is the libmdbx version followed by the release number of this project. The jars are also OSGi bundles, and
are attached to the [GitHub releases](https://github.com/castortech/mdbxjni/releases).

The native library is unpacked from the jar to a temporary directory when it is first used. To use your own build of
libmdbx instead, set `-Dmdbx.lib=<path to the library file>` or `-Dmdbx.lib.dir=<its directory>`.

### Coming from mdbxjni

This project used to be called mdbxjni and used JNI. The Java packages are still `com.castortech.mdbxjni`, so existing
code keeps its imports. What changes is the Maven coordinates (`com.castortech.mdbxjni:mdbxjni*` became
`com.castortech.mdbx:mdbx-ffm*`), the minimum Java version, and the `--enable-native-access` option.

## Using it

The examples use these imports:

```java
import com.castortech.mdbxjni.*;
import static com.castortech.mdbxjni.Constants.*;
```

`bytes()` and `string()` come from `Constants` and convert between `String` and UTF-8 bytes.

### Opening a database

An `Env` is one database file, and can hold several named databases. The default limit is one; raise it with
`setMaxDbs` before opening the environment.

```java
try (Env env = new Env()) {
  env.setMaxDbs(4);
  env.open("mydb");

  try (Database db = env.openDatabase("cities")) {
    db.put(bytes("Tampa"), bytes("rocks"));
    String value = string(db.get(bytes("Tampa")));
    System.out.println(value);
    db.delete(bytes("Tampa"));
  }
}
```

`get` returns `null` when the key is not there. Each of these calls runs in a transaction of its own.

Use an `EnvConfig` to set the size limits and other options:

```java
EnvConfig config = new EnvConfig();
config.setMaxDbs(4);
config.setMapUpper(10L * 1024 * 1024 * 1024); // may grow to 10 GB

try (Env env = new Env()) {
  env.open("mydb", config);
}
```

Open an environment once per process and share it between threads.

### Transactions

All the changes in a write transaction are applied together, or not at all. Closing a transaction that was not
committed aborts it.

```java
try (Transaction tx = env.createWriteTransaction()) {
  db.delete(tx, bytes("Denver"));
  db.put(tx, bytes("Tampa"), bytes("green"));
  db.put(tx, bytes("London"), bytes("red"));
  tx.commit();
}
```

There is one write transaction at a time per environment; others wait for it. Begin and end it on the same thread.

A read transaction sees one consistent snapshot, whatever is written meanwhile, and does not block writers:

```java
try (Transaction tx = env.createReadTransaction()) {
  String tampa = string(db.get(tx, bytes("Tampa")));
  String london = string(db.get(tx, bytes("London")));
  System.out.println(tampa + " " + london);
}
```

### Iterating

```java
try (Transaction tx = env.createReadTransaction();
    Cursor cursor = db.openCursor(tx)) {
  for (Entry entry = cursor.get(FIRST); entry != null; entry = cursor.get(NEXT)) {
    System.out.println(string(entry.getKey()) + " = " + string(entry.getValue()));
  }
}
```

### Secondary databases

A secondary database is an index that is kept up to date when the primary one is written through this API. Its keys come
from your `SecondaryKeyCreator`.

```java
SecondaryDbConfig byColor = new SecondaryDbConfig();
byColor.setCreate(true);
byColor.setDupSort(true); // several cities can have the same color
byColor.setKeyCreator((secondary, key, value) -> value);

SecondaryDatabase colors = env.openSecondaryDatabase(db, "cities-by-color", byColor);
db.put(bytes("Paris"), bytes("blue"));

try (Transaction tx = env.createReadTransaction();
    SecondaryCursor cursor = colors.openSecondaryCursor(tx)) {
  DatabaseEntry color = new DatabaseEntry(bytes("blue"));
  DatabaseEntry city = new DatabaseEntry();
  DatabaseEntry value = new DatabaseEntry();
  if (cursor.get(CursorOp.SET, color, city, value) == OperationStatus.SUCCESS) {
    System.out.println(string(city.getData()));
  }
}
```

Keep the secondary database open for as long as you write to the primary one: records written while it is closed are
missing from it when you open it again.

### Long-lived readers

libmdbx cannot reuse the space of any version newer than the oldest one still being read, so a read transaction that
stays open makes the file grow while others write. See
[the libmdbx documentation](https://libmdbx.dqdkfa.ru/docs/en/overview/restrictions.html#mvcc-and-long-lived-readers).

Move a read transaction to the latest data:

```java
try (Transaction tx = env.createReadTransaction()) {
  // ... read ...
  tx.refresh();
  // ... read newer data ...
}
```

Or park it while it is idle. A writer that needs the space may then take its snapshot away:

```java
try (Transaction tx = env.createReadTransaction()) {
  tx.park(false);
  // ... idle ...
  boolean restarted = tx.unpark(true); // true: the snapshot was taken, and tx now reads a newer one
  System.out.println(restarted);
}
```

To find the readers that hold space back, and to decide what happens when they fill the database:

```java
for (ReaderInfo reader : env.readerList()) {
  System.out.println("pid " + reader.pid() + " is " + reader.lag() + " transactions behind");
}
env.readerCheck(); // clears the readers of processes that died

env.setHandleSlowReaders(reader -> {
  System.err.println("Reader in process " + reader.pid() + " retains " + reader.retainedBytes() + " bytes");
  return HandleSlowReaders.Action.GIVE_UP; // the write fails; RETRY tries again
});
```

### Memory pool

Calls need short-lived native memory for their keys and values. A pool, kept per thread, makes that cheaper in a loop:

```java
Env.pushMemoryPool(1024 * 512);
try {
  for (int i = 0; i < 1000; i++) {
    db.put(bytes("city-" + i), bytes("red"));
  }
}
finally {
  Env.popMemoryPool();
}
```

### Errors

A failed libmdbx call throws `MDBXException`, which has the libmdbx error code.

## Building

Building needs JDK 25 and Maven. The Java build does not compile libmdbx. By default it takes the native libraries from a
libmdbx checkout next to this one (`../libmdbx`), `bin/Release/mdbx.dll` for Windows and `libmdbx.so` for Linux.

```shell
mvn clean install                                   # the Java classes, with the tests
mvn clean install -DskipTests -P win64              # the jar with the Windows library too
```

The libraries that we release are built by the [natives workflow](.github/workflows/natives.yml) on GitHub, for each
push, from the libmdbx commit in [`.github/libmdbx.env`](.github/libmdbx.env). To use them, or to build the all-in-one
jar, which needs the libraries of all systems, download them first:

```shell
gh run download <run> --pattern 'native-*' --dir native
mv native/*/*mdbx.* native
mvn clean install "-Dmdbx.lib.dir=$PWD/native" "-Dmdbx.native.dir=$PWD/native" -P win64,linux64,osx64,all
```

## License

This project is licensed under the [Apache License, Version 2.0](https://www.apache.org/licenses/LICENSE-2.0.html), and
so is the libmdbx library included in the binary jars. Its `LICENSE`, `NOTICE` and `COPYRIGHT` files are in each jar
under `META-INF/libmdbx`.

The classes `UnsignedInt8`, `UnsignedInt16`, `UnsignedInt32` and `UnsignedInt64` come from Sun's WBEM Services. Their
source code is available under the Sun Industry Standards Source License 1.2, which is in each jar under
`META-INF/wbem`.
