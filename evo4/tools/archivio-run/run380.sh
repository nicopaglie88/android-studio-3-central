#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
OUT=/tmp/evo380-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$ROOT/app/src/main/java/it/evoluzione/evo4/data/model/DailyModels.kt $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectMapping.kt $ROOT/app/src/main/java/it/evoluzione/evo4/data/health/HealthConnectOrigin.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/evoluzione/FreshnessLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/evoluzione/FreshnessRealFeedLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/evoluzione/FreshnessAutoFeedLogic.kt"
CHECKS="$ROOT/tests/host/FreshnessAutoFeedCheck.kt $ROOT/tests/host/FreshnessRealFeedCheck.kt $ROOT/tests/host/FreshnessCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in FreshnessAutoFeedCheckKt FreshnessRealFeedCheckKt FreshnessCheckKt; do java -cp $OUT:$KC $M; done
echo ALL380DONE
