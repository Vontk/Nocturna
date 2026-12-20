# Nocturna

<img src="docs/oscuro.png" width="260" alt="Biblioteca en tema oscuro"> <img src="docs/opciones.png" width="260" alt="Opciones de una nota"> <img src="docs/nota.png" width="260" alt="Reproductor y transcripción">

## Instalación con Obtainium

En **Añadir aplicación**, pegá `https://github.com/Vontk/Nocturna` y confirmá. Para instalar sin Obtainium, descargá [Nocturna.apk](https://github.com/Vontk/Nocturna/releases/latest/download/Nocturna.apk). Requiere Android 14 o posterior en ARM64.

## Biblioteca y transcripción

Tocá **Grabar** para iniciar una nota sin activar el modo nocturno. Tocá **Detener y guardar** para verla en la lista.

Actualizá sin desinstalar para mantener acceso a tus notas. En **Grabaciones**, tocá una fila para abrir el reproductor. Si falta un audio, tocá **Abrir audio** y elegí uno o varios archivos de Recordings/Nocturna. Se vinculan mediante el selector de Android y quedan en su ubicación original. Nocturna no pide acceso general a la música. El título nuevo es interno. Al compartir se envía el archivo con su nombre original.

Mantené pulsada cualquier nota o tocá **⋮** en la lista o en el reproductor. Podés cambiarle el nombre, compartirla, destacarla o eliminarla. El borrado con confirmación es permanente para las grabaciones propias. Los archivos vinculados se pueden quitar de la lista sin borrar el original. Ambas acciones quitan el texto asociado. Buscá palabras en el título o la transcripción desde el campo de búsqueda.

### En la web

**Probar sin clave** llama a la [demo pública de Whisper Large V3](https://huggingface.co/spaces/hf-audio/whisper-large-v3) después de confirmar. Sube el archivo completo a Hugging Face. No uses esta opción con audios sensibles. Es experimental y depende de las cuotas y la disponibilidad de GPU. En las pruebas, la cola agotó el tiempo de espera sin asignar GPU. Si falla, la app conserva el texto previo y no reintenta el envío.

**Groq con clave** es opcional. Creá una [clave personal](https://console.groq.com/keys) del plan gratuito e ingresala en el cuadro de Nocturna. Habilitá el permiso de red en GrapheneOS si querés usar esta opción. Cada vez que confirmás **Enviar**, se envía el archivo completo, incluidos sus posibles metadatos, por HTTPS a [Groq](https://console.groq.com/docs/speech-to-text) para procesarlo con Whisper Large V3 en español. Límite de la app de 24 MB. Consultá las [cuotas gratuitas](https://console.groq.com/docs/rate-limits) y el [tratamiento de datos](https://console.groq.com/docs/your-data) antes de enviar material sensible. Un plan de pago puede generar cargos.

La clave se conserva en memoria durante la sesión. Tocá **Olvidar clave de Groq** para quitarla. El texto anterior se reemplaza solo cuando llega una transcripción nueva con contenido. No hay sincronización automática.

### En el teléfono

**Descargar Turbo** obtiene [Whisper Large V3 Turbo Q5_0](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-large-v3-turbo-q5_0.bin) por HTTPS, verifica su tamaño y SHA-256 y lo guarda en la carpeta privada de Nocturna. Mantené la app abierta y dejá al menos 640 MB libres durante la descarga. Tocá **Usar Turbo** para transcribir en español, hasta cinco minutos por nota. El audio queda en el dispositivo. Se usan cuatro hilos y una ventana reducida en audios breves. El modelo requiere más memoria y energía que Tiny. **Quitar modelo** recupera 574 MB sin borrar audios ni textos.

**Transcribir con Tiny** usa [whisper.cpp](https://github.com/ggml-org/whisper.cpp) con el [modelo Tiny multilingüe Q5_1](https://huggingface.co/ggerganov/whisper.cpp) en español. El modelo ocupa unos 31 MiB y viene incluido para funcionar sin Internet. Se carga al pedir una transcripción y se libera al terminar. Procesa hasta cinco minutos con dos hilos. Mantené la app abierta mientras se genera el texto. Probá con voz clara. El ruido, los susurros y los silencios pueden causar omisiones o texto incorrecto.

Los títulos y las transcripciones quedan en los datos privados de la aplicación hasta que quites la nota, borres los datos de la app o desinstales. Eliminar el audio desde Archivos no borra la transcripción. La app copia el texto al portapapeles al seleccionar Copiar texto.

## Uso

Instalá Nocturna.apk desde Archivos, permití el micrófono mientras se usa la app y las notificaciones para poder guardar desde el aviso. En GrapheneOS verificá que esté habilitado el acceso global al micrófono. Probá primero con una nota de diez segundos y escuchala en Recordings/Nocturna. La confirmación indica que se guardó el archivo, no garantiza que tenga sonido.

En Bajo consumo dejá la app al frente. Esperá al apagado automático o pulsá encendido. Para cada acción despertá el equipo y tocá la superficie negra. Si aparece el bloqueo del sistema, desbloqueá y volvé a la app. En Un toque la pantalla sigue encendida y el bloqueo automático puede quedar suspendido. Mantené pulsado para salir. El indicador de privacidad del sistema puede verse. Los ajustes de vibración o No molestar pueden silenciar las señales. Esperá medio segundo después del pulso inicial y dejá pasar al menos un segundo antes de parar. Dos pulsos confirman guardado y tres indican error. Límite de cinco minutos por nota. Salir con Inicio no detiene una grabación, usá Guardar en la notificación.

Los M4A quedan en almacenamiento compartido, accesibles a otras apps con permiso de audio y pueden sobrevivir a la desinstalación. La descarga opcional de Turbo y las dos opciones web necesitan permiso de red. La grabación y la transcripción local funcionan sin conexión. El servicio de micrófono solo se inicia al pedir una nota. No hay sondeo ni bloqueo explícito de CPU.

## Compilación

Usá Linux x86_64, JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Android NDK r28 o posterior, CMake, Git, Make y curl. Definí JAVA_HOME, ANDROID_HOME y ANDROID_NDK_HOME. Ejecutá `bash native/build.sh` para crear la biblioteca ARM64. El script descarga la revisión fijada de whisper.cpp.

Definí KEYSTORE con la ruta a tu almacén de firma y KEYPASS con su contraseña, igual a la de la clave. Ejecutá `bash build.sh`. El modelo se descarga al compilar y se comprueba con SHA-256. La clave original no se incluye. El APK incorpora las licencias MIT de Whisper y whisper.cpp en assets.

La prueba de actualización en Android 15 usa un audio de prueba generado con eSpeak NG en español. El archivo de prueba queda fuera del APK.
