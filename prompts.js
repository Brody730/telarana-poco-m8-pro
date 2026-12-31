// Los prompts de la página. {modelo}, {sistema}, {tema}, {colores} y {evitar} se cambian por lo que escribas.
window.PROMPTS = [
  { id: 'bloqueo', nombre: 'Pantalla de bloqueo con profundidad', nota: 'Se mueve al inclinar el celular.', texto:
`Haz un fondo animado para la pantalla de bloqueo de mi {modelo} ({sistema}), sin root. Tema: {tema}. Colores: {colores}. Evita: {evitar}.

- Sepáralo en capas: lo de atrás, la figura principal, su sombra y sus brillos. Que cada una se mueva distinto al inclinar el celular, con el sensor de gravedad.
- Incluye un reloj grande que quede entre el fondo y la figura.
- Arte original hecho para esto. Nada de personajes, marcas ni diseños de otras personas.
- Máximo 60 cuadros por segundo, y nada de trabajo con la pantalla apagada.

Primero enséñame 3 bocetos distintos. Cuando elija uno, constrúyelo, instálalo por adb y dime cuánto procesador usa por segundo.` },
  { id: 'huella', nombre: 'Animación al poner el dedo', nota: 'La parte más difícil; aquí van los trucos.', texto:
`Quiero que al abrir mi {modelo} ({sistema}) con la huella salga una animación de {tema} desde el sensor, en {colores}, mientras tengo el dedo puesto. Sin root.

Lo que ya se sabe:
- Una app normal no se entera del toque. Mientras se ve el bloqueo, pregunta seguido BiometricManager.getLastAuthenticationTime: cambia en cuanto el sistema reconoce el dedo.
- El sistema quita el bloqueo en menos de 0.1 s. Deja la ventana puesta desde que se prende la pantalla; crearla en ese momento tarda demasiado.
- Esa ventana debe seguir enseñando el bloqueo mientras corre la animación, y descubrir el inicio al terminar. Todo en 0.6 s o menos.
- Dibuja fuera del hilo principal, con texturas en vez de muchas líneas.
- Saca el centro del sensor con: adb shell getprop persist.vendor.sys.fp.fod.location.X_Y y persist.vendor.sys.fp.fod.size.width_height

Ponle un seguro: si la ventana recibe un toque cuando no debe, que se quite sola. Mide con mi dedo cuántos milisegundos tarda en empezar y cuántos cuadros salen.` },
  { id: 'reloj', nombre: 'Reloj para el inicio', nota: 'Pide opciones; elegir es más rápido que corregir.', texto:
`Diseña un reloj grande para el inicio de mi {modelo}, con números dibujados para {tema} en {colores}. Evita: {evitar}.

Dame 3 opciones muy distintas en una sola imagen, con la misma hora, sobre mi fondo actual. No instales nada hasta que elija. Después hazlo widget: que cambie justo al minuto, sin despertar el celular, y que al tocarlo abra la app Reloj.` },
  { id: 'iconos', nombre: 'Íconos que combinen', nota: 'Usa los de tus propias apps.', texto:
`Haz que los íconos de mi {modelo} combinen con {tema} en {colores}. Toma el ícono de cada app instalada en mi celular y conviértelo a un mismo estilo; que cada app se siga reconociendo de un vistazo.

Enséñame una muestra con 12 apps antes de hacerlos todos. Son para mi uso personal: no los publiques, porque los logos tienen dueño. Deja un estilo de respaldo para las apps que instale después.` },
  { id: 'pila', nombre: 'Mascota junto a la pila', nota: 'Avisa si carga, ahorra o se está acabando.', texto:
`Pon junto a la pila de mi {modelo} una figura chiquita de {tema} que cambie según la batería: normal, cargando, ahorro, y 20 % o menos. Que cada estado se distinga por la forma y no sólo por el color.

- Ventana chica que no reciba toques, con opacidad máxima de 0.8; si no, Android tira los toques de abajo.
- 30 cuadros por segundo como máximo, con pausas. En 0 % de procesador cuando esté quieta.
- Que se esconda en pantalla completa y tenga un botón para apagarla, por si una app de banco se queja.` },
  { id: 'cajon', nombre: 'Buscador de apps sin anuncios', nota: 'Para el inicio de HyperOS.', texto:
`Haz un cajón de apps propio para mi {modelo} ({sistema}) con el aspecto de {tema} en {colores}: un buscador arriba y todas mis apps abajo. Que no pida permiso de internet.

- Se abre al deslizar hacia arriba en el inicio y se cierra con atrás, jalando hacia abajo o con el gesto de inicio.
- El cajón del sistema no se puede quitar sin root. Tápalo desde el primer cuadro y ciérralo por detrás con el intent de inicio y el extra android.intent.extra.FROM_HOME_KEY.
- No prepares la ventana mientras abro y cierro apps, porque se traba. Espera unos 2 segundos de calma.

Grábalo en cámara lenta y cuenta cuántos cuadros se asoma el del sistema.` },
  { id: 'isla', nombre: 'Mensajes en la isla', nota: 'Con Hyper Bridge, en HyperOS.', texto:
`Quiero que mis mensajes salgan en la isla de mi {modelo} ({sistema}) usando Hyper Bridge, que es de código abierto (Apache 2.0), con los colores {colores}.

Si dejan de salir al desconectar el cable, revisa si HyperOS congela la app (GreezeManager en logcat) y pon su batería en "Sin restricciones". Pruébalo con adb shell cmd battery unplug y al final adb shell cmd battery reset.

No leas ni guardes el texto de mis notificaciones. Para probar, yo me mando el mensaje.` },
  { id: 'fluidez', nombre: 'Que no se trabe', nota: 'Córrelo después de cada cambio grande.', texto:
`Mi {modelo} se siente lento después de personalizarlo. Encuentra qué lo causa midiendo, no adivinando.

1. Abre y cierra 4 apps seguidas, con pausas de 0.6, 0.3, 0.15 y 0.05 s. Cuenta toques perdidos y cuánto tarda en arrancar cada una.
2. Cambia de página rápido, de ida y vuelta, y mide la separación entre cuadros con dumpsys SurfaceFlinger --latency.
3. Repite con cada pieza de mi tema apagada, alternando y mínimo dos veces por lado. Si un número brinca con la misma prueba, dímelo y no lo uses.

Usa apps sin datos personales, no tomes capturas, y dime qué pieza cuesta más y cuánto.` },
  { id: 'regresar', nombre: 'Dejar todo como estaba', nota: 'Tenlo listo antes de empezar.', texto:
`Quiero quitar la personalización de mi {modelo} y dejarlo como estaba. Lee el archivo donde guardaste los valores originales y enséñame la lista de lo que vas a regresar, con el comando de cada cosa. Espera mi sí antes de desinstalar algo. Al final comprueba uno por uno que quedó en su valor original y recuérdame apagar la depuración USB.` }
];
window.IDEAS = [
  ['barro negro de Oaxaca, pulido y con hoyitos de luz', 'negro, plata y café oscuro'], ['papel picado moviéndose con el viento', 'rosa mexicano, naranja y morado'],
  ['un acuario de noche con medusas', 'azul profundo, lila y blanco'], ['cuaderno cuadriculado con apuntes de física', 'blanco, azul tinta y rojo'],
  ['lluvia en la ventana de un camión', 'gris, ámbar y verde semáforo'], ['cancha de barrio en la tarde', 'terracota, crema y azul cielo'],
  ['taller mecánico con herramienta colgada', 'rojo, gris acero y amarillo'], ['constelaciones inventadas', 'azul noche, dorado y blanco'],
  ['maquinita de los noventa', 'cian, rosa y negro'], ['bosque con neblina y hongos', 'verde musgo, café y hueso'],
  ['pan dulce recién hecho', 'rosa, amarillo y café'], ['mapa del metro de una ciudad que no existe', 'blanco con líneas de colores vivos']
];
