#!/data/data/com.androidharness.app/files/linux/bin/bash
# Build OpenAugustus (Augustus b4.23.3 reconstructed source, Minecraft 1.8.9) with plain javac,
# plus the embedded Dango Music module (Kotlin).
#
# Dango's Java and Kotlin reference each other (EventManager.java logs through DangoLogger.kt),
# so kotlinc gets the Java sources on its source path and resolves both in one pass. javac then
# only has to compile the vanilla/Augustus tree.
set -o pipefail
ROOT="$(cd "$(dirname "$0")/openaugustus-main" && pwd)"
OA="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT" || exit 1

CP="libs/augustus-runtime-deps.jar"
for j in "$ROOT"/../libs/*.jar; do case "$j" in *javafx*) ;; *) CP="$CP:$j";; esac; done
MC_LIB=/storage/emulated/0/FCL/.minecraft/libraries
CP="$MC_LIB/org/apache/logging/log4j/log4j-api/2.0-beta9/log4j-api-2.0-beta9.jar:$MC_LIB/org/apache/logging/log4j/log4j-core/2.0-beta9/log4j-core-2.0-beta9.jar:$CP"
DK="$OA/../dango/libs"
CP="$CP:$DK/kotlin-stdlib-2.0.21.jar:$DK/jlayer-1.0.1.jar:$DK/jorbis-0.0.17.jar:$DK/core-3.3.3.jar"

rm -rf build/classes build/resources
mkdir -p build/classes

JAVAC_OPTS="-J-Xmx4096m --release 8 -encoding UTF-8 -nowarn -proc:none -Xmaxerrs 5000 -Xlint:none"

# --- 1. Java, without Dango -------------------------------------------------
find src/main/java -name '*.java' \
  | grep -v '/net/augustus/vendor/launcher/' \
  | grep -v '/me/sorihiko/' \
  | grep -v '/com/jcraft/' > build/sources.txt
echo "java sources: $(wc -l < build/sources.txt)"

javac $JAVAC_OPTS -sourcepath src/main/java -cp "$CP" -d build/classes @build/sources.txt 2>&1 | tee build/javac.log
JAVAC1=${PIPESTATUS[0]}
echo "javac(base) exit: $JAVAC1"
[ "$JAVAC1" = "0" ] || { # --- 3. Dango 的 Java 源码（kotlinc 只用它们做符号解析，不产出 class） -------
find src/main/java/me src/main/java/com/jcraft -name '*.java' > build/dango-java-extra.txt 2>/dev/null
if [ -s build/dango-java-extra.txt ]; then
  echo "dango extra java: $(wc -l < build/dango-java-extra.txt)"
  javac $JAVAC_OPTS -cp "build/classes:$CP" -d build/classes @build/dango-java-extra.txt 2>&1 | tee build/javac-extra.log
  echo "javac(extra) exit: ${PIPESTATUS[0]}"
fi

# --- 4. Java 9+ 协变 java.nio.Buffer 签名回退到 Java 8 ----------------------
# kotlinc 用 JDK 25 编译时把 FloatBuffer.clear() 解析成 JDK 9+ 的返回类型，
# 在启动器的 JRE 8 上会 NoSuchMethodError。
python3 "$OA/fix_nio_covariant.py" build/classes

echo "classes: $(find build/classes -name '*.class' | wc -l)"; exit 1; }

# --- 2. Dango: Java + Kotlin in one kotlinc pass ----------------------------
# kotlinc parses the Java sources for symbol resolution and emits classes for them too,
# which breaks the EventManager.java <-> DangoLogger.kt cycle without patching upstream code.
find src/main/java/me -name '*.kt' > build/kotlin-sources.txt
find src/main/java/me -name '*.java' > build/dango-java-sources.txt
echo "kotlin sources: $(wc -l < build/kotlin-sources.txt)  dango java: $(wc -l < build/dango-java-sources.txt)"

bash /data/data/com.androidharness.app/files/linux/bin/kotlinc \
  -nowarn -jvm-target 1.8 \
  -Xjava-source-roots=src/main/java \
  -cp "build/classes:$CP" -d build/classes \
  @build/kotlin-sources.txt @build/dango-java-sources.txt 2>&1 | tee build/kotlinc.log
echo "kotlinc exit: ${PIPESTATUS[0]}"

# --- 3. Dango 的 Java 源码（kotlinc 只用它们做符号解析，不产出 class） -------
find src/main/java/me src/main/java/com/jcraft -name '*.java' > build/dango-java-extra.txt 2>/dev/null
if [ -s build/dango-java-extra.txt ]; then
  echo "dango extra java: $(wc -l < build/dango-java-extra.txt)"
  javac $JAVAC_OPTS -cp "build/classes:$CP" -d build/classes @build/dango-java-extra.txt 2>&1 | tee build/javac-extra.log
  echo "javac(extra) exit: ${PIPESTATUS[0]}"
fi

# --- 4. Java 9+ 协变 java.nio.Buffer 签名回退到 Java 8 ----------------------
# kotlinc 用 JDK 25 编译时把 FloatBuffer.clear() 解析成 JDK 9+ 的返回类型，
# 在启动器的 JRE 8 上会 NoSuchMethodError。
python3 "$OA/fix_nio_covariant.py" build/classes

echo "classes: $(find build/classes -name '*.class' | wc -l)"
