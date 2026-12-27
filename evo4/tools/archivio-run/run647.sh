#!/bin/bash
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
export JAVA_TOOL_OPTIONS=-Duser.home=/home/hatch
ROOT=~/workspace/evo4-repo/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo647-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$B/ui/home/DashboardLogic.kt $B/ui/home/HomeDashboardLogic.kt $B/ui/home/EnergyBalanceLogic.kt $B/ui/home/FloatingBarLogic.kt $B/ui/home/HomeLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/NavLabelLogic.kt $B/ui/home/HomeRefreshBarLogic.kt $B/ui/home/MorningAnalysisLogic.kt $(find $B/data/model -name '*.kt')"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
cd $ROOT
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $ROOT/tests/host/DashboardCompact647Check.kt $ROOT/tests/host/DashboardOneScreen632Check.kt $ROOT/tests/host/Dashboard624Check.kt 2>&1 | grep -v "^warning:" | head -40
java -cp $OUT:$KC DashboardCompact647CheckKt
java -cp $OUT:$KC DashboardOneScreen632CheckKt
java -cp $OUT:$KC Dashboard624CheckKt
echo RUN647DONE
