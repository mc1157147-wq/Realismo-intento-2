package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/**
 * Caidas blandas: aterrizar sobre lana, camas, hojas o nieve, o agacharse al caer,
 * reduce el dano. Es la forma de "jugar bien" para evitar sangrados y fracturas.
 */
public final class CaidaBlandaModulo implements Modulo, Listener {

    private final RealismoPlugin plugin;

    public CaidaBlandaModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void desactivar() {
        HandlerList.unregisterAll(this);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void alCaer(EntityDamageEvent e) {
        if (e.getCause() != DamageCause.FALL || !(e.getEntity() instanceof Player p) || !plugin.aplicaA(p)) {
            return;
        }
        if (!cfg().getBoolean("caida-blanda.activado", true)) {
            return;
        }
        double factor = 1.0;
        boolean blando = esBlando(p.getLocation().subtract(0, 0.2, 0).getBlock().getType())
                || esBlando(p.getLocation().getBlock().getType());
        if (blando) {
            factor *= 1.0 - cfg().getDouble("caida-blanda.reduccion-superficie", 0.5);
        }
        if (p.isSneaking()) {
            factor *= 1.0 - cfg().getDouble("caida-blanda.reduccion-agachado", 0.25);
        }
        if (factor < 1.0) {
            e.setDamage(e.getDamage() * factor);
            p.sendActionBar(plugin.msg("amortiguas"));
        }
    }

    private boolean esBlando(Material m) {
        return Tag.WOOL.isTagged(m) || Tag.WOOL_CARPETS.isTagged(m) || Tag.BEDS.isTagged(m)
                || Tag.LEAVES.isTagged(m) || m == Material.SNOW || m == Material.SNOW_BLOCK
                || m == Material.POWDER_SNOW || m == Material.MOSS_BLOCK;
    }
}
