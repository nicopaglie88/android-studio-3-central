#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
OUT=/tmp/evo388-classes; rm -rf $OUT; mkdir -p $OUT
E=$ROOT/app/src/main/java/it/evoluzione/evo4/ui/evoluzione
G=$ROOT/app/src/main/java/it/evoluzione/evo4/data/googlehealth
SRCS="$E/DeviceChecklistLogic.kt $E/ChecklistSessionEvidenceLogic.kt $E/ChecklistContentEvidenceLogic.kt $E/ChecklistFontiEvidenceLogic.kt $E/ChecklistEvidenceExportLogic.kt $E/ChecklistExportShareLogic.kt $G/GoogleHealthRawReadGate.kt"
CHECKS="$ROOT/tests/host/ChecklistExportShare388Check.kt $ROOT/tests/host/ChecklistEvidenceExport387Check.kt $ROOT/tests/host/ChecklistFontiEvidence386Check.kt $ROOT/tests/host/DeviceChecklist383Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
java -cp $OUT:$KC ChecklistExportShare388CheckKt
java -cp $OUT:$KC ChecklistEvidenceExport387CheckKt
java -cp $OUT:$KC ChecklistFontiEvidence386CheckKt
java -cp $OUT:$KC DeviceChecklist383CheckKt
echo ALL388DONE
# passo 388: retrigger CI dopo fallimento di rete run 701 (plugin non risolto)
