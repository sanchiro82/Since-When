# Reproducir este proyecto desde cero

El ZIP de fuentes trae todo lo necesario para volver a construir el APK sin Gradle. No trae ninguna
llave de firma: la firma es lo único que no se puede regenerar.

## Herramientas exactas

- JDK 17. Probado con Temurin 17.0.21.1:
  https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse?project=jdk
- Android build-tools 35.0.0: https://dl.google.com/android/repository/build-tools_r35_linux.zip
  (se descomprime en una carpeta llamada `android-15`)
- Android platform 35: https://dl.google.com/android/repository/platform-35_r02.zip
  (se descomprime en `android-35`; de ahí sale `android.jar`)
- Nada más: no hace falta Gradle, ni AndroidX, ni conexión a Google Play.

Estructura que espera `build.sh`:

    $ANDROID_SDK/android-15/{aapt2,d8,zipalign,apksigner}
    $ANDROID_SDK/android-35/android.jar
    $JAVA_HOME/bin/{javac,keytool}

## Construir

    ANDROID_SDK=/ruta/al/sdk JAVA_HOME=/ruta/al/jdk17 ./build.sh

Genera `desde-cuando-1.0.1.apk`, firmado con el keystore que se indique en `KEYSTORE` (y su contraseña
en `KEYSTORE_PASS_FILE`). Si no se indica ninguno, crea un keystore de ejemplo en `keystore/` para
que la compilación funcione en un clon recién descargado.

## Comprobaciones del APK

    $ANDROID_SDK/android-15/aapt2 dump badging desde-cuando-1.0.1.apk
    $ANDROID_SDK/android-15/apksigner verify --print-certs desde-cuando-1.0.1.apk

## Firma

La llave privada no está en el ZIP. Para publicar una actualización que se instale encima de la app
ya instalada hace falta esa misma llave. Si se pierde: desinstalar, instalar el APK nuevo e importar
el XML exportado desde la app. Los datos no se pierden, pero la app se reinstala.

## Pruebas

    javac -encoding UTF-8 -d build-test \
      src/com/sanchiz/seguimientos/{Tracker,Elapsed,TrackerXml,TrackerStore,ChipFlow,Avisos}.java \
      tests/CoreTests.java tests/AvisoTests.java tests/legacy/com/sanchiz/seguimientos/legacy/*.java
    java -cp build-test CoreTests
    java -cp build-test AvisoTests

Formato del tiempo, XML de ida y vuelta, lectura de otros formatos, duplicados, errores, entidades
externas bloqueadas, guardado en disco, reparto de botones en filas, todo el comportamiento de los
avisos y la elección de tema claro u oscuro.

Este entorno no tiene móvil ni emulador: nada de lo que hace Android se ha visto funcionando en
pantalla (notificación, diálogo de permiso, reinicio del teléfono, reposo profundo y aspecto real de
la interfaz).
