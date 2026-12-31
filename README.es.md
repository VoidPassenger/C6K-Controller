<div align="center">

<a href="README.md">English</a> &nbsp;·&nbsp; <a href="README.pt-BR.md">Português (Brasil)</a> &nbsp;·&nbsp; <strong>Español</strong>

# C6K Controller

[**Versión estable 3.0.0**](https://github.com/VoidPassenger/C6K-Controller/releases/tag/v3.0.0)

Mando a distancia para Android diseñado específicamente para el **TCL C6K de 2025**. La versión de 2026 aún no se ha probado.

**Android 9+** &nbsp;·&nbsp; **IR + Wi-Fi** &nbsp;·&nbsp; **Google TV**

[**Descargar APK**](https://github.com/VoidPassenger/C6K-Controller/releases/latest) &nbsp;·&nbsp; [Guía de compilación](docs/BUILD.md) &nbsp;·&nbsp; [GitHub Actions](https://github.com/VoidPassenger/C6K-Controller/actions/workflows/android.yml)

</div>

<table>
<tr>
<td align="center" width="25%"><strong>Mando</strong><br><br><a href="docs/screenshots/home.png"><img src="docs/screenshots/home.png" width="220" alt="Mando"></a></td>
<td align="center" width="25%"><strong>Aplicaciones</strong><br><br><a href="docs/screenshots/apps.png"><img src="docs/screenshots/apps.png" width="220" alt="Aplicaciones"></a></td>
<td align="center" width="25%"><strong>Ajustes</strong><br><br><a href="docs/screenshots/settings.png"><img src="docs/screenshots/settings.png" width="220" alt="Ajustes"></a></td>
<td align="center" width="25%"><strong>Notificación completa</strong><br><br><a href="docs/screenshots/notification.png"><img src="docs/screenshots/notification.png" width="220" alt="Notificación completa"></a></td>
</tr>
</table>

## Elige una conexión

Pulsa **Siguiente**. Puedes sincronizar con Google TV ahora o pulsar **Ahora no**. Usa el icono de conexión para cambiar entre infrarrojos y Wi-Fi.

El mando usa el idioma del móvil de forma predeterminada. Elige español, inglés, portugués de Brasil, francés o italiano en la [pantalla de bienvenida](docs/screenshots/welcome.png) o en **[Ajustes → Idioma](docs/screenshots/languages.png)**. Elige **Idioma del sistema** para volver al modo automático. Si no hay una traducción compatible, la aplicación usa inglés.

| | Infrarrojos | Wi-Fi |
| --- | --- | --- |
| Conexión | Apunta al televisor con un móvil que tenga emisor de infrarrojos. Es el modo inicial. | Conecta ambos dispositivos a la misma red. Selecciona el televisor o introduce su IP local. |
| Entradas y números | Las teclas **Entradas** y **123** abren los menús del televisor. | Elige la entrada por su nombre o usa el teclado numérico del móvil. |
| Aplicaciones | Usa los seis accesos directos con códigos IR propios. | Elige aplicaciones instaladas o introduce el nombre del paquete de Android. |
| Escritura | Usa el teclado en pantalla del televisor. | Selecciona un campo de texto en el televisor y escribe en el móvil. |

El modo Wi-Fi usa el protocolo MagiConnect en la red local y vuelve a conectarse al último televisor. Una pulsación corta del botón de encendido usa la conexión seleccionada. Para encender el televisor por Wi-Fi, la red debe seguir activa en reposo. La pulsación larga del botón de encendido siempre usa infrarrojos.

Si el router cambia la IP del televisor, el mando busca el mismo equipo en la red local y comprueba su identidad antes de enviar órdenes a la nueva dirección. Si la red bloquea la búsqueda, pulsa el icono de conexión, elige **Wi-Fi** e introduce la IP que aparece en el televisor. **Olvidar conexión Wi-Fi** elimina el televisor guardado y conserva la vinculación con Google TV, los accesos directos y los temas. Google TV comprueba por separado la clave guardada. Si la TV revoca el permiso, vuelve a vincularla.

### [Sincronizar mando](docs/screenshots/sync.png)

Conecta el móvil y el televisor a la misma red Wi-Fi. Elige tu TCL o introduce su IP. Escribe los seis caracteres que aparecen en la TV para **C6K Controller**. Para hacerlo después o cambiar de TV, abre **Ajustes → Sincronizar mando**. El móvil guarda la dirección y la huella de la clave pública de la TV. El código no se guarda.

- **Asistente de Google** envía la tecla de búsqueda por el servicio de mando de Google TV en ambos modos. En el mando IR estándar solo este botón requiere Wi-Fi. Los demás botones IR funcionan sin red. La conexión con la TV vinculada comienza al abrir el mando. La primera pulsación espera hasta que la conexión esté lista.
- **[Abrir con Google TV](docs/screenshots/link.png)** es una alternativa para YouTube, Netflix, Prime Video, Disney+, Plex y Twitch. Mantén pulsado el icono y elige esta opción. La compatibilidad depende de la versión de la app en el televisor. Un toque normal sigue usando IR o MagiConnect. Consulta la [referencia de enlaces](https://www.home-assistant.io/integrations/androidtv_remote/#launching-activities).

## Personaliza el mando

- **Aplicaciones** incluye Netflix, YouTube, Prime Video, Disney+, Globoplay y TCL Channel. Toca el lápiz para añadir, ordenar o sustituir accesos directos. Recorta las imágenes en formato 16:9, preferiblemente a 640 × 360 px. Las imágenes usan el mismo marco redondeado de 16:9. Si el televisor solo envía un icono cuadrado, el mando busca el banner del mismo paquete en el móvil. Si no lo encuentra, extiende el fondo del icono.
- **Apariencia** incluye los temas oscuro, claro, Amoled y [morado](docs/screenshots/purple.png). Elige entre diez colores de realce, tres iconos de la aplicación y tres estilos de botones, incluido Trazo. El botón de encendido sigue en rojo. Puedes invertir los colores de los botones, mostrar etiquetas y ajustar el tamaño y las esquinas. El tema morado comienza con realce violeta y cabecera oscura. Los canales quedan a la izquierda y el volumen a la derecha.
- **[Diseño del mando](docs/screenshots/design.png)** reúne las opciones Hasta el borde inferior, Con márgenes y [Mando sin borde](docs/screenshots/borderless.png). En móviles la app se mantiene en vertical.
- **[Icono de la aplicación](docs/screenshots/launcher.png)** ofrece tres diseños adaptativos. El nuevo icono predeterminado, Mando, sigue el tema. Órbita y Original también usan el color de realce.
- **Entradas** permite cambiar el nombre de los puertos HDMI y asignar iconos de consola, reproductor u ordenador.
- **Widget y notificación** tienen diseños independientes en los modos Simple, Completo, Multimedia, TV y Personalizado. En Personalizado puedes mover, girar y cambiar el tamaño de los botones. Multimedia envía las teclas izquierda, OK y derecha. El resultado depende de la aplicación abierta en el televisor.

El [widget completo](docs/screenshots/widget-full.png) ajusta la cruceta al espacio entre los botones laterales. Si solo ves una fila de accesos directos, amplía el widget en la pantalla de inicio.

## Pantalla de bloqueo

En **Ajustes → Pantalla de bloqueo**, activa **Mostrar en pantalla de bloqueo** y elige [Simple](docs/screenshots/lock-simple.png) o [Completo](docs/screenshots/lock-full.png). Despliega la notificación para usar el mando direccional. Al desbloquear el móvil vuelve el diseño habitual.

El **[Panel ampliado](docs/screenshots/lock-panel.png)** muestra un mando más grande en la pantalla de bloqueo. Elige esta opción en **Diseño de la pantalla de bloqueo** y pulsa **Abrir panel** en los ajustes o en la notificación. Déjalo abierto al apagar la pantalla para verlo al encenderla. Pulsa × para cerrarlo. Android puede pedirte que te identifiques al abrir el panel.

Los controles públicos ocultan el nombre del televisor. Otra persona podría usar los botones con el móvil bloqueado. Android y el fabricante deciden qué controles se muestran y qué acciones requieren desbloquearlo. Si solo aparece el icono, tócalo o despliega las notificaciones. Si no aparece nada, consulta **Visibilidad en Android**.

## Actualizaciones y soporte

En **[Ajustes → Aplicación](docs/screenshots/app-settings.png)**, la opción **Avisos de actualización** consulta GitHub al abrir la aplicación o volver a ella, con un intervalo mínimo de dos minutos entre consultas automáticas. Mientras el mando está abierto, comprueba si hay actualizaciones cada diez minutos. Desactívala para detener las consultas automáticas. **Buscar actualizaciones** funciona en cualquier momento. La consulta no envía el nombre de la TV, su dirección IP local ni el historial de comandos. La búsqueda necesita una versión pública en GitHub. Un APK con una firma diferente no puede actualizar la aplicación instalada. Los avisos automáticos permanecen visibles durante al menos dos segundos para evitar cierres accidentales. Puedes iniciar la descarga de inmediato.

Si hay otro panel abierto, el [aviso](docs/screenshots/update-alert.png) espera. Un punto en el icono de ajustes y una [tarjeta en Ajustes](docs/screenshots/update-card.png) permiten volver a abrirlo. Tras cerrar el aviso, la misma versión puede aparecer al volver después de 30 minutos. Una versión posterior puede aparecer de inmediato. Las imágenes muestran una versión de ejemplo.

1. Elige **Descargar e instalar**. El mando comprueba el SHA-256, el paquete, la versión y la firma antes de guardar el APK en Descargas.
2. Si Android lo solicita, permite la instalación desde esta fuente para C6K Controller y vuelve a la aplicación. Confirma la actualización en el instalador de Android. En Android 9, guardar en Descargas también requiere acceso al almacenamiento.
3. En **[Acerca de](docs/screenshots/about.png)**, pulsa **GitHub** para visitar el repositorio. Usa la [página de incidencias](https://github.com/VoidPassenger/C6K-Controller/issues) para informar de problemas o proponer funciones.

C6K Controller es un proyecto sin fines de lucro de **VoidPassenger**, probado solo en la TCL C6K de 2025. El proyecto es independiente y no está afiliado a TCL. La empresa no ofrece soporte para esta aplicación.

## Instalación y verificación

Descarga el APK universal y el archivo `SHA256SUMS` de la [misma versión](https://github.com/VoidPassenger/C6K-Controller/releases). Comprueba el SHA-256 antes de instalar. En Linux, ejecuta `sha256sum -c SHA256SUMS`. En Windows, usa `Get-FileHash .\C6K-Controller-*.apk -Algorithm SHA256` y compara el resultado con el valor publicado en la versión.

| Requisito | Compatibilidad |
| --- | --- |
| Android | 9 (API 28) o superior |
| Arquitecturas | ARMv7 (`armeabi-v7a`), ARM64 (`arm64-v8a`), `x86` y `x86_64` |
| Paquete | `io.github.voidpassenger.controllerc6k` |
| Hardware | El APK no incluye bibliotecas nativas. Los comandos IR requieren un emisor. |

Si el televisor no responde, abre **Ajustes → Probar infrarrojos** y prueba Volumen + con el televisor encendido. Empieza por 38 kHz y después prueba 56 o 58 kHz. Android puede detectar el emisor, pero solo la respuesta del televisor confirma el perfil.

[Compilación, pruebas y publicación](docs/BUILD.md) · [Informar de un problema](https://github.com/VoidPassenger/C6K-Controller/issues)

Proyecto independiente. La marca TCL y los nombres y logotipos de las aplicaciones pertenecen a sus respectivos titulares.
