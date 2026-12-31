# Telaraña: tema de araña negra para POCO M8 Pro 5G (HyperOS 4)

Fondo de bloqueo en 3D, araña que muerde el dedo al abrir con la huella, widgets, cajón de apps sin anuncios y araña en la pila. **Sin root y sin desbloquear el bootloader.**

**[Pruébalo en vivo en la página](https://brody730.github.io/telarana-poco-m8-pro/)**: deja el dedo en el sensor, cambia de tema y arma tu propio prompt.

![Pantalla de bloqueo](imagenes/bloqueo.jpg)

## Inspírate, no lo calques

Si te gustó la araña y la quieres igual, adelante: el código está completo. Pero sale mejor algo tuyo, con tu personalidad. Copia de la copia ya hay mucha. Para eso están los [prompts por pieza](prompts.js) y la [guía para otro tema](docs/otro-tema.md).

> **Antes de instalar, lee esto.** Fue un proyecto estético personal: se hizo para un solo celular y para el gusto de una persona, no pensando en los demás. Se comparte por si a alguien le sirve o le da ideas. **Lo más probable es que en otro modelo algo no funcione o se vea movido.** Úsalo bajo tu propio riesgo, guarda tus ajustes antes de cambiarlos y ten a la mano cómo regresar.

**¿Tu Xiaomi ya trae Liquid Glass (cristal) en Ajustes > Pantalla?** Mejor usa eso: es del sistema, gasta menos y se ve más parejo. Este proyecto existe porque al POCO M8 Pro no se lo ofrecen.

## Qué trae

| Pieza | Qué hace |
|---|---|
| Bloqueo 3D | Telaraña, reloj de vidrio y araña que se mueven al inclinar el celular |
| Mordida | Al reconocer tu huella, la araña muerde e inyecta veneno antes de que se vea el inicio |
| Cajón | Deslizas hacia arriba y sale un buscador de apps propio. La app no tiene permiso de internet |
| Widgets | Reloj, cuadros, cuatro apps y carpetas |
| Araña en la pila | Verde cargando, ámbar en ahorro, roja con poca pila |
| Hyper Bridge | Parche para que los mensajes salgan en la isla en HyperOS 4 (ver `parches/`) |

## Dónde se probó

Sólo en un **POCO M8 Pro 5G, HyperOS 4.0.1.0 Global, Android 17**. El código pide Android 13 o más.

| Pieza | En otro Xiaomi | En otro Android |
|---|---|---|
| Bloqueo 3D y widgets | Debería servir | Debería servir |
| Mordida | Sólo con sensor bajo la pantalla; hay que ajustar la posición | Quizá: depende de cómo abra el sistema |
| Cajón | Pensado para el inicio de HyperOS | Lo más probable es que no |
| Hyper Bridge | Sólo HyperOS con isla | No |

"Debería" quiere decir que no se ha probado.

## Instalar

Necesitas el SDK de Android (plataforma y build-tools), JDK 21 y `adb`. En Windows se corre con Git Bash.

```bash
bash app/compilar.sh          # la primera vez crea tu propia llave: guárdala
adb install -r app/Telarana-Iconos.apk
```

1. Abre **Telaraña** y permite "Mostrar sobre otras apps".
2. Pon los fondos. El primero en la pantalla de bloqueo y el segundo en la de inicio:
   ```bash
   adb shell am start -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT mx.jozet.telarana/mx.jozet.telarana.Fondo3D
   adb shell am start -a android.service.wallpaper.CHANGE_LIVE_WALLPAPER --ecn android.service.wallpaper.extra.LIVE_WALLPAPER_COMPONENT mx.jozet.telarana/mx.jozet.telarana.FondoQuieto
   ```
3. Agrega los widgets como cualquier otro.
4. En HyperOS, en la información de la app: **Inicio automático** prendido y batería en **Sin restricciones**. Si no, el sistema la congela.

### Ajustar el sensor de huella a tu celular

```bash
adb shell getprop persist.vendor.sys.fp.fod.location.X_Y     # esquina, por ejemplo 534,2413
adb shell getprop persist.vendor.sys.fp.fod.size.width_height # tamaño, por ejemplo 210,210
```

El centro es la esquina más la mitad del tamaño: `534 + 105 = 639` y `2413 + 105 = 2518`. Con eso:

```bash
adb shell am start -f 0x10008000 -n mx.jozet.telarana/.Principal --ei huella_x 639 --ei huella_y 2518
```

La mordida sale una vez para que veas si quedó en su lugar. Si tu celular no contesta esos comandos, ve probando valores.

## Quitarlo

Pon otro fondo de pantalla y desinstala Telaraña. Si escondiste el reloj del sistema: `python herramientas/reloj-sistema.py regresar`.
**No uses `am force-stop` con la app:** quita los dos fondos.

## Detalles conocidos

- El reconocimiento de la huella tarda de 0.2 a 0.45 s y en ese rato Android no avisa nada; la mordida no puede salir antes. El inicio aparece unos 0.3 s después de lo normal.
- Si abres el cajón en los primeros 2 segundos después de volver al inicio, el del sistema puede asomarse un instante.
- "Desenfoque al cambiar de página" viene apagado porque hace lento el cambio.
- No se ha probado con una llamada entrando sobre el bloqueo.
- Algunas apps de banco revisan si hay ventanas encima. Si la tuya se queja, apaga la araña en la pila y la mordida.

## Más

- [Cómo hacer lo mismo con otro tema](docs/otro-tema.md)
- [Prompts que se usaron](docs/prompts.md)
- [Cuánto costó](docs/metricas.md)
- [Lo que aprendimos de HyperOS 4](docs/hyperos4.md)

Los íconos de las apps que se ven en los widgets son los de tu propio celular sobre una placa negra; aquí no se incluyen logos de terceros. Tampoco se incluyen imágenes ajenas.

## ¿Te sirvió?

Todo es gratis. Si quieres invitarme un café: [ko-fi.com/brody730](https://ko-fi.com/brody730)

## Licencia

MIT para el código y el arte. `parches/hyperbridge-hyperos4.patch` modifica [Hyper Bridge](https://github.com/D4vidDf/HyperBridge), de D4vidDf, y conserva su licencia Apache 2.0. Sin relación con Xiaomi ni con Hyper Bridge.

## In English

Personal, aesthetic, no-root theme made for one phone (POCO M8 Pro 5G, HyperOS 4, Android 17): 3D lock screen, a spider that bites your finger on fingerprint unlock, widgets and an ad-free app drawer. It was never designed for other people or other devices, so expect things to break. Take it as inspiration and make your own: the [live page](https://brody730.github.io/telarana-poco-m8-pro/) builds a prompt for any theme (in Spanish). If your Xiaomi already offers Liquid Glass, use that instead.
