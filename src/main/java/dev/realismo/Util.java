package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.plugin.EventExecutor;

import java.util.function.Predicate;

/** Utilidades compartidas. */
final class Util {

    private Util() {
    }

    static boolean esLuzPortatil(Material m) {
        return m == Material.TORCH || m == Material.SOUL_TORCH
                || m == Material.LANTERN || m == Material.SOUL_LANTERN;
    }

    /** true si llevas una antorcha o linterna en alguna mano. */
    static boolean llevaLuz(Player p) {
        return esLuzPortatil(p.getInventory().getItemInMainHand().getType())
                || esLuzPortatil(p.getInventory().getItemInOffHand().getType());
    }

    /** Nivel de luz real en el bloque del jugador (de bloques o del cielo, sin hora del dia). */
    static int luzBruta(Player p) {
        Block b = p.getLocation().getBlock();
        return Math.max(b.getLightFromBlocks(), b.getLightFromSky());
    }

    static boolean esHerramientaDeMinar(Material m) {
        String n = m.name();
        return n.endsWith("_PICKAXE") || n.endsWith("_AXE") || n.endsWith("_SHOVEL");
    }

    // ---------------- Compatibilidad 1.21.x ----------------

    private static Attribute atributoVida;
    private static boolean atributoVidaBuscado;

    /**
     * Vida maxima del jugador. El atributo se llama GENERIC_MAX_HEALTH hasta 1.21.1 y
     * MAX_HEALTH desde 1.21.2, asi que se busca por nombre para funcionar en todas.
     */
    static double vidaMaxima(Player p) {
        if (!atributoVidaBuscado) {
            atributoVidaBuscado = true;
            for (String nombre : new String[]{"MAX_HEALTH", "GENERIC_MAX_HEALTH"}) {
                try {
                    Object valor = Attribute.class.getField(nombre).get(null);
                    if (valor instanceof Attribute a) {
                        atributoVida = a;
                        break;
                    }
                } catch (ReflectiveOperationException ignorado) {
                    // probamos el otro nombre
                }
            }
        }
        if (atributoVida != null) {
            AttributeInstance inst = p.getAttribute(atributoVida);
            if (inst != null) {
                return inst.getValue();
            }
        }
        return 20.0;
    }

    /**
     * Registra un bloqueo de salto. El evento de salto de Paper ha cambiado de paquete entre
     * versiones (com.destroystokyo.paper... / io.papermc.paper...), asi que se busca en ambos.
     *
     * @return true si se ha podido registrar
     */
    static boolean bloquearSalto(RealismoPlugin plugin, Listener dueno, Predicate<Player> bloquea) {
        String[] nombres = {
                "io.papermc.paper.event.player.PlayerJumpEvent",
                "com.destroystokyo.paper.event.player.PlayerJumpEvent"
        };
        for (String nombre : nombres) {
            try {
                Class<?> clase = Class.forName(nombre);
                if (!Event.class.isAssignableFrom(clase) || !Cancellable.class.isAssignableFrom(clase)
                        || !PlayerEvent.class.isAssignableFrom(clase)) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Class<? extends Event> tipo = (Class<? extends Event>) clase;
                EventExecutor ejecutor = (listener, evento) -> {
                    if (!tipo.isInstance(evento)) {
                        return;
                    }
                    Player p = ((PlayerEvent) evento).getPlayer();
                    if (bloquea.test(p)) {
                        ((Cancellable) evento).setCancelled(true);
                        p.sendActionBar(plugin.msg("salto-bloqueado"));
                    }
                };
                Bukkit.getPluginManager().registerEvent(tipo, dueno, EventPriority.NORMAL, ejecutor, plugin, true);
                return true;
            } catch (ClassNotFoundException ignorado) {
                // probamos el siguiente paquete
            }
        }
        plugin.getLogger().warning("No se encontro el evento de salto de Paper: el bloqueo de salto no funcionara.");
        return false;
    }
}
