# ¿Desde cuándo?

App de Android para apuntar cuándo cambiaste algo y ver cuánto tiempo lleva. Una pantalla, sin
cuentas, sin internet y sin copia en la nube: los datos se quedan en el móvil.

Es mi app personal. La publico por si a alguien le sirve, no es un producto: no tiene hoja de ruta,
ni soporte, ni analíticas.

[English version](README.md)

## Capturas

La lista, en tema claro y en tema oscuro:

<img src="docs/capturas/lista-claro.png" width="240" alt="Lista en tema claro"> <img src="docs/capturas/lista-oscuro.png" width="240" alt="Lista en tema oscuro">

El menú y el alta de un seguimiento:

<img src="docs/capturas/menu.png" width="240" alt="Menú"> <img src="docs/capturas/nuevo-seguimiento.png" width="240" alt="Nuevo seguimiento">

## Qué hace

- Lista de seguimientos con el tiempo transcurrido en días, horas y minutos.
- Alta con nombre, fecha de inicio (ahora o anterior, nunca futura) y aviso opcional.
- Reiniciar el contador, editar y borrar, con confirmación.
- Aviso por seguimiento: te avisa cuando llega a los días que elijas.
- Tema claro, oscuro o el del móvil, a elegir en el menú.
- En inglés y en español. El inglés es el idioma base, así que un móvil en cualquier otro idioma la
  abre en inglés; en Android 13 o superior el menú tiene un ajuste de idioma con Sistema, English y
  Español.

## Instalación

1. Descarga el APK de la última versión (Releases).
2. Ábrelo en el móvil y acepta instalar desde esa fuente.
3. Instala.

Android 8 o superior. No hace falta cuenta ni conexión.

## Permisos

- Notificaciones: para los avisos. Se pide en Android 13 o superior, al activar el primer aviso.
- Reinicio del móvil: para volver a programar los avisos al encenderlo.

## El aviso

Suena cuando el contador llega a los días que pusiste, una sola vez por ciclo; reiniciar el contador,
cambiar la fecha o cambiar los días lo vuelve a armar. No es exacto: Android puede retrasarlo unos
minutos, sobre todo con el móvil en reposo profundo.

## Exportar e importar

Exporta e importa todos los seguimientos en un XML, para pasarlos a otro móvil o guardar una copia.

## Compilar

Necesita un JDK 17 y las build-tools 35 de Android; `build.sh` lo hace todo sin Gradle:
`ANDROID_SDK=/ruta/al/sdk JAVA_HOME=/ruta/al/jdk17 ./build.sh`.

## Licencia

MIT. Ver [LICENSE](LICENSE).

Si haces un fork, escríbeme por aquí (abre un issue), me hará ilusión.
