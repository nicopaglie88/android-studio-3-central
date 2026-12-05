#!/usr/bin/env bash
set -euo pipefail

tmp="$(mktemp -d)"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?}}"
export ANDROID_SERIAL=emulator-5554
export PATH="$sdk/emulator:$sdk/platform-tools:$PATH"
serial="$ANDROID_SERIAL"
adb_cmd() { timeout 35s adb -s "$serial" "$@"; }
cleanup() {
  local result=$? attempt
  trap - EXIT
  if [[ -n "${emupid:-}" ]]; then
    timeout 6s adb -s "$serial" emu kill >/dev/null 2>&1 || true
    for attempt in 1 2 3 4 5; do
      kill -0 "$emupid" 2>/dev/null || break
      sleep 1
    done
    if kill -0 "$emupid" 2>/dev/null; then
      kill -TERM "$emupid" 2>/dev/null || true
      for attempt in 1 2 3; do
        kill -0 "$emupid" 2>/dev/null || break
        sleep 1
      done
      kill -KILL "$emupid" 2>/dev/null || true
    fi
    wait "$emupid" 2>/dev/null || true
  fi
  # The hosted runner is disposable. Cleanup must not mask a test exit code.
  rm -rf -- "$tmp" || printf '%s\n' 'Temporary emulator cleanup left files on the runner' >&2
  exit "$result"
}
trap cleanup EXIT
export ANDROID_AVD_HOME="$tmp/avd"
mkdir -p "$ANDROID_AVD_HOME"
image='system-images;android-35;default;x86_64'
manager="$(command -v sdkmanager || true)"
if [[ -z "$manager" ]]; then manager="$(find "$sdk/cmdline-tools" -type f -path '*/bin/sdkmanager' -print | sort -V | tail -n 1)"; fi
test -x "$manager"
test -c /dev/kvm || { echo "::error::This runner does not expose /dev/kvm"; exit 1; }
if [[ ! -r /dev/kvm || ! -w /dev/kvm ]]; then sudo chown "$(id -u):$(id -g)" /dev/kvm; fi
test -r /dev/kvm && test -w /dev/kvm
# No interactive licence acceptance: runner must have approved SDK entitlements.
"$manager" --sdk_root="$sdk" --install 'emulator' 'platform-tools' "$image" </dev/null
avdtool="$(dirname "$manager")/avdmanager"
printf 'no\n' | "$avdtool" create avd --name ci_api35 --package "$image" --force
cfg="$ANDROID_AVD_HOME/ci_api35.avd/config.ini"
test -f "$cfg"
sed -i '/^disk.dataPartition.size[[:space:]]*=/d' "$cfg"
printf '\ndisk.dataPartition.size=2G\n' >> "$cfg"
# The two-core Ubuntu image includes tools not used in this disposable job.
if [[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_ENVIRONMENT:-}" == github-hosted ]]; then
  available="$(df -Pm "$tmp" | awk 'NR==2 {print $4}')"
  if (( available < 9000 )) && [[ -d /usr/share/dotnet && ! -L /usr/share/dotnet ]]; then
    sudo rm -rf -- /usr/share/dotnet
  fi
fi
df -Ph "$tmp"
emulator -accel-check
emulator -avd ci_api35 -port 5554 -cores 2 -memory 2560 -accel on -no-window -no-audio -no-snapshot   -no-boot-anim -no-metrics -gpu swiftshader_indirect >"$tmp/emulator.log" 2>&1 &
emupid=$!
deadline=$((SECONDS + 260))
while [[ "$SECONDS" -lt "$deadline" ]]; do
  kill -0 "$emupid" 2>/dev/null || { tail -30 "$tmp/emulator.log"; exit 1; }
  result="$(timeout 5s adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)"
  if [[ "$result" = 1 ]]; then break; fi
  sleep 4
done
[[ "${result:-}" = 1 ]] || { echo "::error::Virtual Android did not boot"; tail -30 "$tmp/emulator.log"; exit 1; }
adb_cmd shell input keyevent KEYCODE_WAKEUP
adb_cmd shell wm dismiss-keyguard
adb_cmd shell input keyevent 82
sleep 10
if adb_cmd shell dumpsys window | grep -Eq "mCurrentFocus=.*Application Not Responding"; then
  echo "::error::Infrastructure: Android System UI is unresponsive before either app launches"
  exit 2
fi
adb_cmd shell settings put global window_animation_scale 0
adb_cmd shell settings put global transition_animation_scale 0
adb_cmd shell settings put global animator_duration_scale 0
adb_cmd shell svc wifi disable
adb_cmd shell svc data disable

ui() {
  local mode="$1" label="$2" pkg="$3" attempt positions
  for attempt in 1 2 3 4; do
    if adb_cmd shell uiautomator dump /sdcard/dot-ui.xml >/dev/null 2>&1 &&
       adb_cmd pull /sdcard/dot-ui.xml "$tmp/ui.xml" >/dev/null 2>&1; then
      if positions="$(python "$GITHUB_WORKSPACE/ci/visible-node.py" "$tmp/ui.xml" "$pkg" "$mode" "$label")"; then
        if [[ "$mode" = tap ]]; then
           read -r px py <<<"$positions"; adb_cmd shell input tap "$px" "$py" || return 1
        fi
        printf 'Verified onscreen: %s\n' "$label"
        return 0
      fi
    fi
    sleep 2
  done
  printf 'Missing visible element in %s: %s\n' "$pkg" "$label" >&2
  adb_cmd shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -5 >&2 || true
  if [[ -s "$tmp/ui.xml" ]]; then
    python -c 'import sys,xml.etree.ElementTree as ET; ns=list(ET.parse(sys.argv[1]).iter("node")); print("Packages in synthetic AVD:",sorted({n.get("package","") for n in ns})); print("Expected app controls:",[(n.get("resource-id"), n.get("text")) for n in ns if n.get("package")==sys.argv[2] and (n.get("text") or n.get("resource-id"))][:24])' "$tmp/ui.xml" "$pkg" >&2 || true
  fi
  adb_cmd logcat -d -b crash -t 25 >&2 || true
  return 1
}

launch() {
 local apk="$1" pkg="$2" component="$3" startlog
 adb_cmd install "$apk" || return 1
 rm -f "$tmp/ui.xml"
 adb_cmd shell input keyevent KEYCODE_WAKEUP || return 1
 adb_cmd shell wm dismiss-keyguard || return 1
 startlog="$(adb_cmd shell am start -W -S -n "$pkg/$component")" || return 1
 printf '%s\n' "$startlog"
 grep -Fq 'Status: ok' <<<"$startlog" || { printf '%s\n' "$startlog"; return 1; }
 adb_cmd shell pidof "$pkg" | grep -Eq '[0-9]+' || return 1
}
check_road() {
 local pkg='it.roadpilot.cloudroutingdev'
 launch "$1" "$pkg" 'it.roadpilot.MainActivity' || return 1
 ui visible ROADPILOT "$pkg" || return 1
 ui visible 'Attiva posizione' "$pkg" || return 1
 ui visible 'Previsioni non disponibili' "$pkg" || return 1
 ui tap 'Mostra esempio meteo' "$pkg" || return 1
 ui visible 'DATI DIMOSTRATIVI · non usare per decidere il viaggio' "$pkg" || return 1
 adb_cmd shell cmd package query-services --brief -a androidx.car.app.CarAppService -c androidx.car.app.category.NAVIGATION -p "$pkg" |
   grep -F 'it.roadpilot.car.RoadPilotCarAppService' || return 1
}
check_ev() {
 local pkg='it.evoluzione.app.zeppcheck'
 launch "$1" "$pkg" 'it.evoluzione.app.dev.MainActivity' || return 1
 ui visible Allenamenti "$pkg" || return 1
 ui tap 'Inizia Cardio' "$pkg" || return 1
 ui visible Dimagrimento "$pkg" || return 1
 ui tap Inizia "$pkg" || return 1
 ui visible 'Termina Cardio' "$pkg" || return 1
 ui tap 'Termina Cardio' "$pkg" || return 1
 ui visible 'Cardio · Dimagrimento' "$pkg" || return 1
 ui visible 'Lettura Fitbit a fine seduta: disattivata' "$pkg" || return 1
 ui tap 'Attiva lettura automatica' "$pkg" || return 1
 ui tap 'Attiva' "$pkg" || return 1
 ui visible 'Lettura Fitbit a fine seduta: attiva' "$pkg" || return 1
 ui tap 'Disattiva lettura automatica' "$pkg" || return 1
 ui visible 'Lettura Fitbit a fine seduta: disattivata' "$pkg" || return 1
 ui tap 'Torna allo storico' "$pkg" || return 1
 ui tap 'Torna ad Allenamenti' "$pkg" || return 1
 ui tap 'Inizia Pesi' "$pkg" || return 1
 ui visible 'Pesi · Ipertrofia' "$pkg" || return 1
 ui tap 'Termina Pesi' "$pkg" || return 1
 ui visible 'Pesi · Ipertrofia' "$pkg" || return 1
 ui visible 'Calorie attive stimate' "$pkg" || return 1
 ui visible 'Battito Fitbit non ancora letto per questa seduta.' "$pkg" || return 1
 ui tap 'Torna allo storico' "$pkg" || return 1
 ui tap 'Torna ad Allenamenti' "$pkg" || return 1
 ui tap 'Le mie schede' "$pkg" || return 1
 ui visible 'Allega foto o screenshot' "$pkg" || return 1
 ui visible 'Allega un PDF' "$pkg" || return 1
}
result=0
if check_ev "$1"; then echo 'PASS EVOLUZIONE: standalone cardio and weights, optional plan and reversible Fitbit opt-in'; else
 echo '::error::FAIL EVOLUZIONE virtual Android workout smoke test'; result=1
fi
if check_road "$2"; then echo 'PASS Road Pilot: launcher, no GPS state, car service registered'; else
 echo '::error::FAIL Road Pilot virtual Android launcher/service test'; result=1
fi
if [[ -n "${3:-}" ]]; then
  test_component='it.evoluzione.app.zeppcheck.test/androidx.test.runner.AndroidJUnitRunner'
  adb_cmd install -t "$3" || exit 1
  report="$tmp/evoluzione-ocr-tests.out"
  if timeout 160s adb -s "$serial" shell am instrument -w -e class it.evoluzione.app.dev.WorkoutDocumentImportTest,it.evoluzione.app.dev.FitbitWindowOnDeviceTest,it.evoluzione.app.dev.WorkoutEnergyEstimateTest,it.evoluzione.app.dev.ZeppScaleWeightReaderTest,it.evoluzione.app.dev.WorkoutEnergyAutofillPolicyTest "$test_component" >"$report" &&
     grep -Fq 'OK (12 tests)' "$report"; then
    cat "$report"
    echo 'PASS EVOLUZIONE: OCR, Fitbit window, measured coverage and foreground retries'
  else
    cat "$report"
    echo '::error::FAIL EVOLUZIONE synthetic OCR instrumentation'
    result=1
  fi
fi
if [[ -n "${4:-}" ]]; then
  test_component='it.roadpilot.cloudroutingdev.test/androidx.test.runner.AndroidJUnitRunner'
  adb_cmd install -t "$4" || exit 1
  report="$tmp/road-brouter-tests.out"
  if timeout 160s adb -s "$serial" shell am instrument -w -e class it.roadpilot.preview.BRouterOnDeviceTest,it.roadpilot.preview.RoutePositionEvidenceTest,it.roadpilot.car.RoadPilotHostValidatorTest,it.roadpilot.ui.WeatherOutlookTest,it.roadpilot.ui.OpenMeteoForecastTest,it.roadpilot.car.RoadWeatherPaneTest,it.roadpilot.ui.DpcBulletinDevTest,it.roadpilot.car.VehicleHostValueTest "$test_component" >"$report" &&
     grep -Fq 'OK (39 tests)' "$report"; then
    cat "$report"
    echo 'PASS Road Pilot: OSM route, validated atomic offline pack install, AndroidX simulated car host, forecast display rules, and bulletin checks, and vehicle field validation'
  else
    cat "$report"
    echo '::error::FAIL Road Pilot public offline routing instrumentation'
    result=1
  fi
fi
if [[ -n "${6:-}" && "$result" = 0 ]]; then
  pkg='it.roadpilot.cloudroutingdev'
  [[ "$serial" = emulator-5554 ]] || exit 1
  adb_cmd install -r "$6" || exit 1
  # The smoke runner has no physical USB device or personal profile.
  adb_cmd shell am start -W -S -n "$pkg/it.roadpilot.MainActivity"
  ui tap 'Impostazioni' "$pkg" || exit 1
  ui tap 'Scegli mappa offline' "$pkg" || exit 1
  picker_seen=0
  for attempt in 1 2 3 4 5; do
    if adb_cmd shell dumpsys window | grep -Ei 'mCurrentFocus=.*(documentsui.*(Pick|Files)Activity|android.*ResolverActivity)'; then
      picker_seen=1
      break
    fi
    sleep 1
  done
  [[ "$picker_seen" = 1 ]] || { echo '::error::Android ZIP picker did not open'; exit 1; }
  adb_cmd shell input keyevent KEYCODE_BACK
  ui visible 'Scegli mappa offline' "$pkg" || exit 1
  echo 'PASS Road Pilot: opens and cancels the real Android file picker'
  report="$tmp/road-imported-pack.out"
  if timeout 160s adb -s "$serial" shell am instrument -w -e class it.roadpilot.preview.StandaloneMapImportOnDeviceTest \
      it.roadpilot.cloudroutingdev.test/androidx.test.runner.AndroidJUnitRunner >"$report" &&
      grep -Fq 'OK (1 test)' "$report"; then
    cat "$report"
    echo 'PASS Road Pilot: trusted manifest alone, visible map selector, and external fixture import'
  else
    cat "$report"
    echo '::error::FAIL Road Pilot external map import'
    result=1
  fi
fi
if [[ -n "${5:-}" && "$result" = 0 ]]; then
  # Clear only synthetic app data so this independently verifies bundled provisioning.
  if [[ -n "${6:-}" ]]; then adb_cmd shell pm clear it.roadpilot.cloudroutingdev | grep -Fxq Success; fi
  # Replaces the disposable emulator copy only. Never run this script on a physical device.
  [[ "$serial" = emulator-5554 ]] || exit 1
  adb_cmd install -r "$5" || exit 1
  report="$tmp/road-runtime-pack.out"
  if timeout 160s adb -s "$serial" shell am instrument -w -e class it.roadpilot.preview.BundledMapOnDeviceTest \
      it.roadpilot.cloudroutingdev.test/androidx.test.runner.AndroidJUnitRunner >"$report" &&
      grep -Fq 'OK (1 test)' "$report"; then
    cat "$report"
    echo 'PASS Road Pilot: separately built fixture APK opens its packaged map without network or device GPS'
  else
    cat "$report"
    echo '::error::FAIL Road Pilot packaged map on the experimental host APK'
    result=1
  fi
fi
if [[ -n "${7:-}" && "$result" = 0 ]]; then
  [[ "$serial" = emulator-5554 && -s "${8:-}" ]] || exit 1
  pkg='it.roadpilot.cloudroutingdev'
  adb_cmd install -r "$7" || exit 1
  adb_cmd shell pm clear "$pkg" | grep -Fxq Success
  timeout 90s adb -s "$serial" exec-in "run-as $pkg sh -c 'mkdir -p cache && cat > cache/public-verona-qa.zip'" <"$8"
  report="$tmp/road-verona-pack.out"
  if timeout 160s adb -s "$serial" shell am instrument -w -e class it.roadpilot.preview.VeronaMapOnDeviceTest \
      it.roadpilot.cloudroutingdev.test/androidx.test.runner.AndroidJUnitRunner >"$report" &&
      grep -Fq 'OK (1 test)' "$report"; then
    cat "$report"
    echo 'PASS Road Pilot: Verona external map imported, offline route and frame rendered'
  else
    cat "$report"
    echo '::error::FAIL Road Pilot Verona offline map on Android'
    result=1
  fi
fi
if [[ -n "${9:-}" && "$result" = 0 ]]; then
  [[ "$serial" = emulator-5554 && -s "$9" ]] || exit 1
  pkg='it.roadpilot.cloudroutingdev.weathertest'
  # Only after all offline smoke checks. No location permission, accounts, or actual journeys.
  adb_cmd shell svc wifi enable
  sleep 6
  if launch "$9" "$pkg" 'it.roadpilot.MainActivity' &&
     ui visible 'Previsioni non disponibili' "$pkg" &&
     ui tap Firenze "$pkg" &&
     ui visible 'Fonte: Open-Meteo · Firenze' "$pkg"; then
    echo 'PASS Road Pilot weather DEV: public Florence forecast displayed after explicit tap'
  else
    echo '::error::FAIL Road Pilot weather DEV live forecast canary; inspect app or upstream availability'
    result=1
  fi
  adb_cmd shell svc wifi disable
fi
if [[ -n "${10:-}" && "$result" = 0 ]]; then
  [[ "$serial" = emulator-5554 && -s "${10}" ]] || exit 1
  pkg='it.roadpilot.cloudroutingdev.weathercarqa'
  adb_cmd install "${10}" || exit 1
  if adb_cmd shell cmd package query-services --brief -a androidx.car.app.CarAppService -c androidx.car.app.category.WEATHER -p "$pkg" |
       grep -F 'it.roadpilot.car.RoadWeatherCarAppService' &&
     ! adb_cmd shell cmd package query-services --brief -a androidx.car.app.CarAppService -c androidx.car.app.category.NAVIGATION -p "$pkg" |
       grep -F "$pkg/"; then
    echo 'PASS Road Pilot WEATHER QA: runtime advertises only the weather projection service'
  else
    echo '::error::FAIL Road Pilot WEATHER QA package resolution'
    result=1
  fi
fi
if [[ -n "${11:-}" && "$result" = 0 ]]; then
  [[ "$serial" = emulator-5554 && -s "${10:-}" && -s "${11}" ]] || exit 1
  pkg='it.roadpilot.cloudroutingdev.weathercarqa'
  adb_cmd install -t "${11}" || exit 1
  report="$tmp/road-dpc-live-test.out"
  adb_cmd shell svc wifi enable
  sleep 8
  if timeout 100s adb -s "$serial" shell am instrument -w -e class it.roadpilot.car.RoadDpcLiveQaTest "$pkg.test/androidx.test.runner.AndroidJUnitRunner" >"$report" &&
     grep -Fq 'OK (1 test)' "$report"; then
    echo 'PASS Road Pilot WEATHER QA: live DPC national bulletin fetched and displayed for the public fixed city'
  else
    cat "$report"
    echo '::error::FAIL Road Pilot WEATHER QA DPC canary; no public warning inferred'
    result=1
  fi
  adb_cmd shell svc wifi disable
fi
exit "$result"
