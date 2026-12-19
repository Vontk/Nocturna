# Nocturna

## Instalación con Obtainium

En **Añadir aplicación**, pegá `https://github.com/Vontk/Nocturna` y confirmá. Para instalar sin Obtainium, descargá [Nocturna.apk](https://github.com/Vontk/Nocturna/releases/latest/download/Nocturna.apk). Requiere Android 14 o posterior.

## Uso

Instalá Nocturna.apk desde Archivos, permití el micrófono mientras se usa la app y las notificaciones para poder guardar desde el aviso. En GrapheneOS verificá que esté habilitado el acceso global al micrófono. Probá primero con una nota de diez segundos y escuchala en Recordings/Nocturna. La confirmación indica que se guardó el archivo, no garantiza que tenga sonido.

En Bajo consumo dejá la app al frente. Esperá al apagado automático o pulsá encendido. Para cada acción despertá el equipo y tocá la superficie negra. Si aparece el bloqueo del sistema, desbloqueá y volvé a la app. En Un toque la pantalla sigue encendida y el bloqueo automático puede quedar suspendido. Mantené pulsado para salir. El indicador de privacidad del sistema puede verse. Los ajustes de vibración o No molestar pueden silenciar las señales. Esperá medio segundo después del pulso inicial y dejá pasar al menos un segundo antes de parar. Dos pulsos confirman guardado y tres indican error. Límite de cinco minutos por nota. Salir con Inicio no detiene una grabación, usá Guardar en la notificación.

Los M4A quedan en almacenamiento compartido, accesibles a otras apps con permiso de audio y pueden sobrevivir a la desinstalación. Nocturna no solicita Internet. El servicio de micrófono solo se inicia al pedir una nota. No hay sondeo ni bloqueo explícito de CPU.

## Compilación
En Linux con JDK 17, Android SDK Platform 35 y Build Tools 35.0.0, definí JAVA_HOME y ANDROID_HOME. Definí KEYSTORE con la ruta a tu almacén de firma y KEYPASS con su contraseña, igual a la de la clave. Ejecutá bash build.sh. La clave original no se incluye. Con otra firma hace falta desinstalar la versión anterior.
