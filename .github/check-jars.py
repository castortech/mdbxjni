"""Checks the built jars: check-jars.py <folder with the jars> <folder with the natives>"""
import glob
import os
import re
import sys
import zipfile

jars, natives = sys.argv[1:]
LEGAL = {"META-INF/LICENSE", "META-INF/libmdbx/LICENSE", "META-INF/libmdbx/NOTICE", "META-INF/libmdbx/COPYRIGHT",
         "META-INF/wbem/LICENSE", "META-INF/wbem/NOTICE"}
WINDOWS = {"META-INF/native/windows64/mdbx.dll"}
LINUX = {"META-INF/native/linux64/libmdbx.so"}
MACOS = {"META-INF/native/osx64/libmdbx.dylib"}
# artifact: (has the Java classes, natives)
EXPECTED = {
    "mdbx-ffm": (True, set()),
    "mdbx-ffm-win64": (False, WINDOWS),
    "mdbx-ffm-linux64": (False, LINUX),
    "mdbx-ffm-osx64": (False, MACOS),
    "mdbx-ffm-all": (True, WINDOWS | LINUX | MACOS),
}

found = {}
for path in glob.glob(os.path.join(jars, "*.jar")):
    match = re.fullmatch(r"(mdbx-ffm(?:-[a-z]+(?:64)?)?)-\d[\d.]*(?:-\d+)?(?:-SNAPSHOT)?\.jar", os.path.basename(path))
    if match:
        found[match[1]] = path
errors = [f"missing jar: {name}" for name in EXPECTED.keys() - found.keys()]
for name, path in sorted(found.items()):
    classes, libraries = EXPECTED[name]
    with zipfile.ZipFile(path) as jar:
        names = set(jar.namelist())
        packed = {n for n in names if n.startswith("META-INF/native/") and not n.endswith("/")}
        if packed != libraries:
            errors.append(f"{name}: has {sorted(packed)}, expected {sorted(libraries)}")
        for library in packed & libraries:
            with open(os.path.join(natives, os.path.basename(library)), "rb") as built:
                if jar.read(library) != built.read():
                    errors.append(f"{name}: {library} is not the one that was built")
        if ("com/castortech/mdbxjni/Env.class" in names) != classes:
            errors.append(f"{name}: Java classes {'missing' if classes else 'not expected'}")
        if not LEGAL <= names:
            errors.append(f"{name}: without {sorted(LEGAL - names)}")
        print(f"{name}: {len(names)} entries, natives {sorted(os.path.basename(p) for p in packed)}")
sys.exit("\n".join(errors) or None)
