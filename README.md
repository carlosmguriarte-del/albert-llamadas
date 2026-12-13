# Albert_Llamadas

App Android para que una persona que no sabe leer pueda llamar tocando la foto de un familiar.

- Widget en la pantalla de inicio con 4 o 6 fotos grandes.
- Al tocar una foto se abre una ventana con la foto, la voz dice "¿Deseas llamar a …?" y hay dos botones grandes: verde (llamar) encima del rojo (cancelar).
- La llamada se hace con la app normal del teléfono.

## Ajustes (rueda dentada arriba a la izquierda, o mantener presionada una foto 5 segundos)

Todo se puede activar o desactivar:

- 4 o 6 cuadros, contactos, fotos, colores y cuadro de emergencia (borde rojo).
- Frase de confirmación editable (`{nombre}` se reemplaza por el nombre).
- Voz grabada por un familiar para cada contacto.
- Velocidad y volumen de la voz.
- Repetir el nombre al tocar la foto.
- Cierre automático de la ventana (segundos elegibles).
- Vibración al tocar los botones.
- Llamadas perdidas marcadas en la foto y aviso "Rosa te llamó".
- Altavoz al llamar.
- Actualizaciones automáticas desde las versiones publicadas en este repositorio.

## Compilación

GitHub Actions compila el APK en cada cambio a `main` y lo publica en **Releases**.
El repositorio es público, así que los minutos de GitHub Actions son gratis.

Secretos necesarios (Settings > Secrets and variables > Actions):

- `KEYSTORE_BASE64`: la llave de firma en base64.
- `KEYSTORE_PASSWORD`: la contraseña de la llave.

La llave nunca se sube al repositorio.
