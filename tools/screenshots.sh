#!/usr/bin/env bash
# Screenshots για το README, σε emulator (καλείται από το .github/workflows/screenshots.yml).
set -x
PKG=app.motonav
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots

adb install -r "$APK"
adb shell settings put global hide_error_dialogs 1 || true
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS RECORD_AUDIO; do
  adb shell pm grant $PKG android.permission.$p || true
done
adb shell settings put secure location_mode 3 || true
adb shell cmd location set-location-enabled true || true

# geo LON LAT: δίνει θέση μερικές φορές (για τον fused provider).
geo() { for i in 1 2 3 4 5; do adb emu geo fix "$1" "$2"; sleep 1; done; }

LON=23.7348; LAT=37.9755
# shot NAME WAIT [extra args για το am start]· όσο περιμένει, δίνει θέση GPS κάθε δευτερόλεπτο.
shot() {
  local name=$1 wait=$2; shift 2
  adb shell am force-stop $PKG
  sleep 2
  adb shell am start -n $PKG/.MainActivity --ez sw_shot true --ei sw_accent 5 "$@"
  for i in $(seq 1 "$wait"); do adb emu geo fix "$LON" "$LAT" >/dev/null 2>&1; sleep 1; done
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
  sleep 2
  adb exec-out screencap -p > "shots/$name.png"
}

# Ελληνικά: πρώτο άνοιγμα αλλάζει τη γλώσσα, μετά ξανανοίγει κανονικά.
adb shell am start -n $PKG/.MainActivity --ez sw_shot true --es sw_lang el
sleep 10

ATH_LON=23.7348; ATH_LAT=37.9755


# Ρυθμίσεις: λίστα, Εμφάνιση, Χάρτης, Ειδοποιήσεις (ανεφοδιασμός).
shot 07-rythmiseis 12 --es sw_settings main
shot 08-emfanisi 12 --es sw_settings look
shot 09-xartis-rythmiseis 12 --es sw_settings map
shot 10-anefodiasmos-rythmiseis 12 --es sw_settings cameras --ei sw_range 180

# Διαδρομή Αθήνα → Καλαμάτα με σχεδιασμό ανεφοδιασμού (αυτονομία 180 km).
LON=$ATH_LON; LAT=$ATH_LAT
shot 03-diadromi 100 --ei sw_range 180 --es sw_dest "37.0389,22.1142,Καλαμάτα"

# Οριζόντια.
LON=$ATH_LON; LAT=$ATH_LAT
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
shot 05-orizontia 60
adb shell settings put system user_rotation 0

adb root || true; sleep 3; mkdir -p shots/tomb; adb pull /data/tombstones shots/tomb || true
adb logcat -d -b crash > shots/crash.txt 2>&1 || true
adb logcat -d | grep -E ' F |DEBUG|maplibre|AndroidRuntime|MotoNav' | tail -400 > shots/logcat.txt 2>&1 || true
ls -la shots
