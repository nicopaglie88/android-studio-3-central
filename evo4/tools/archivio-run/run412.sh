#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo412-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$B/data/remote/SupabaseAuthLogic.kt $B/data/remote/SupabaseAuthHttpClient.kt $B/ui/prove/EmulatorTestPlanLogic.kt $B/ui/account/AccountAuthLogic.kt $B/ui/account/AccountLogic.kt"
CHECKS="$ROOT/tests/host/AuthRefresh412Check.kt $ROOT/tests/host/EmulatorSchermate412Check.kt $ROOT/tests/host/SupabaseAuthCheck.kt $ROOT/tests/host/SupabaseAuthHttpClientCheck.kt $ROOT/tests/host/AccountAuthCheck.kt $ROOT/tests/host/EmulatorSchermate411Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in AuthRefresh412CheckKt EmulatorSchermate412CheckKt SupabaseAuthCheckKt SupabaseAuthHttpClientCheckKt AccountAuthCheckKt EmulatorSchermate411CheckKt; do java -cp $OUT:$KC $M; done
echo ALL412DONE
