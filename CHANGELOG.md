# Cambios

## 1.4 — 18 de diciembre de 2026

- **El XML exportado se llama `since-when-AAAA-MM-DD.xml`**, como la app en inglés. El contenido y
  el formato no cambian, y lo exportado antes se importa igual: la importación no mira el nombre del
  fichero.
- **El nombre bajo el icono es «Since?» siempre**, en español y en inglés, como el resto del nombre
  de la app. La cabecera dentro de la app sigue bilingüe («Since When?» / «¿Desde cuándo?»), y el
  aviso que manda a los ajustes de notificaciones nombra la app como la ve el móvil.
- **Arreglo del selector de idioma.** Al elegir English en el menú, la pantalla se quedaba en el
  idioma anterior menos el contador, que se escribe al vuelo. Ahora la pantalla se vuelve a montar en
  cuanto el idioma nuevo está puesto, sin depender de que Android recree la actividad, y se refresca
  también el idioma de las fechas y los números.

## 1.3 — 18 de diciembre de 2026

- **Inglés y español.** El inglés pasa a ser el idioma base: un móvil en cualquier idioma que no sea
  español abre la app en inglés, y el móvil en español la abre en español. Se traduce todo: la
  pantalla, el nombre del lanzador («Since?» / «¿Desde?»), la cabecera («Since When?» / «¿Desde
  cuándo?»), los avisos, la pantalla «Acerca de» y los mensajes del XML.
- **Selector de idioma dentro de la app**, en Android 13 o superior: menú → Idioma, con Sistema,
  English y Español. El cambio se ve al momento y se recuerda.
- El formato y el nombre del archivo XML no cambian: lo exportado antes se importa igual.

## 1.0.1 — 16 de diciembre de 2026

- El texto de ayuda del campo de nombre ya no se corta: ahora dice «Nombre (por ejemplo, cepillo)».

## 1.0 — 16 de diciembre de 2026

Primera versión pública.

- Lista de seguimientos con el tiempo transcurrido en días, horas y minutos.
- Alta con nombre, fecha de inicio (ahora o anterior, nunca futura) y aviso opcional.
- Reiniciar el contador, editar y borrar, con confirmación.
- Aviso por seguimiento: avisa una sola vez por ciclo y se vuelve a armar al reiniciar el contador o
  cambiar la fecha o los días. Si el móvil estaba apagado a esa hora, avisa al encenderlo o al abrir
  la app. La alarma no es exacta: Android puede retrasarla unos minutos.
- Exportar e importar todos los seguimientos en un XML, para pasarlos a otro móvil o guardar copia.
- Tema claro, oscuro o el del sistema, a elegir en el menú y recordado entre arranques.
- Sin cuentas, sin internet y sin copia en la nube: los datos se quedan en el móvil.
- Firma nueva. Las pruebas privadas anteriores (1.1 y 1.2) no se instalan encima: exportar a XML,
  desinstalar, instalar esta e importar.

Las 1.1 y 1.2 fueron pruebas privadas antes de publicar; se quedan aquí como historial.

## 1.2 — 14 de diciembre de 2026

- **Aviso opcional por seguimiento.** Campo «Aviso (opcional)» en el diálogo de alta y edición: los
  días desde el inicio a los que avisar. Vacío es sin aviso; se aceptan de 1 a 3650 días. Avisa una
  sola vez por ciclo; reiniciar el contador, cambiar la fecha o cambiar los días lo vuelve a armar.
  Si el móvil estaba apagado, avisa al encenderlo o al abrir la app. Sin permiso de notificaciones
  no se pierde: queda pendiente y sale en cuanto se concede.
- **Tres nombres distintos:** lanzador «¿Desde?», cabecera «¿Desde cuándo?» y nombre sugerido al
  exportar «desde cuando-AAAA-MM-DD.xml».
- **Icono nuevo:** un calendario con un reloj dentro.

## 1.1 — 14 de diciembre de 2026

- Nombre «¿Desde cuándo?» en el lanzador y en la cabecera.
- Botones Editar / Reiniciar / Borrar separados, que bajan a otra fila si no caben (`ChipFlow`).
- El pie de pantalla ya no se corta en apaisado (insets a los cuatro lados).
- Firma nueva (la llave de la 1.0 privada se perdió). Por eso la 1.1 no se instala encima de ella.
