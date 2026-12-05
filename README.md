# Lunamia Gestión

App Android para la persona que administra la tienda Lunamia. Muestra los pedidos guardados en Firestore con los datos de la clienta (nombre, RUT, correo, teléfono), la dirección de envío, los productos y el monto pagado. Desde cada pedido se puede copiar los datos de envío, escribir un correo ya redactado, abrir WhatsApp, llamar o compartir el pedido.

## Cómo funciona el acceso

La app no pide usuario ni contraseña. La primera vez que se abre, se conecta a Firebase con una cuenta anónima que queda guardada en el teléfono. Ese código identifica al teléfono, y las reglas de Firestore solo dejan leer los pedidos a los códigos autorizados.

1. En la consola de Firebase, activa **Authentication → Método de acceso → Anónimo**.
2. Instala la app y ábrela. Va a mostrar "Este teléfono aún no está autorizado" y un código.
3. Toca **Copiar código** y pégalo en las reglas de Firestore (ver abajo). Publica las reglas.
4. En la app, toca **Reintentar**.

Si se desinstala la app o se borran sus datos, el teléfono recibe un código nuevo y hay que repetir el paso 3.

## Reglas de Firestore

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isAdminPhone() {
      return request.auth != null && request.auth.uid in [
        "PEGA_AQUI_EL_CODIGO_DEL_TELEFONO"
      ];
    }
    match /orders/{orderId} {
      allow read: if isAdminPhone();
    }
    match /{document=**} {
      allow read, write: if false;
    }
  }
}
```

La app solo lee. Los cambios de estado se siguen haciendo en el editor de la tienda, para que Django guarde el historial y envíe los correos a la clienta.

## Compilar

Cada push a la rama `app-gestion` compila el APK con GitHub Actions (pestaña **Actions → Compilar APK → Artifacts**).

Para que las actualizaciones se instalen encima sin desinstalar, el APK debe firmarse siempre con la misma clave. Si en **Settings → Secrets and variables → Actions** existen estos secrets, el workflow los usa:

- `SIGNING_KEYSTORE_BASE64`: el archivo `.jks` en base64
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

Si no existen, el APK se firma con una clave de prueba distinta en cada compilación.

Para compilar en tu PC: abre la carpeta en Android Studio y usa **Build → Build APK(s)**.
