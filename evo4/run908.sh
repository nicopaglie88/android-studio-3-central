#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4-repo/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo908-classes; cd $ROOT; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/data/model -name '*.kt') $(find $B/ui/home -name '*.kt' ! -name 'HomeScreen.kt' ! -name 'DashboardScreen.kt' ! -name 'FloatingBottomBar.kt' ! -name 'QuickAddLogic.kt' ! -name 'HomeViewModel.kt') $B/ui/diario/DiarioLogic.kt $B/ui/diario/DiarioSummaryLogic.kt $(find $B/ui/impostazioni -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $(find $B/ui/allenamento -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $(find $B/ui/sessioni -name '*Logic.kt') $(find $B/ui/seduta -name '*Logic.kt') $(find $B/ui/pianificazione -name '*Logic.kt') $(find $B/ui/scheda -name '*Logic.kt') $(find $B/ui/storici -name '*Logic.kt') $(find $B/data/ble -name '*.kt' ! -name 'AndroidBle*')"
CHECKS="$ROOT/tests/host/AllenamentoSedute908Check.kt $ROOT/tests/host/Guardia908Check.kt $ROOT/tests/host/AllenamentoK883Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in AllenamentoSedute908CheckKt Guardia908CheckKt AllenamentoK883CheckKt; do java -cp $OUT:$KC $M; done
echo ALL908DONE
