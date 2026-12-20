#!/bin/bash
set -eu
mkdir -p screenshots
trap 'adb logcat -b crash -d; adb logcat -d -s MediaRecorder MediaProvider AudioRecord Nocturna | tail -45' EXIT
adb shell getprop ro.product.cpu.abilist
adb shell settings put system screen_off_timeout 600000
adb shell settings put global hide_error_dialogs 1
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
    if e.get('text','').lower().startswith(sys.argv[2].lower()):
        a,b,c,d=map(int,re.findall(r'\d+',e.get('bounds')))
        print((a+c)//2,(b+d)//2)
        break
else: raise SystemExit('No se encontró '+sys.argv[2])
PY
)
  if [ "${3:-}" = long ]; then adb shell input swipe $position $position 900; else adb shell input tap $position; fi
  # uiautomator waits for idle. A short recording would finish before its XML dump.
  if [ "${3:-}" = playback ]; then
    sleep 1.6
    adb exec-out screencap -p >screenshots/reproduciendo.png
    adb shell input tap $position
  fi
  sleep 2
}
open_app
capture anterior
if grep -q 'Pixel Launcher' screenshots/anterior.xml; then
  tap anterior 'Wait'
  capture anterior
fi
tap anterior 'Un toque'
adb shell input tap 450 850
sleep 4
adb shell input tap 450 850
sleep 2
adb shell ls -la /sdcard/Recordings/Nocturna
adb shell am force-stop ar.noche.notas
# Use synthetic Spanish audio instead of the emulator's silent microphone.
adb push tests/prueba.m4a /data/local/tmp/prueba.m4a
adb shell 'for file in /sdcard/Recordings/Nocturna/*.m4a; do cat /data/local/tmp/prueba.m4a > "$file"; done'
adb install -r -g Nocturna.apk
open_app
capture inicio
tap inicio 'Nota de las'
capture nota
grep -q 'text="Reproducir"' screenshots/nota.xml
grep -q '0:00   /' screenshots/nota.xml
tap nota 'Reproducir' playback
capture manual
grep -q 'text="Reproducir"' screenshots/manual.xml
grep -Eq '0:0[1-5]   /' screenshots/manual.xml
tap manual 'Transcribir'
capture modos
tap modos "En la web"
capture permiso
tap permiso "Cancelar"
capture sinenvio
grep -q "Reproducir" screenshots/sinenvio.xml
tap sinenvio "Transcribir"
capture modos
tap modos 'Rápida'
for attempt in {1..24}; do
  sleep 5
  capture texto
  if ! grep -q "Transcribiendo" screenshots/texto.xml; then break; fi
done
adb shell pidof ar.noche.notas
grep -q 'Copiar texto' screenshots/texto.xml
adb shell input keyevent KEYCODE_BACK
sleep 2
capture biblioteca
tap biblioteca 'Grabar'
capture grabando
tap grabando 'Detener y guardar'
capture guardado
test "$(grep -o 'text="Nota de las' screenshots/guardado.xml | wc -l)" -ge 2
adb shell cmd uimode night yes
sleep 2
capture oscuro
tap oscuro 'Nota de las' long
capture opciones
tap opciones 'Cambiar nombre'
capture nombre
tap nombre 'Nota de las'
adb shell input keyevent KEYCODE_MOVE_END
adb shell input text Prueba
adb shell input keyevent KEYCODE_BACK
sleep 1
capture cambiar
tap cambiar 'Guardar'
capture editado
grep -q Prueba screenshots/editado.xml
tap editado 'Nota de las' long
capture opciones2
tap opciones2 'Eliminar grabación'
capture confirmar
tap confirmar 'Eliminar'
capture borrado
test "$(grep -o 'text="Nota de las' screenshots/borrado.xml | wc -l)" -eq 1
! grep -q Prueba screenshots/borrado.xml
tap borrado 'Nota de las'
capture reabierta
grep -q 'text="Reproducir"' screenshots/reabierta.xml
grep -q '0:00   /' screenshots/reabierta.xml
tap reabierta '+5 s'
capture salto
grep -q 'text="Reproducir"' screenshots/salto.xml
tap salto 'Transcribir'
capture elegir
if [ "${QUICK:-0}" = 1 ]; then exit 0; fi
tap elegir 'Mayor precisión'
for attempt in {1..85}; do
  sleep 7
  capture turbo
  if grep -q "Copiar texto" screenshots/turbo.xml && ! grep -q "Transcribiendo" screenshots/turbo.xml; then break; fi
done
grep -qi 'lunes' screenshots/turbo.xml
grep -q 'Copiar texto' screenshots/turbo.xml
grep -q 'text="Reproducir"' screenshots/turbo.xml
adb shell input keyevent KEYCODE_BACK
sleep 2
capture final
tap final 'Noche'
capture noche
tap noche 'Un toque'
adb shell input swipe 450 850 450 850 1000
sleep 1
capture salida
grep -q 'Grabar' screenshots/salida.xml
