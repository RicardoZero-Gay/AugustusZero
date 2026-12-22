#!/usr/bin/env python3
"""Build the FCL-ready fat jar for OpenAugustus.

Layers:
  1. compiled client classes (build/classes)
  2. client resources (src/main/resources), never overwriting compiled files
  3. third-party runtime libraries from libs/augustus-runtime-deps.jar,
     minus LWJGL / jInput / JavaFX-based UI kits that FCL supplies itself
"""
import os
import sys
import zipfile

ROOT = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(ROOT, "openaugustus-main")
OUT = os.path.join(SRC, "build", "OpenAugustus-261221-fat.jar")

SKIP_PREFIXES = (
    "org/lwjgl/",
    "com/jfoenix/",
    "net/java/games/input/",
    # log4j ships in the launcher libraries (2.0-beta9, with its Log4j2Plugins.dat);
    # the copy bundled here is a newer build without that plugin cache.
    "org/apache/logging/log4j/",
)
SKIP_EXACT = {"META-INF/MANIFEST.MF"}
# Classes the bundled dependency set dropped but Minecraft 1.8.9 or its bundled
# libraries still link against. Copied from the matching upstream builds.
FILL_SOURCES = (
    ("fill/guava-33.6.0-jre.jar", ("com/google/common/",)),
    ("fill/commons-lang3-3.17.0.jar", ("org/apache/commons/lang3/",)),
    ("fill/client-1.8.9.jar", ("net/minecraft/realms/",)),
    # Dango Music (Kotlin) runtime
    ("../sigma/libs/jna-5.13.0.jar", ("com/sun/jna/",)),
    ("../dango/libs/kotlin-stdlib-2.0.21.jar", ("kotlin/", "org/jetbrains/annotations/", "org/intellij/")),
    ("../dango/libs/jlayer-1.0.1.jar", ("javazoom/",)),
    ("../dango/libs/jorbis-0.0.17.jar", ("com/jcraft/",)),
    ("../dango/libs/core-3.3.3.jar", ("com/google/zxing/",)),
    ("../dango/libs/gson-2.11.0.jar", ("com/google/gson/",)),
)
MANIFEST = (
    "Manifest-Version: 1.0\r\n"
    "Main-Class: Start\r\n"
    "Implementation-Title: OpenAugustus\r\n"
    "Implementation-Version: 261221\r\n"
    "\r\n"
)


def add_tree(zf, base, only_new, written):
    count = 0
    for path, _dirs, files in os.walk(base):
        for name in files:
            full = os.path.join(path, name)
            arc = os.path.relpath(full, base).replace(os.sep, "/")
            if arc in written and only_new:
                continue
            zf.write(full, arc)
            written.add(arc)
            count += 1
    return count


def main():
    written = set()
    with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as zf:
        zf.writestr("META-INF/MANIFEST.MF", MANIFEST)
        written.add("META-INF/MANIFEST.MF")
        n1 = add_tree(zf, os.path.join(SRC, "build", "classes"), False, written)
        n2 = add_tree(zf, os.path.join(SRC, "src", "main", "resources"), True, written)

        n3 = 0
        with zipfile.ZipFile(os.path.join(SRC, "libs", "augustus-runtime-deps.jar")) as deps:
            for info in deps.infolist():
                name = info.filename
                if not name or name.endswith("/"):
                    continue
                if name in written or name in SKIP_EXACT:
                    continue
                if any(name.startswith(p) for p in SKIP_PREFIXES):
                    continue
                with deps.open(info) as fh:
                    data = fh.read()
                zf.writestr(name, data)
                written.add(name)
                n3 += 1

        n4 = 0
        for jar_name, prefixes in FILL_SOURCES:
            path = os.path.join(ROOT, jar_name)
            if not os.path.isfile(path):
                print(f"warn: fill source missing: {jar_name}")
                continue
            with zipfile.ZipFile(path) as fill:
                for info in fill.infolist():
                    name = info.filename
                    if not name.endswith(".class") or name in written:
                        continue
                    if not name.startswith(prefixes):
                        continue
                    with fill.open(info) as fh:
                        data = fh.read()
                    zf.writestr(name, data)
                    written.add(name)
                    n4 += 1

    size = os.path.getsize(OUT)
    print(f"classes/files: {n1}  resources: {n2}  deps: {n3}  filled: {n4}  total entries: {len(written)}")
    print(f"wrote {OUT} ({size / 1048576:.1f} MiB)")


if __name__ == "__main__":
    sys.exit(main())
