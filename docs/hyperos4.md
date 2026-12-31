# Lo que aprendimos de HyperOS 4

Medido en un POCO M8 Pro 5G. Puede cambiar con otra versión.

- **Las apps se congelan al desconectar el cable.** `GreezeManager` detiene una app en segundo plano en cerca de 1 segundo. Se evita con batería en "Sin restricciones". Para probarlo con el cable puesto: `adb shell cmd battery unplug`, y al final `adb shell cmd battery reset`.
- **Ventanas encima y toques.** Android tira los toques que pasan por una ventana ajena con opacidad mayor a 0.8. `FLAG_BLUR_BEHIND` los tira aunque la ventana sea transparente.
- **Una ventana encima no se ve en el bloqueo**, pero si ya estaba creada aparece en cuanto se quita. Crearla en ese momento tarda de 250 a 660 ms.
- **La huella.** Una app normal no se entera del toque. `BiometricManager.getLastAuthenticationTime` sí cambia en cuanto el sistema la reconoce, unos 700 ms antes de `USER_PRESENT`.
- **La animación de huella del sistema** sólo acepta las de Xiaomi (permiso de firma).
- **El buscador con anuncios** (`com.mi.appfinder`) no se puede desactivar sin root. Su apertura automática se apaga en Ajustes > Pantalla de inicio > "Abrir una búsqueda después de abrir el Cajón de aplicaciones".
- **Cerrar el cajón del sistema desde una app:** intent de inicio con el extra `android.intent.extra.FROM_HOME_KEY`.
- **Velocidad de animaciones del inicio:** abrir una app tarda 0.6 s en la más rápida (`miui_home_animation_rate=2`), 0.68 y 0.8 en las otras. La escala de opciones de desarrollador no la cambia.
- **Reloj fantasma.** El reloj del sistema con color transparente a veces reaparece como vidrio desenfocado. Se quita volviendo a aplicar el ajuste con `herramientas/reloj-sistema.py`.
