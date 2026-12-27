#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
OUT=/tmp/evo377-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/model -name '*.kt') $ROOT/app/src/main/java/it/evoluzione/evo4/ui/home/HomeLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/home/GoalBarLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/home/TrendSparkline.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/home/MorningAnalysisLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/widget/WidgetShortcutsLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/widget/WidgetProviderLogic.kt $ROOT/app/src/main/java/it/evoluzione/evo4/ui/widget/WidgetAutoFeedLogic.kt"
CHECKS="$ROOT/tests/host/WidgetAutoFeedCheck.kt $ROOT/tests/host/WidgetProviderCheck.kt $ROOT/tests/host/WidgetShortcutsCheck.kt $ROOT/tests/host/HomeCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in WidgetAutoFeedCheckKt WidgetProviderCheckKt WidgetShortcutsCheckKt HomeCheckKt; do java -cp $OUT:$KC $M; done
echo ALL377DONE
