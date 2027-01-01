#!/bin/bash

set -e
export JAVA_HOME=~/tools/jdk21; export PATH=$JAVA_HOME/bin:$PATH
ROOT=~/workspace/evo4-repo/evo4
python3 tests/host/SecondaryScreensGraffe933Check.py
python3 tests/host/MainActivityGraffe944Check.py
python3 tests/host/MainActivityRouteChain945Check.py
python3 tests/host/SecondaryCallSite934Check.py
python3 tests/host/DetektBaselineMovesE30Check.py
python3 tests/host/BackHandlerE65Check.py
python3 tests/host/FoodToolsWiringE30Check.py
python3 tests/host/PersonalRecordsWiringE30Check.py
python3 tests/host/ItPackageCollision958Check.py
python3 tests/host/ProfiloPresunte959Check.py
python3 tests/host/ConsumoPresunto960Check.py
python3 tests/host/AltroFamiglie961SchermataCheck.py
python3 tests/host/OggiPercorsoDati962Check.py
python3 tests/host/CardioServerSync963Check.py
python3 tests/host/DurevolezzaE107967Check.py
python3 tests/host/ConteggiManuali969Check.py
python3 tests/host/DetektOggetti970Check.py
python3 tests/host/DetektAltro972Check.py
python3 tests/host/DetektScheda975Check.py
python3 tests/host/CancellazioneManuale976Check.py
python3 tests/host/OrarioCanali977Check.py
python3 tests/host/UltimaVolta978Check.py
python3 tests/host/BulgaroPerGamba979Check.py
python3 tests/host/Scheda8Sync980Check.py
python3 tests/host/SessionMatch981Check.py
python3 tests/host/PrefillStorico982Check.py
python3 tests/host/DiarioEliminaVoce984Check.py
python3 tests/host/DetektDiario987Check.py
python3 tests/host/SessioniRiconciliate988Check.py
python3 tests/host/TemperaturaNotturna989Check.py
python3 tests/host/InfoPanel990Check.py
python3 tests/host/InfoPanel991Check.py
python3 tests/host/InfoPanel993Check.py
python3 tests/host/InterruttoreSingoloDoppio994Check.py
python3 tests/host/RendimentoSetteGiorni995Check.py
python3 tests/host/EvoluzioneRidisegno996Check.py
python3 tests/host/AggiornamentiUnico997Check.py
python3 tests/host/DetektPlanEdit998Check.py
python3 tests/host/DetektResidui999Check.py
python3 tests/host/EvoluzioneRientro1001Check.py
python3 tests/host/EvoluzioneTroncatura1003Check.py
python3 tests/host/TempiPersistenti1000Check.py
python3 tests/host/DetektEvoluzione1002Check.py
python3 tests/host/DirectRefreshErroreCanale1004Check.py
python3 tests/host/MealDelegateErroreCanale1005Check.py
python3 tests/host/MealDelegate839Check.py
python3 tests/host/VerdettoVisibile985Check.py
python3 tests/host/UltimeSeduteUnificate986Check.py
python3 tests/host/SwipeSchede983Check.py
python3 tests/host/AltroCompattoE55Check.py
B=$ROOT/app/src/main/java/it/evoluzione/evo4
OUT=/tmp/evo1005-classes; cd $ROOT; rm -rf $OUT; mkdir -p $OUT
SRCS="$(find $B/ui/scheda -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $(find $B/ui/seduta -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $(find $B/data/pdf -name '*.kt') $(find $B/ui/sessioni -name '*.kt' ! -name '*Service*' ! -name '*ViewModel*' ! -name 'SessionMonitorController.kt' ! -name '*Receiver*') $(find $B/data/model -name '*.kt') $(find $B/data/googlehealth -name '*.kt') $(find $B/data/remote -name '*.kt') $(find $B/data/sync -name '*.kt' ! -name '*Worker*' ! -name '*Scheduler*') $(find $B/data/fitbit -name '*.kt') $B/data/health/HealthConnectMapping.kt $B/data/health/HealthConnectPlan.kt $B/data/health/TotalCaloriesSourceLogic.kt $B/data/health/HealthConnectPermissionRequest.kt $B/data/health/HealthConnectImport.kt $B/data/health/HealthConnectOrigin.kt $B/data/health/HealthConnectManifestLogic.kt $B/evoluzione/EvoluzioneModule.kt $B/ui/home/HomeDashboardLogic.kt $B/ui/home/QuickAddLogic.kt $B/ui/home/DaySummaryLogic.kt $B/ui/home/EnergyBalanceLogic.kt $B/ui/home/FloatingBarLogic.kt $B/ui/home/HomeLogic.kt $B/ui/home/OggiLineaLogic.kt $B/ui/home/GoalBarLogic.kt $B/ui/home/TrendSparkline.kt $B/ui/home/MorningAnalysisLogic.kt $B/ui/home/HomeAssembler.kt $B/ui/home/NavLabelLogic.kt $B/ui/impostazioni/ImpostazioniLogic.kt $B/ui/impostazioni/GoalsProgress.kt $B/ui/evoluzione/EvoluzioneLogic.kt $B/ui/evoluzione/EvoluzioneRedesignLogic.kt $B/ui/evoluzione/FreshnessLogic.kt $B/ui/evoluzione/MorningDetailLogic.kt $B/ui/evoluzione/ManualRefreshLogic.kt $B/ui/evoluzione/RefreshWaitLogic.kt $B/ui/evoluzione/DeviceChecklistLogic.kt $B/ui/impostazioni/SettingsGroupsLogic.kt $B/ui/impostazioni/SettingsLayoutLogic.kt $B/ui/theme/TextWrapLogic.kt $B/ui/altro/AltroLogic.kt $B/ui/storici/StoriciLogic.kt $B/ui/home/HomeRefreshBarLogic.kt $B/ui/home/InfoPanelLogic.kt $B/ui/home/DashboardLogic.kt $(find $B/data/ble -name '*.kt' ! -name 'AndroidBle*') $B/navigation/EvoNav.kt $B/ui/home/HomeBodyAutoSyncLogic.kt $B/ui/home/HomeDateLogic.kt $(find $B/ui/aggiornamenti -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $B/ui/sessioni/SessionServiceLogic.kt $B/ui/widget/WidgetShortcutsLogic.kt $B/ui/detail/DetailLogic.kt $(find $B/ui/cardio -name "*.kt" ! -name "*Screen*" ! -name "*ViewModel*") $B/ui/misura/MisuraLogic.kt $(find $B/ui/allenamento -name '*.kt' ! -name '*Screen*' ! -name '*ViewModel*') $B/ui/widget/WidgetDashboardFeedLogic.kt $B/ui/foodsearch/FoodSearchLogic.kt $B/ui/foodchat/FoodChatLogic.kt $B/ui/foodchat/OpenFoodFactsLogic.kt $B/ui/foodchat/ChatLabelLogic.kt $B/data/ocr/OcrTilePlan.kt $B/ui/foodchat/GeminiVisionLogic.kt $B/ui/foodchat/GeminiTextLogic.kt $B/ui/barcode/BarcodeLogic.kt $(find $B/ui/account -name "*.kt" ! -name "*Screen*" ! -name "*ViewModel*") $B/ui/diagnostica/DiagnosticaLogic.kt $B/ui/sicurezza/SicurezzaLogic.kt $B/ui/ocrlabel/OcrLabelLogic.kt $B/ui/ocrlabel/OcrLabelImportLogic.kt $B/ui/diario/DiarioLogic.kt $B/ui/diario/DiarioItemRemovalLogic.kt $B/ui/diario/DiarioSummaryLogic.kt $B/ui/diario/DiarioFoodSearchLogic.kt $B/ui/accessibilita/AccessibilityLogic.kt $B/ui/carico/PerceivedLoadLogic.kt $B/ui/formule/FormulasLogic.kt $B/ui/dimagrimento/WeightLossLogic.kt $B/ui/healthconnect/HcGranularityLogic.kt $B/ui/healthconnect/HcHistorySyncLogic.kt"
CHECKS="$ROOT/tests/host/EvoluzioneRientro1001Check.kt $ROOT/tests/host/TempiPersistenti1000Check.kt $ROOT/tests/host/DirectRefreshErroreCanale1004Check.kt $ROOT/tests/host/MealDelegateErroreCanale1005Check.kt $ROOT/tests/host/MealDelegate838Check.kt $ROOT/tests/host/DirectRefresh836Check.kt $ROOT/tests/host/EvoluzioneRidisegno996Check.kt $ROOT/tests/host/AggiornamentiUnico997Check.kt $ROOT/tests/host/AggiornamentiCanale916Check.kt $ROOT/tests/host/RimozioneCardioStrumento953Check.kt $ROOT/tests/host/CardioOggi954Check.kt $ROOT/tests/host/TuttiAllenamenti955Check.kt $ROOT/tests/host/OggiLinea900Check.kt $ROOT/tests/host/OggiCronologia956Check.kt $ROOT/tests/host/PresunteFornitore957Check.kt $ROOT/tests/host/AllenamentoK883Check.kt $ROOT/tests/host/MenuPlusRidotto952Check.kt $ROOT/tests/host/QuickAddCheck.kt $ROOT/tests/host/RimozioneSimboliMorti951Check.kt $ROOT/tests/host/RimozioneSimboliMorti950Check.kt $ROOT/tests/host/RimozioneSimboliMorti949Check.kt $ROOT/tests/host/RimozioneLogicOrfane948Check.kt $ROOT/tests/host/RimozioneFoodChat947Check.kt $ROOT/tests/host/RimozioneRicercaAlimenti946Check.kt $ROOT/tests/host/RimozioneBarcode944Check.kt $ROOT/tests/host/RimozioneAccettazione943Check.kt $ROOT/tests/host/RimozioneProve942Check.kt $ROOT/tests/host/RimozioneFlussiMaestro941Check.kt $ROOT/tests/host/RimozioneScreenshotQa940Check.kt $ROOT/tests/host/RimozioneSicurezza939Check.kt $ROOT/tests/host/SicurezzaCheck.kt $ROOT/tests/host/RimozioneCancellazione938Check.kt $ROOT/tests/host/RimozioneNotifiche937Check.kt $ROOT/tests/host/SettingsLayout379Check.kt $ROOT/tests/host/SettingsAltro568Check.kt $ROOT/tests/host/RimozioneGuidaChat936Check.kt $ROOT/tests/host/RimozioneRegistro935Check.kt $ROOT/tests/host/SettingsGroupsCheck.kt $ROOT/tests/host/RimozioneSostituzioni932Check.kt $ROOT/tests/host/RimozioneStatoSync931Check.kt $ROOT/tests/host/RimozionePersonalizzazione930Check.kt $ROOT/tests/host/AltroCheck.kt $ROOT/tests/host/FcMaxImpostazioni929Check.kt $ROOT/tests/host/DiagnosticaSync927Check.kt $ROOT/tests/host/TargetASeguire926Check.kt $ROOT/tests/host/PresunteUniche925Check.kt $ROOT/tests/host/CurlProposta924Check.kt $ROOT/tests/host/AggiornaOrario923Check.kt $ROOT/tests/host/SedutaSolaLettura921Check.kt $ROOT/tests/host/PastiTombstone918Check.kt $ROOT/tests/host/DiarioRimuovi917Check.kt $ROOT/tests/host/AltroFamiglie961Check.kt $ROOT/tests/host/CardioServerSync963Check.kt $ROOT/tests/host/DurevolezzaE107967Check.kt $ROOT/tests/host/ConteggiManuali969Check.kt $ROOT/tests/host/PosizionePlusAltro968Check.kt $ROOT/tests/host/SpazioFondoAltro971Check.kt $ROOT/tests/host/GeometriaFondoAltro972Check.kt $ROOT/tests/host/AttivazioneScheda973Check.kt $ROOT/tests/host/CancellazioneManuale976Check.kt $ROOT/tests/host/OrarioCanali977Check.kt $ROOT/tests/host/UltimaVolta978Check.kt $ROOT/tests/host/BulgaroPerGamba979Check.kt $ROOT/tests/host/Scheda8Sync980Check.kt $ROOT/tests/host/SessionMatch981Check.kt $ROOT/tests/host/VerdettoVisibile985Check.kt $ROOT/tests/host/UltimeSeduteUnificate986Check.kt $ROOT/tests/host/PrefillStorico982Check.kt $ROOT/tests/host/SwipeSchede983Check.kt $ROOT/tests/host/DiarioEliminaVoce984Check.kt $ROOT/tests/host/SessioniRiconciliate988Check.kt $ROOT/tests/host/TemperaturaNotturna989Check.kt $ROOT/tests/host/InfoPanel990Check.kt $ROOT/tests/host/InfoPanel991Check.kt $ROOT/tests/host/InfoPanel992Check.kt $ROOT/tests/host/InterruttoreSingoloDoppio994Check.kt $ROOT/tests/host/RendimentoSetteGiorni995Check.kt $ROOT/tests/host/InfoPanel993Check.kt $ROOT/tests/host/RiepiloghiPerTipo974Check.kt $ROOT/tests/host/PlusSoloAltro964Check.kt $ROOT/tests/host/TimerSedutaConclusa965Check.kt $ROOT/tests/host/MicroRicollaudo966Check.kt"
L=~/tools/gradle-9.3.1/lib; KC=$L/annotations-24.0.1.jar:$L/kotlin-compiler-embeddable-2.2.21.jar:$L/kotlin-stdlib-2.2.21.jar:$L/kotlin-reflect-2.2.21.jar:$L/kotlinx-coroutines-core-jvm-1.10.2.jar:$L/kotlinx-serialization-core-jvm-1.9.0.jar:$L/kotlinx-serialization-json-jvm-1.9.0.jar:$L/kotlin-daemon-embeddable-2.2.21.jar
java -cp $KC org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -cp $KC -d $OUT $SRCS $CHECKS 2>&1 | grep -v "^warning:" || true
true
for M in AggiornamentiUnico997CheckKt AggiornamentiCanale916CheckKt EvoluzioneRidisegno996CheckKt RendimentoSetteGiorni995CheckKt InterruttoreSingoloDoppio994CheckKt InfoPanel993CheckKt InfoPanel992CheckKt InfoPanel990CheckKt InfoPanel991CheckKt TemperaturaNotturna989CheckKt SessioniRiconciliate988CheckKt UltimeSeduteUnificate986CheckKt VerdettoVisibile985CheckKt DiarioEliminaVoce984CheckKt SwipeSchede983CheckKt PrefillStorico982CheckKt SessionMatch981CheckKt Scheda8Sync980CheckKt BulgaroPerGamba979CheckKt UltimaVolta978CheckKt OrarioCanali977CheckKt CancellazioneManuale976CheckKt RiepiloghiPerTipo974CheckKt AttivazioneScheda973CheckKt GeometriaFondoAltro972CheckKt ConteggiManuali969CheckKt PosizionePlusAltro968CheckKt SpazioFondoAltro971CheckKt MicroRicollaudo966CheckKt DurevolezzaE107967CheckKt TimerSedutaConclusa965CheckKt RimozioneCardioStrumento953CheckKt CardioOggi954CheckKt TuttiAllenamenti955CheckKt OggiLinea900CheckKt OggiCronologia956CheckKt PresunteFornitore957CheckKt AllenamentoK883CheckKt MenuPlusRidotto952CheckKt QuickAddCheckKt RimozioneSimboliMorti951CheckKt RimozioneSimboliMorti950CheckKt RimozioneSimboliMorti949CheckKt RimozioneLogicOrfane948CheckKt RimozioneFoodChat947CheckKt RimozioneRicercaAlimenti946CheckKt RimozioneBarcode944CheckKt RimozioneAccettazione943CheckKt RimozioneProve942CheckKt RimozioneFlussiMaestro941CheckKt RimozioneScreenshotQa940CheckKt RimozioneSicurezza939CheckKt SicurezzaCheckKt RimozioneCancellazione938CheckKt RimozioneNotifiche937CheckKt SettingsLayout379CheckKt SettingsAltro568CheckKt RimozioneGuidaChat936CheckKt RimozioneRegistro935CheckKt SettingsGroupsCheckKt RimozioneSostituzioni932CheckKt RimozioneStatoSync931CheckKt RimozionePersonalizzazione930CheckKt AltroCheckKt FcMaxImpostazioni929CheckKt DiagnosticaSync927CheckKt TargetASeguire926CheckKt PresunteUniche925CheckKt CurlProposta924CheckKt AggiornaOrario923CheckKt SedutaSolaLettura921CheckKt PastiTombstone918CheckKt DiarioRimuovi917CheckKt AltroFamiglie961CheckKt CardioServerSync963CheckKt PlusSoloAltro964CheckKt EvoluzioneRientro1001CheckKt TempiPersistenti1000CheckKt DirectRefreshErroreCanale1004CheckKt DirectRefresh836CheckKt MealDelegateErroreCanale1005CheckKt MealDelegate838CheckKt; do java -cp $OUT:$KC $M; done
echo ALL1005DONE

