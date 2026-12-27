#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo477-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/data/model -name '*.kt') $(find $B/data/googlehealth -name '*.kt') $(find $B/data/remote -name '*.kt') $(find $B/data/sync -name '*.kt' ! -name '*Worker*' ! -name '*Scheduler*') $(find $B/data/fitbit -name '*.kt') $B/data/health/HealthConnectMapping.kt $B/data/health/HealthConnectOrigin.kt $B/evoluzione/EvoluzioneModule.kt $B/ui/prove/EmulatorTestPlanLogic.kt $B/ui/prove/RemoteNoveltiesChecklistLogic.kt $B/ui/home/HomeDashboardLogic.kt $B/ui/home/FloatingBarLogic.kt $B/ui/home/HomeLogic.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/MorningAnalysisLogic.kt $B/ui/home/HomeAssembler.kt $B/ui/home/NavLabelLogic.kt $B/ui/impostazioni/ImpostazioniLogic.kt $B/ui/impostazioni/GoalsProgress.kt $B/ui/evoluzione/EvoluzioneLogic.kt $B/ui/evoluzione/MorningDetailLogic.kt $B/ui/widget/WidgetShortcutsLogic.kt $B/ui/widget/WidgetDashboardFeedLogic.kt $B/ui/foodsearch/FoodSearchLogic.kt $B/ui/foodchat/FoodChatLogic.kt $B/ui/foodchat/OpenFoodFactsLogic.kt $B/ui/diario/DiarioLogic.kt $B/ui/diario/DiarioFoodSearchLogic.kt"
CHECKS="$ROOT/tests/host/FloatingBar477Check.kt $ROOT/tests/host/DiarioFoodSearch477Check.kt $ROOT/tests/host/EmulatorSchermate477Check.kt $ROOT/tests/host/FloatingBar474Check.kt $ROOT/tests/host/FloatingBar473Check.kt $ROOT/tests/host/OpenFoodFactsCheck.kt $ROOT/tests/host/FloatingBar469Check.kt $ROOT/tests/host/FoodChatCheck.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in FloatingBar477CheckKt DiarioFoodSearch477CheckKt EmulatorSchermate477CheckKt FloatingBar474CheckKt FloatingBar473CheckKt OpenFoodFactsCheckKt FloatingBar469CheckKt FoodChatCheckKt; do java -cp $OUT:$KC $M; done
echo ALL477DONE
