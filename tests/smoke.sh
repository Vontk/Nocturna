#!/bin/bash
set -eu
mkdir -p screenshots
trap 'adb logcat -b crash -d' EXIT
adb shell getprop ro.product.cpu.abilist
adb install -g anterior.apk
open_app() {
  adb shell am start -W -n ar.noche.notas/.Main
  sleep 2
}
capture() {
  adb exec-out screencap -p > "screenshots/$1.png"
  adb shell uiautomator dump /sdcard/window.xml >/dev/null
  adb exec-out cat /sdcard/window.xml > "screenshots/$1.xml"
}
tap() {
  position=$(python3 - "$1" "$2" <<'PY'
import re,sys,xml.etree.ElementTree as ET
for e in ET.parse('screenshots/'+sys.argv[1]+'.xml').iter('node'):
    if sys.argv[2].lower() in e.get('text','').lower():
        a,b,c,d=map(int,re.findall(r'\d+',e.get('bounds')))
        print((a+c)//2,(b+d)//2)
        break
else: raise SystemExit('No se encontró '+sys.argv[2])
PY
)
  adb shell input tap $position
  sleep 2
}
open_app
capture anterior
tap anterior 'Un toque'
adb shell input tap 450 850
sleep 4
adb shell input tap 450 850
sleep 2
adb shell am force-stop ar.noche.notas
adb install -r -g Nocturna.apk
open_app
capture inicio
tap inicio 'Nota 20'
capture nota
tap nota 'Transcribir'
sleep 10
capture texto
adb shell pidof ar.noche.notas
grep -q 'Transcripción' screenshots/texto.xml
