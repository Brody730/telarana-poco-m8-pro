# Hacer lo mismo con otro tema

Lo que cambia es el arte; el código casi no se toca. Todo está en `app/res/drawable-nodpi/`. Conserva el nombre y el tamaño de cada archivo.

| Archivo | Qué es | Tamaño |
|---|---|---|
| `f3d_fondo.jpg` | Lo de hasta atrás | el mismo que trae |
| `f3d_arana.webp` | Figura principal, con transparencia | 1280 x 2772 |
| `f3d_sombra.png`, `f3d_brillo.webp` | Su sombra y sus reflejos, en capas aparte | el mismo que traen |
| `f3d_prof.png` | Profundidad: claro = más cerca, se mueve más | 25 x 55, un pixel por punto de la malla |
| `m_cabeza.webp`, `m_ojos.webp`, `m_colmillo.webp` | Lo que rodea el sensor; el colmillo se refleja solo | 358, 358 y 317 px |
| `p_*.webp` | Cuadros de los widgets | los mismos que traen |
| `n0.webp` a `n9.webp` | Números del reloj del inicio | los mismos que traen |

Colores del veneno: en `Veneno.java`, los dos `half3(...)` de `verde`. Tiempos de la mordida: `DESCUBRE` y `TARDA` en `Mordida.java`, y `DURA` en `Veneno.java`.

## El orden que funcionó

1. **Escribe qué quieres y qué no.** Modelo, versión, colores, y qué no se debe tocar.
2. **Pide tres opciones antes de aplicar nada.** Elegir es más rápido que corregir.
3. **Una pieza a la vez**, y pruébala en el celular antes de seguir.
4. **Pide números, no "ya quedó".** Más de una vez el "ya funciona" resultó falso al medirlo.
5. **Guarda el valor original** de cada ajuste con el comando para regresarlo.
6. **Usa arte tuyo o con permiso** si lo vas a publicar.
