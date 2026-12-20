package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * La luz atrae a los mobs hostiles, pero solo cuando estan muy cerca de ella (2 bloques por defecto):
 * - Si llevas una antorcha o linterna, los mobs a esa distancia te notan.
 * - Los mobs a esa distancia de una antorcha, linterna o fogata encendida se acercan a ella.
 */
public final class LuzModulo implements Modulo {

    private final RealismoPlugin plugin;
    private BukkitTask tarea;

    public LuzModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        tarea = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public void desactivar() {
        if (tarea != null) {
            tarea.cancel();
        }
    }

    private void tick() {
        if (!cfg().getBoolean("luz.activado", true)) {
            return;
        }
        double radio = Math.max(1.0, cfg().getDouble("luz.radio-bloques", 2.0));
        boolean delata = cfg().getBoolean("luz.delata-al-jugador", true);
        boolean fijas = cfg().getBoolean("luz.atrae-fuentes-fijas", true);
        int maximo = Math.max(1, cfg().getInt("luz.maximo-mobs-por-ciclo", 20));
        int procesados = 0;

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!plugin.aplicaA(p)) {
                continue;
            }
            if (delata && Util.llevaLuz(p)) {
                for (Entity e : p.getNearbyEntities(radio, radio, radio)) {
                    if (e instanceof Monster m && m.getTarget() == null) {
                        m.setTarget(p);
                    }
                }
            }
            if (!fijas) {
                continue;
            }
            for (Entity e : p.getNearbyEntities(24, 12, 24)) {
                if (procesados >= maximo) {
                    break;
                }
                if (e instanceof Monster m && m.getTarget() == null) {
                    procesados++;
                    Location luz = fuenteCerca(m.getLocation(), (int) Math.ceil(radio));
                    if (luz != null) {
                        m.getPathfinder().moveTo(luz);
                    }
                }
            }
        }
    }

    private Location fuenteCerca(Location centro, int radio) {
        for (int dx = -radio; dx <= radio; dx++) {
            for (int dy = -radio; dy <= radio; dy++) {
                for (int dz = -radio; dz <= radio; dz++) {
                    Block b = centro.getWorld().getBlockAt(centro.getBlockX() + dx, centro.getBlockY() + dy, centro.getBlockZ() + dz);
                    if (esFuenteDeLuz(b)) {
                        return b.getLocation().add(0.5, 0, 0.5);
                    }
                }
            }
        }
        return null;
    }

    private boolean esFuenteDeLuz(Block b) {
        Material m = b.getType();
        if (m == Material.TORCH || m == Material.WALL_TORCH || m == Material.SOUL_TORCH
                || m == Material.SOUL_WALL_TORCH || m == Material.LANTERN || m == Material.SOUL_LANTERN) {
            return true;
        }
        return (m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE)
                && b.getBlockData() instanceof Campfire fogata && fogata.isLit();
    }
}
