# Nocturna

Grabadora de voz para Android 14 o posterior en ARM64. Los dos modelos de transcripción local ya vienen en el APK.

<img src="docs/oscuro.png" width="240" alt="Biblioteca en tema oscuro"> <img src="docs/nota.png" width="240" alt="Reproductor en pausa"> <img src="docs/modos.png" width="240" alt="Selección de transcripción">

## Instalar o actualizar

Agregá `https://github.com/Vontk/Nocturna` como fuente de GitHub en Obtainium o descargá el [APK firmado](https://github.com/Vontk/Nocturna/releases/latest/download/Nocturna.apk). Son unos 581 MiB. Instalá sobre la versión anterior sin desinstalar. La firma conserva la identidad de la app y el acceso a las grabaciones propias. El APK reemplaza la descarga de Turbo de la versión 1.3.

## Grabar

**Grabar** muestra el tiempo y el nivel del micrófono. **Detener y guardar** agrega la nota a la biblioteca. La grabación se guarda automáticamente al llegar a cinco minutos. El aviso de Android también permite guardarla. Salir con Inicio no detiene la grabación.

**Noche** abre dos opciones. En **Bajo consumo**, despertá la pantalla antes de cada toque. En **Un toque**, la aplicación mantiene la pantalla negra y activa hasta ocho horas, lo que gasta más energía y puede impedir el bloqueo automático. Con el modo nocturno activo, otra persona con acceso físico puede iniciar una grabación. Mantené pulsada la pantalla o usá Atrás para guardar y salir.

- Un pulso indica que está por comenzar la grabación. Esperá medio segundo antes de hablar.
- Dos pulsos confirman que se guardó el archivo. Revisá el sonido antes de usarla por primera vez.
- Tres pulsos avisan de un error. Revisá los permisos, el interruptor global de micrófono y el espacio disponible. No molestar puede silenciar las vibraciones.

## Organizar y escuchar

Tocá una nota para abrirla en pausa. Usá **Reproducir**, la barra o los saltos de cinco segundos. Mantené pulsada una nota o tocá ⋮ para cambiar su nombre visible, destacarla, compartir el archivo original o eliminarla. Las notas propias se eliminan de forma permanente tras confirmar. Los audios vinculados se quitan de la biblioteca conservando el original.

El buscador incluye títulos y transcripciones. Si falta un audio, tocá el icono de importar de arriba a la derecha y seleccioná uno o más archivos en `Recordings/Nocturna`. Los M4A quedan en almacenamiento compartido y pueden sobrevivir a la desinstalación. Los textos y los nombres personalizados quedan en datos privados de la aplicación. Borrar desde Archivos no borra el texto privado.

## Transcribir

Abrí la grabación y pulsá **Transcribir**. Los dos modos locales funcionan sin conexión, sin clave y sin descargar nada desde la aplicación. Procesan audio en español con [whisper.cpp](https://github.com/ggml-org/whisper.cpp). Mantené abierta la app hasta terminar. Si ya hay texto, la nueva transcripción lo reemplaza solo si se obtiene un resultado no vacío. Los modelos pueden equivocarse, especialmente con ruido o voz baja.

| Opción | Motor | Uso |
|---|---|---|
| Mayor precisión | Whisper Large V3 Turbo Q5_0 | En el teléfono. Usa más memoria y batería. |
| Rápida | Whisper Tiny Q5_1 | En el teléfono. Consume menos recursos. |
| En la web | NoteTakers | Requiere permiso de red y confirmación por nota. |

La única opción web envía una copia WAV mono a 16 kHz mediante HTTPS a [NoteTakers](https://notetakers.vipresearch.ca/stt_docs.php). La copia contiene la voz y todo el sonido de la nota. Se omiten el título, la ruta y los metadatos del archivo original. Se solicita Qwen3 en español. El proveedor puede usar Whisper si el motor principal falla. La cuota publicada es de 10 solicitudes diarias por IP y puede cambiar. Consultá la [política del proveedor](https://notetakers.vipresearch.ca/privacy_policy.html) antes de enviar una nota. Elegí un modo local para contenido sensible. No hay envíos automáticos ni reintentos con otro proveedor.

## Construir y verificar

En Linux x86_64, instalá JDK 17, Python 3, Android SDK Platform 35, Build Tools 35.0.0, NDK r28 o posterior, CMake, Git y Make. Definí JAVA_HOME, ANDROID_HOME y ANDROID_NDK_HOME. Ejecutá `bash native/build.sh` para compilar la biblioteca ARM64. Configurá KEYSTORE y KEYPASS para tu almacén de firma, con la misma contraseña para el almacén y la clave. Ejecutá `bash build.sh`. La clave privada de distribución no se incluye.

El proceso verifica el SHA-256 de los [modelos de Whisper](https://huggingface.co/ggerganov/whisper.cpp). El APK incluye las licencias MIT en assets. Para evitar almacenar 606 MB de modelos en Git, `tools/signed-layout.gz` conserva el paquete firmado con ceros en los espacios de ambos modelos. `python3 tools/package.py restore` descarga las dos versiones fijadas, repone esos bytes y comprueba el resultado contra SHA256SUMS. Esto no requiere la clave privada. La distribución en Releases siempre contiene el APK completo.

Las pruebas en Android 15 usan grabaciones del emulador y una muestra sintética en español. La prueba web en el emulador cancela el envío para evitar tráfico de datos de voz desde CI.
