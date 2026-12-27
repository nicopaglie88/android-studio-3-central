#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo397-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/data/model -name '*.kt') $B/ui/home/HomeLogic.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/MorningAnalysisLogic.kt $B/ui/home/HomeAssembler.kt $B/ui/impostazioni/ImpostazioniLogic.kt $B/ui/impostazioni/GoalsProgress.kt $B/ui/diario/DiarioLogic.kt $B/ui/widget/WidgetShortcutsLogic.kt $B/ui/widget/WidgetProviderLogic.kt $B/ui/widget/WidgetAutoFeedLogic.kt $B/data/googlehealth/GoogleHealthRawFailureHistory.kt"
CHECKS="$ROOT/tests/host/WidgetMorning397Check.kt $ROOT/tests/host/RawFailureHistory397Check.kt $ROOT/tests/host/WidgetAutoFeedCheck.kt $ROOT/tests/host/WidgetProviderCheck.kt $ROOT/tests/host/WidgetShortcutsCheck.kt $ROOT/tests/host/MorningAnalysisCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in WidgetMorning397CheckKt RawFailureHistory397CheckKt WidgetAutoFeedCheckKt WidgetProviderCheckKt WidgetShortcutsCheckKt MorningAnalysisCheckKt; do java -cp $OUT:$KC $M; done
echo ALL397DONE
