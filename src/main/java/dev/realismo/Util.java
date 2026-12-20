package dev.realismo;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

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
}
