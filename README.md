# Realismo (plugin para Paper 1.21)

## Qué incluye
- **Guantes de cuero** (objeto real, con receta): se llevan en la mano izquierda y protegen las manos. Se gastan con el uso (60 usos).
- **Vendas** (objeto real, se hacen con tela y papel): clic derecho, tardan 1,5 s, cierran el sangrado y curan 1 corazón. Se interrumpen si te hieren.
- **Sangrado equilibrado**: solo lo provocan caídas fuertes y armas de hierro, diamante o netherita. Piedra, madera y oro NO provocan. Mientras sangras tienes **Lentitud, Hambre y Fatiga de minado**. Dura 15 s, nunca te baja de 1 corazón, y cada pieza de armadura reduce la probabilidad.
- **Tropiezos y resbalones**: más frecuentes pero suaves (lentitud de 1,5 s, sin daño). Agacharte te hace inmune, las botas reducen la probabilidad, y el hielo y la lluvia la aumentan.
- **Manos desnudas**: romper madera, piedra o cristal con la mano vacía duele. Los 6 primeros troncos de cada minuto son gratis para poder empezar. Nunca te mata.

## Novedades de la Parte 2
- **Resistencia:** puedes correr unos 18 s seguidos (más con la comida casi llena). Después te quedas sin aliento y no puedes correr hasta recuperar. Si paras, recuperas rápido.
- **Peso:** los bloques pesados (piedra, menas, metal, tierra...) cuentan más. Al pasar la capacidad (unos 25 stacks de piedra) vas más lento, y muy por encima tampoco puedes saltar. Montado en caballo o barco no hay penalización.
- **Brazos cansados (suave):** tras unos 40 bloques seguidos con pico, hacha o pala recibes un aviso, y si sigues, un calambre de 6 s (Fatiga de minado). Después puedes continuar. Los guantes, la Eficiencia y la Prisa reducen el cansancio. Se desactiva con `brazos.activado: false`.
- **Fracturas:** una caída de 4 corazones o más puede romperte la pierna (40 %): lentitud, sin saltar ni correr. Se cura sola en 75 s o al instante con una **férula** (2 palos + 1 hilo + 1 cuero), que deja una cojera corta.
- **Caídas blandas:** aterrizar sobre lana, camas, hojas, nieve o musgo reduce un 50 % el daño, y agacharte al caer otro 25 %. Es la forma de evitar sangrados y fracturas.

## Novedades de la Parte 3
- **Insomnio:** al acostarte, 15 % de que no consigas dormir (1 minuto sin poder volver a intentarlo). Si estás sangrando, no puedes dormir.
- **Pesadillas:** 20 % (30 % con tormenta) de que te despiertes asustado a los 2-4 s, con Oscuridad, Náusea y Lentitud. La noche no pasa.
- **Resaca:** tras una pesadilla, 3 minutos de ruidos falsos a tu espalda (creepers, zombis, pasos...).
- **Fogata:** cerca de una fogata encendida (4 bloques) puedes calmarte y quitarte los efectos de la pesadilla y la resaca.
- **Miedo a la oscuridad:** unos 10 s en un sitio muy oscuro dan latidos; unos 25 s, oscuridad y sonidos. Se quita con luz o con una antorcha o linterna en la mano.
- **Vértigo:** al borde de caídas de 12 bloques o más vas más lento y se mueve la vista. Agachado no hay mareo, y tras 40 s en altura te acostumbras.
- **Ruido y mobs:** correr y picar hacen ruido; con mucho ruido en un sitio oscuro puede aparecer un zombi, esqueleto o araña cerca (máximo 4 a la vez).
- **Luz que atrae:** los mobs hostiles a 2 bloques de una luz se sienten atraídos. Si llevas antorcha o linterna te notan, y si hay antorchas, linternas o fogatas encendidas cerca, se acercan a ellas. Radio y opciones en `luz:`.

## Novedades de la Parte 4: refugios y humo
Un **refugio** es un espacio con techo y paredes, bien iluminado y con **al menos 1 bloque abierto al exterior** por donde pueda salir el humo (hasta 4). Una puerta abierta, una ventana sin cristal o un agujero en el techo sirven.
- **Nivel 1 (refugio):** se te quita el miedo a la oscuridad y no aparecen mobs por el ruido.
- **Nivel 2 (+ cama):** la mitad de insomnio y pesadillas al dormir, y regeneras vida despacio.
- **Nivel 3 (+ fogata encendida):** te quita los efectos de las pesadillas y la resaca.
- **Humo:** una fogata encendida en un espacio **sellado** (sin ninguna salida de humo) te intoxica: tos a los 3 s; a los 6 s ceguera, mareo, lentitud y debilidad; a los 18 s daño como el ahogamiento (por defecto nunca te mata). Abrir un hueco lo corta en unos segundos.
- `/realismo refugio` (para todos los jugadores) analiza dónde estás y te dice qué te falta.

## Cosecha: alimentos echados a perder
Al recoger cultivos (trigo, zanahorias, patatas, remolacha, sandía, bayas, manzanas), un **10 %** de cada alimento sale **echado a perder** y se convierte en **Basura** (una patata podrida). Con una azada en la mano se echa a perder la mitad. La Basura no es comestible de forma útil, pero sirve para el compostador. Lista de alimentos y probabilidad en `cosecha:` del config.

## Recetas
- Guantes: 5 cuero (`L L` arriba, `LLL` abajo).
- **Tela:** 1 lana (cualquier color) + tijeras = 2 telas. Las tijeras se desgastan un poco pero vuelven a la mesa; solo desaparecen al romperse.
- **Venda:** 1 tela + 1 papel = 1 venda.
- Férula: 2 palos + 1 hilo + 1 cuero.

## Comandos (permiso `realismo.admin`, por defecto op)
- `/realismo refugio` (cualquier jugador)
- `/realismo reload`
- `/realismo dar <guantes|venda|ferula> [jugador] [cantidad]`
- `/realismo estado [jugador]`

## Cómo conseguir el .jar
Necesitas un servidor **Paper 1.21** con **Java 21**.

**Opción A (sin instalar nada):** sube esta carpeta a un repositorio de GitHub. En la pestaña *Actions* se compila sola; descarga el artefacto `Realismo` y ponlo en `plugins/`.

**Opción B (en tu PC):** con JDK 21 y Maven instalados, ejecuta `mvn package`. El .jar queda en `target/Realismo.jar`.

Todo se ajusta en `plugins/Realismo/config.yml` y se recarga con `/realismo refugio` (cualquier jugador)
- `/realismo reload`.

## Compatibilidad
Funciona en **Paper 1.21 y versiones 1.21.x posteriores** (probado el código contra la API 1.21; el atributo de vida máxima y el evento de salto se detectan en ejecución porque cambiaron entre 1.21.1 y 1.21.2+). Requiere Paper (o forks como Purpur), no Spigot ni Bukkit puros.

## Próximas partes
