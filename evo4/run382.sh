#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
OUT=/tmp/evo382-classes; rm -rf $OUT; mkdir -p $OUT
B=$ROOT/app/src/main/java/it/evoluzione/evo4/data/ble
S=$ROOT/app/src/main/java/it/evoluzione/evo4/ui/sessioni
SRCS="$B/BleRobustnessLogic.kt $S/SessionDetectionLogic.kt $S/ManualSessionLogic.kt $S/ManualSessionControlLogic.kt $S/SessionMonitorLogic.kt $S/SessionsViewLogic.kt"
CHECKS="$ROOT/tests/host/SessionsView382Check.kt $ROOT/tests/host/SessionMonitorWiringCheck.kt $ROOT/tests/host/SessionMonitorCheck.kt $ROOT/tests/host/SessionDetectionCheck.kt $ROOT/tests/host/ManualSessionControlCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in SessionsView382CheckKt SessionMonitorWiringCheckKt SessionMonitorCheckKt SessionDetectionCheckKt ManualSessionControlCheckKt; do java -cp $OUT:$KC $M; done
echo ALL382DONE
