# Prompts que se usaron

¿Buscas prompts listos para tu propio diseño? Están por pieza en [`prompts.js`](../prompts.js), y la [página](https://brody730.github.io/telarana-poco-m8-pro/) los llena con tu celular, tu tema y tus colores.

Son mensajes reales, recortados y sin datos personales. No hubo prompts mágicos: fue platicar, probar en el celular y corregir.

## El primero

> Lee primero CLAUDE.md: trae todo lo que pedí, lo que ya hicimos, lo que falló y el diagnóstico de mi celular. Reglas: sin root ni desbloquear el bootloader. Respalda antes de cambiar un ajuste y dame el comando para regresarlo. No leas ni guardes el texto de mis notificaciones, tengo apps de banco. Pregúntame antes de desinstalar algo, aceptar licencias o publicar. Ve anotando todo en un reporte.

Lo que más ayudó fue ese archivo `CLAUDE.md` con el modelo, la versión, lo ya intentado y las reglas.

## Los que movieron el proyecto

- "No quiero que me digas que no funciona. Necesito que investigues cómo hacer que funcione."
- "Antes de que apliques un cambio, dame una demostración de cómo quedaría, por favor."
- "Hazlo como el dos pero un poco encimado, el 14 abajo del 27, como en diagonal. Haz unas 3 opciones de ese."
- "¿Habrá alguna manera de que me indique cuando esté cargando, en ahorro de batería o con batería baja?"
- "¿Cómo hacemos para que este tema quede fijo, sin que se vea el de POCO ni un segundo?"
- "Si le doy dos veces rápido hacia la derecha o la izquierda se queda congelado. ¿A qué se debe?"
- "Me hace falta que la mordida sea antes de desbloquear, como si me inyectara veneno mientras pongo el dedo."
- "Haz esa prueba de abrir y cerrar apps de manera rápida, lo más fluido posible."

## Plantilla para otro tema

```
Quiero personalizar mi [MODELO] con [HyperOS/Android VERSIÓN], sin root ni desbloquear el bootloader.
Tema: [DESCRIPCIÓN]. Colores: [COLORES]. No quiero: [LO QUE NO].
Está conectado por USB con adb.

Reglas:
- Antes de cambiar un ajuste, guarda su valor original y dame el comando para regresarlo.
- No leas ni guardes notificaciones, mensajes ni apps de banco. No tomes capturas con otra app abierta.
- Pregúntame antes de desinstalar, aceptar licencias o publicar.
- Enséñame 3 opciones antes de aplicar un cambio de aspecto.
- No me digas que quedó sin medirlo en el celular; dime qué no pudiste comprobar.

Si mi celular ya trae Liquid Glass o algo parecido, úsalo en vez de imitarlo.
Empieza por revisar qué se puede en este modelo y dame un plan corto.
```
