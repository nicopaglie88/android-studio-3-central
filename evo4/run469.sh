#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo469-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$B/data/model/DailyModels.kt $B/ui/home/HomeLogic.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/MorningAnalysisLogic.kt $B/ui/home/HomeDashboardLogic.kt $B/ui/home/HomeAssembler.kt $B/ui/home/NavLabelLogic.kt $B/ui/home/FloatingBarLogic.kt $B/ui/impostazioni/ImpostazioniLogic.kt $B/ui/impostazioni/GoalsProgress.kt $B/navigation/EvoNav.kt $B/ui/aggiornamenti/AggiornamentiLogic.kt $B/ui/aggiornamenti/OtaLogic.kt"
CHECKS="$ROOT/tests/host/FloatingBar469Check.kt $ROOT/tests/host/HomeDashboard468Check.kt $ROOT/tests/host/HomeDashboard467Check.kt $ROOT/tests/host/HomeAssemblerCheck.kt $ROOT/tests/host/HomeCheck.kt $ROOT/tests/host/NavLabelRelease389Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in FloatingBar469CheckKt HomeDashboard468CheckKt HomeDashboard467CheckKt HomeAssemblerCheckKt HomeCheckKt NavLabelRelease389CheckKt; do java -cp $OUT:$KC $M; done
echo ALL469DONE
