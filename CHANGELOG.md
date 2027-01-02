# Cambios

## 0.13.1

- Corregido: no se podían eliminar mensajes ni retirar reacciones en salas de versiones antiguas de Matrix.
- Eliminar necesita conexión: si falla, se avisa del motivo y el mensaje se queda como estaba.

## 0.13.0

- Eliminar mensajes propios (texto, imágenes y archivos) desde el menú de pulsación larga, con confirmación. Se eliminan para todos, también sus ediciones.
- En la lista de conversaciones y en las citas, un mensaje eliminado aparece como «Mensaje eliminado».

## 0.12.0

- Charla aparece al compartir desde otras apps: texto, enlaces, fotos y archivos, de uno en uno o varios a la vez (hasta 30). Primero se elige la conversación y allí se revisa antes de enviar.

## 0.11.1

- Los menús y diálogos abiertos ya no quedan por encima de la pantalla de bloqueo.
- El buscador olvida los mensajes eliminados y solo acepta ediciones del autor del mensaje.
- Aviso al tocar un enlace cuyo texto muestra la dirección de otro sitio.
- Los nombres de archivo recibidos no pueden ocultar su extensión.
- Al cerrar sesión se cancelan las descargas en curso.
- Dependencias actualizadas.

## 0.11.0

- Reacciones: se ven bajo cada mensaje con su número (la propia, resaltada); tocar una la pone o la quita. Fila de seis emojis en el menú de pulsación larga, que ahora también sale en imágenes y archivos.
- Bloqueo con la huella o el bloqueo de pantalla del móvil al abrir la app y al volver tras un minuto fuera. La vista de apps recientes no muestra el contenido.
- Trixnity 5.13.0.

## 0.10.0

- Las conversaciones se muestran en cuanto hay mensajes para llenar la pantalla, sin esperar a cargar la página entera.
- El historial se carga sin pausas entre mensajes, al subir y al saltar a un resultado de la búsqueda.
- El buscador solo guarda los mensajes nuevos o cambiados.
- La descarga de historial no se detiene en cada mensaje que no se puede descifrar.

## 0.9.0

- Ajuste «Actualización» en el menú: «Al momento» (conexión permanente, con notificación fija) o «Cada 15 minutos».
- Con «Al momento», los avisos llegan según entran los mensajes, también tras reiniciar el móvil.
- Informe de diagnóstico accesible desde el menú, con tiempos de carga y retraso de los avisos.

## 0.8.1

- Aviso «Sin conexión a internet» o «Sin conexión con el servidor» bajo la cabecera, con el número de mensajes sin enviar en la conversación.

## 0.8.0

- Marcas en los mensajes propios: una cuando el servidor lo ha recibido y dos cuando lo han leído todos los demás.
- Editar mensajes propios de texto desde la pulsación larga; los editados muestran «editado» y el buscador usa el texto nuevo.
- Barra de carga mientras se sincroniza, se reconecta o se pide historial al servidor.

## 0.7.3

- Solo se baja al final por un mensaje propio si se ha enviado desde esta conversación en Charla; los enviados desde otro dispositivo, o en una sala con uno mismo, se tratan como recibidos.

## 0.7.2

- Un mensaje recibido ya no baja la conversación si se está leyendo el historial (con imágenes grandes, dos mensajes más arriba se tomaba como estar al final).

## 0.7.1

- Botón para bajar al último mensaje cuando se ha subido por el historial.
- Al enviar o recibir estando al final, la conversación baja hasta el mensaje nuevo (antes quedaba tapado por el campo de texto).

## 0.7.0

- Menciones: al escribir @ se proponen los miembros de la sala; el mencionado recibe aviso.
- Formato al escribir: **negrita**, *cursiva* o _cursiva_ y [texto](https://…).
- Formato recibido (negrita, cursiva, enlaces, listas) y menciones resaltadas; direcciones enlazadas.
- Buscador de mensajes en cada conversación y en la lista de salas, con índice local cifrado y descarga del historial anterior por sala.
- Al tocar una cita o un resultado se carga el historial hasta el mensaje.

## 0.6.0

- Enviar archivos (PDF, documentos…) desde el botón de adjuntar, hasta 50 MB o el límite del servidor si es menor.
- Archivos recibidos: se abren con la app que elija Android o se guardan donde se elija. Vídeos y audios se tratan como archivos.
- Progreso de subida de los archivos propios.
- Limpieza de la caché de medios (30 días o 500 MB) y de las copias de archivos abiertos (1 día).

## 0.5.0

- Imágenes decodificadas a su tamaño de uso: menos memoria y sin cierres con fotos muy grandes.
- Las imágenes abiertas en el visor no se guardan en disco.
- La clave de recuperación se escribe con teclado de contraseña (el teclado no la aprende).
- Al pedir abrir una sala desde fuera solo se abre si es una sala de la cuenta.
- Al cerrar sesión se vacía también la memoria de imágenes.
- CI: sin el token de GitHub guardado durante la compilación; las publicaciones no se cancelan a medias.
- Gradle 9.9.4, Android Gradle Plugin 9.5.3 y Kotlin 2.5.0.

## 0.4.0

- Responder a un mensaje deslizándolo hacia la derecha; la respuesta muestra el mensaje citado y, al tocarlo, se va a él.
- Conversación más compacta: menos interlineado, burbujas más anchas y la hora al final de la última línea.
- Al volver a una conversación aparece completa al instante, sin rellenarse mensaje a mensaje.
- No se muestran como mensajes las reacciones, las ediciones ni los mensajes borrados.

## 0.3.0

- Notificaciones de mensajes nuevos, una por sala, con sincronización periódica cada 15 minutos (Android la retrasa con el móvil en reposo).
- Al tocar una notificación se abre su sala; al abrir la sala se retira.
- Sin pantalla no queda una sincronización continua: solo la periódica.

## 0.2.0

- Imágenes en la conversación (también cifradas), con visor a pantalla completa y zoom.
- Envío de imágenes desde el selector del sistema, sin permisos de almacenamiento. Se reenvían en JPEG de 2560 px como máximo y sin metadatos (se quita la ubicación).

## 0.1.2

- Corregida la verificación con símbolos: la aceptación se cancelaba al cambiar la pantalla y la otra sesión se quedaba esperando.

## 0.1.1

- Informe de diagnóstico de la verificación, que se comparte desde la pantalla de verificación.

## 0.1.0

- Inicio de sesión con usuario y contraseña (solo https).
- Lista de salas con buscador, último mensaje y no leídos.
- Conversación de texto con burbujas, cifrada de extremo a extremo.
- Verificación de la sesión con otra sesión (símbolos) o con la clave de recuperación.
- Sesión y claves en una base de datos cifrada con el almacén de claves de Android.
