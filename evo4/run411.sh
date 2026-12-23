#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo411-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$B/ui/prove/EmulatorTestPlanLogic.kt $B/ui/sessioni/SessionDetectionLogic.kt $B/ui/sessioni/SessionMonitorLogic.kt $B/ui/sessioni/ManualSessionLogic.kt $B/ui/sessioni/ManualSessionControlLogic.kt $B/ui/sessioni/RestingHrBaseLogic.kt $B/ui/sessioni/SessionsViewLogic.kt"
CHECKS="$ROOT/tests/host/RestingBase411Check.kt $ROOT/tests/host/EmulatorSchermate411Check.kt $ROOT/tests/host/SessionMonitorCheck.kt $ROOT/tests/host/SessionEffort408Check.kt $ROOT/tests/host/ManualSessionControlCheck.kt $ROOT/tests/host/SessionDetectionCheck.kt $ROOT/tests/host/EmulatorSchermate410Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in RestingBase411CheckKt EmulatorSchermate411CheckKt SessionMonitorCheckKt SessionEffort408CheckKt ManualSessionControlCheckKt SessionDetectionCheckKt EmulatorSchermate410CheckKt; do java -cp $OUT:$KC $M; done
echo ALL411DONE
