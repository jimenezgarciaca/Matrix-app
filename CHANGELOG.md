# Cambios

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
