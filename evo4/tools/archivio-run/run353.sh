#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
GH=$ROOT/app/src/main/java/it/evoluzione/evo4/data/googlehealth
OUT=/tmp/evo353-classes; rm -rf $OUT; mkdir -p $OUT
SRCS=$(ls $GH/*.kt)
SRCS="$SRCS $ROOT/app/src/main/java/it/evoluzione/evo4/data/remote/SupabaseAuthLogic.kt $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/model -name '*.kt') $ROOT/app/src/main/java/it/evoluzione/evo4/evoluzione/EvoluzioneModule.kt $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectMapping.kt $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectOrigin.kt $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/sync -name '*.kt' | grep -v EvoSyncWorker) $(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/fitbit -name '*.kt' 2>/dev/null)"
CHECKS="$ROOT/tests/host/GoogleHealthRawAuthBridgeCheck.kt $ROOT/tests/host/GoogleHealthRawTransportCheck.kt $ROOT/tests/host/GoogleHealthRawReadGateCheck.kt $ROOT/tests/host/GoogleHealthRawWiringCheck.kt $ROOT/tests/host/SupabaseAuthCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in GoogleHealthRawAuthBridgeCheckKt GoogleHealthRawTransportCheckKt GoogleHealthRawReadGateCheckKt GoogleHealthRawWiringCheckKt SupabaseAuthCheckKt; do java -cp $OUT:$KC $M; done
echo ALL353DONE
