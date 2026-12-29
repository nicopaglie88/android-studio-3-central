#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4-repo/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo916-classes; cd $ROOT; rm -rf $OUT; mkdir -p $OUT
SRCS="$B/data/remote/NeonAuthLogic.kt $B/data/remote/NeonAuthSharedLogic.kt $B/data/remote/NeonAuthHttpClient.kt $B/data/remote/UpdateChannelLogic.kt $B/data/remote/UpdateChannelHttpClient.kt $B/ui/aggiornamenti/AggiornamentiLogic.kt $B/ui/aggiornamenti/OtaLogic.kt"
CHECKS="$ROOT/tests/host/AggiornamentiCanale916Check.kt $ROOT/tests/host/AggiornamentiCheck.kt $ROOT/tests/host/OtaCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in AggiornamentiCanale916CheckKt AggiornamentiCheckKt OtaCheckKt; do java -cp $OUT:$KC $M; done
echo ALL916DONE
