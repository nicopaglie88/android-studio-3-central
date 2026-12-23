#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo401-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $ROOT/app/src/main/java/it/evoluzione/evo4/data/model -name '*.kt') $B/ui/home/HomeLogic.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/MorningAnalysisLogic.kt $B/ui/diario/DiarioLogic.kt $B/ui/scheda/PlanEditLogic.kt $B/ui/ocr/OcrLogic.kt $B/ui/ocr/OcrEngineLogic.kt $B/ui/ocr/OcrImportLogic.kt $B/ui/ocrlabel/OcrLabelLogic.kt $B/ui/ocrlabel/OcrLabelImportLogic.kt $B/ui/prove/EmulatorTestPlanLogic.kt $B/ui/prove/DeviceTestPlanLogic.kt $B/ui/prove/DeviceTestReadinessLogic.kt $B/ui/prove/DeviceTestSessionLogic.kt $B/ui/prove/ChecklistEvidenceLogic.kt"
CHECKS="$ROOT/tests/host/OcrLabelConsumed401Check.kt $ROOT/tests/host/OcrLabelCheck.kt $ROOT/tests/host/OcrImportConsumed400Check.kt $ROOT/tests/host/EmulatorOcrLabel401Check.kt $ROOT/tests/host/EmulatorOcr400Check.kt $ROOT/tests/host/EmulatorTestPlanCheck.kt $ROOT/tests/host/EmulatorCoverage390Check.kt $ROOT/tests/host/EmulatorWidget398Check.kt $ROOT/tests/host/EmulatorSchermate399Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in OcrLabelConsumed401CheckKt OcrLabelCheckKt OcrImportConsumed400CheckKt EmulatorOcrLabel401CheckKt EmulatorOcr400CheckKt EmulatorTestPlanCheckKt EmulatorCoverage390CheckKt EmulatorWidget398CheckKt EmulatorSchermate399CheckKt; do java -cp $OUT:$KC $M; done
echo ALL401DONE
