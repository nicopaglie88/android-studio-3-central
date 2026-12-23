#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
OUT=/tmp/evo389-classes; rm -rf $OUT; mkdir -p $OUT
H=$ROOT/app/src/main/java/it/evoluzione/evo4/ui/home
N=$ROOT/app/src/main/java/it/evoluzione/evo4/navigation
A=$ROOT/app/src/main/java/it/evoluzione/evo4/ui/aggiornamenti
SRCS="$H/NavLabelLogic.kt $N/EvoNav.kt $A/AggiornamentiLogic.kt $A/OtaLogic.kt"
CHECKS="$ROOT/tests/host/NavLabelRelease389Check.kt $ROOT/tests/host/OtaCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
java -cp $OUT:$KC NavLabelRelease389CheckKt
java -cp $OUT:$KC OtaCheckKt
echo ALL389DONE
