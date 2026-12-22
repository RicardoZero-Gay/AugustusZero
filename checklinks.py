#!/usr/bin/env python3
"""Static link check for the OpenAugustus fat jar.

Reads every CONSTANT_Class entry in every bundled class file, then reports the
referenced classes that are absent from the jar, the JDK and the libraries the
launcher provides. Those gaps are what the bundled dependency set dropped but
Minecraft 1.8.9 still links against at runtime.
"""
import collections
import struct
import sys
import zipfile

JAR = sys.argv[1] if len(sys.argv) > 1 else "openaugustus-main/build/OpenAugustus-261221-fat.jar"

JDK_PREFIXES = (
    "java/", "javax/", "jdk/", "sun/", "com/sun/", "org/w3c/", "org/xml/",
    "org/ietf/", "org/omg/", "org/jcp/",
)
PROVIDED_PREFIXES = (
    "org/lwjgl/", "net/java/games/input/", "org/apache/logging/log4j/",
    "tv/twitch/",
)


def class_refs(data):
    """Class names referenced by CONSTANT_Class entries in one class file."""
    refs = set()
    if len(data) < 10 or data[:4] != b"\xca\xfe\xba\xbe":
        return refs
    count = struct.unpack(">H", data[8:10])[0]
    pos = 10
    i = 1
    utf8 = {}
    class_idx = []
    while i < count and pos < len(data):
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack(">H", data[pos:pos + 2])[0]
            utf8[i] = data[pos + 2:pos + 2 + length]
            pos += 2 + length
        elif tag == 7:
            class_idx.append(struct.unpack(">H", data[pos:pos + 2])[0])
            pos += 2
        elif tag in (8, 16, 19, 20):
            pos += 2
        elif tag == 15:
            pos += 3
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18):
            pos += 4
        elif tag in (5, 6):
            pos += 8
            i += 1
        else:
            break
        i += 1
    for idx in class_idx:
        raw = utf8.get(idx)
        if raw is not None:
            name = raw.decode("utf-8", "replace")
            if name.startswith("["):
                name = name.lstrip("[")
                while name[:1] in ("L", "["):
                    name = name[1:]
                name = name.rstrip(";")
            if "/" in name:
                refs.add(name)
    return refs


def main():
    with zipfile.ZipFile(JAR) as z:
        names = z.namelist()
        present = {n[:-6] for n in names if n.endswith(".class")}
        refs = collections.Counter()
        where = {}
        for n in names:
            if not n.endswith(".class"):
                continue
            for ref in class_refs(z.read(n)):
                if ref in present:
                    continue
                if ref.startswith(JDK_PREFIXES) or ref.startswith(PROVIDED_PREFIXES):
                    continue
                refs[ref] += 1
                where.setdefault(ref, n)

    print(f"classes in jar: {len(present)}")
    print(f"missing referenced classes: {len(refs)}")
    bypkg = collections.Counter("/".join(r.split("/")[:2]) for r in refs)
    for pkg, cnt in bypkg.most_common(25):
        print(f"  {cnt:5d}  {pkg}")
    print("--- sample")
    for ref, cnt in refs.most_common(30):
        print(f"  {ref}  (referenced by {where[ref]})")
    with open("openaugustus-main/build/missing_classes.txt", "w") as fh:
        for ref in sorted(refs):
            fh.write(ref + "\n")
    print("wrote openaugustus-main/build/missing_classes.txt")


if __name__ == "__main__":
    main()
