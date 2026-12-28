#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4-repo/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo879-classes; cd $ROOT; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/ui/sessioni -name '*.kt' ! -name '*Service*' ! -name '*ViewModel*' ! -name 'SessionMonitorController.kt' ! -name '*Receiver*') $(find $B/data/model -name '*.kt')"
CHECKS="$ROOT/tests/host/ManualSquares494Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
java -cp $OUT:$KC ManualSquares494CheckKt
echo ALL879DONE
