#!/bin/bash
set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo429-classes; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/data/model -name '*.kt') $(find $B/data/googlehealth -name '*.kt') $(find $B/data/remote -name '*.kt') $(find $B/data/sync -name '*.kt' ! -name '*Worker*' ! -name '*Scheduler*') $(find $B/data/fitbit -name '*.kt') $B/data/health/HealthConnectMapping.kt $B/data/health/HealthConnectOrigin.kt $B/evoluzione/EvoluzioneModule.kt $B/ui/prove/EmulatorTestPlanLogic.kt"
CHECKS="$ROOT/tests/host/RawFailureTextFresh429Check.kt $ROOT/tests/host/EmulatorSchermate429Check.kt $ROOT/tests/host/RawFailureHistoryResolved428Check.kt $ROOT/tests/host/RawFailureHistoryStale427Check.kt $ROOT/tests/host/RawFailureHistory397Check.kt $ROOT/tests/host/RawResumeOutcomeRestore424Check.kt $ROOT/tests/host/RawResumeOutcomeStore423Check.kt $ROOT/tests/host/EmulatorSchermate425Check.kt $ROOT/tests/host/RawResumeOutcomeAge426Check.kt $ROOT/tests/host/RawResumeOutcome422Check.kt $ROOT/tests/host/EmulatorSchermate422Check.kt $ROOT/tests/host/RawResumeNotice421Check.kt $ROOT/tests/host/RawResumeStore419Check.kt $ROOT/tests/host/RawResume417Check.kt $ROOT/tests/host/RawPartial416Check.kt $ROOT/tests/host/GoogleHealthRawHttpClientCheck.kt $ROOT/tests/host/EmulatorSchermate421Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
for M in RawFailureTextFresh429CheckKt EmulatorSchermate429CheckKt RawFailureHistoryResolved428CheckKt RawFailureHistoryStale427CheckKt RawFailureHistory397CheckKt RawResumeOutcomeRestore424CheckKt RawResumeOutcomeStore423CheckKt EmulatorSchermate425CheckKt RawResumeOutcomeAge426CheckKt RawResumeOutcome422CheckKt EmulatorSchermate422CheckKt RawResumeNotice421CheckKt RawResumeStore419CheckKt RawResume417CheckKt RawPartial416CheckKt GoogleHealthRawHttpClientCheckKt EmulatorSchermate421CheckKt; do java -cp $OUT:$KC $M; done
echo ALL429DONE
