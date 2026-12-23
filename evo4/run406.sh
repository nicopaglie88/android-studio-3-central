#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo406-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/model -name '*.kt') $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/googlehealth -name '*.kt') $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/remote -name '*.kt') $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/sync -name '*.kt' ! -name '*Worker*' ! -name '*Scheduler*') $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/fitbit -name '*.kt') $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectMapping.kt $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectOrigin.kt $ROOT/app/src/main/java/it/evoluzione/evo4/evoluzione/EvoluzioneModule.kt $B/ui/diagnostica/DiagnosticaLogic.kt"
CHECKS="$ROOT/tests/host/RawCrashGuard406Check.kt $ROOT/tests/host/RawFailureAgeSingular405Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in RawCrashGuard406CheckKt RawFailureAgeSingular405CheckKt; do java -cp $OUT:$KC $M; done
echo ALL406DONE
