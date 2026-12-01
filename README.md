# Spec

App Android personal (uso local) para no perder lo que llega por WhatsApp:

- **Mensajes**: guarda el texto que llega por notificación. Si la otra persona lo borra en WhatsApp, tu copia queda en Spec.
- **Multimedia**: copia automáticamente las notas de voz, fotos y videos recibidos a un espacio propio, antes de que WhatsApp pueda borrarlos. Se listan por tipo, con nombre o número y fecha/hora.
- **Actualización**: Spec se actualiza desde la propia app (descarga el último APK publicado en GitHub Releases).

Todo queda **solo en el teléfono**. No usa cuentas ni inicio de sesión. Soporta WhatsApp y WhatsApp Business.

## Cómo funciona

- Los mensajes se capturan con un `NotificationListenerService` (lee las notificaciones del propio teléfono).
- La multimedia se copia con un `FileObserver` sobre `Android/media/com.whatsapp/.../Media`, dentro de un servicio en primer plano que sobrevive en segundo plano.

## Permisos necesarios (se piden dentro de la app)

1. Acceso a notificaciones
2. Acceso a todos los archivos (para leer la carpeta de WhatsApp)
3. Quitar optimización de batería (para que no se detenga)
4. Permiso para instalar apps (para la autoactualización)

## Compilar

El APK se compila solo en **GitHub Actions** (`.github/workflows/build.yml`) en cada push a `main`.
El resultado queda como artefacto `spec-apk` y como Release `latest` (archivo `spec.apk`) para descargar e instalar.

Stack: Kotlin · Jetpack Compose · SQLite · minSdk 29 · targetSdk 34.

## Limitaciones

- Los mensajes sólo se guardan si generaron notificación (chat no silenciado y no abierto en ese momento).
- La multimedia sólo se guarda si WhatsApp alcanzó a descargarla.
- No recupera fotos de "ver una sola vez" (WhatsApp lo bloquea a propósito).
