package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Romper madera, piedra o cristal con la mano vacia duele.
 * Los primeros troncos son gratis para poder empezar, y los guantes lo evitan.
 */
public final class ManosModulo implements Modulo, Listener {

    private enum Tipo { MADERA, PIEDRA, CRISTAL }

    private static final class Racha {
        int cuenta;
        long ultimo;
    }

    private final RealismoPlugin plugin;
    private final Map<UUID, Racha> troncos = new HashMap<>();

    public ManosModulo(RealismoPlugin plugin) {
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
        troncos.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        troncos.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void alRomper(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!cfg().getBoolean("manos.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        if (!p.getInventory().getItemInMainHand().getType().isAir()) {
            return;
        }
        Tipo tipo = clasificar(e.getBlock());
        if (tipo == null) {
            return;
        }

        // Los primeros troncos del minuto no hacen dano (hay que poder empezar la partida).
        if (tipo == Tipo.MADERA && troncoGratis(p)) {
            return;
        }
        String ruta = "manos." + tipo.name().toLowerCase();
        if (!RealismoPlugin.suerte(cfg().getDouble(ruta + ".probabilidad", 1.0))) {
            return;
        }

        ItemStack guantes = p.getInventory().getItemInOffHand();
        if (plugin.items().esGuantes(guantes)) {
            ItemStack resto = plugin.items().gastarUso(guantes);
            if (resto == null) {
                p.getInventory().setItemInOffHand(null);
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.0f);
                p.sendActionBar(plugin.msg("guantes-rotos"));
            } else {
                p.getInventory().setItemInOffHand(resto);
                p.sendActionBar(plugin.msg("guantes-protegen"));
            }
            return;
        }

        double dano = cfg().getDouble(ruta + ".dano", 1.0);
        double aplicar = Math.min(dano, p.getHealth() - 1.0); // nunca mata
        if (aplicar > 0) {
            p.damage(aplicar);
        }
        p.sendActionBar(plugin.msg("manos-" + tipo.name().toLowerCase()));
    }

    private boolean troncoGratis(Player p) {
        long ahora = System.currentTimeMillis();
        Racha r = troncos.computeIfAbsent(p.getUniqueId(), k -> new Racha());
        long reinicio = cfg().getLong("manos.segundos-reinicio-troncos", 60) * 1000L;
        if (ahora - r.ultimo > reinicio) {
            r.cuenta = 0;
        }
        r.ultimo = ahora;
        r.cuenta++;
        return r.cuenta <= cfg().getInt("manos.troncos-gratis", 6);
    }

    private Tipo clasificar(Block b) {
        Material t = b.getType();
        if (Tag.LOGS.isTagged(t)) {
            return Tipo.MADERA;
        }
        if (t.name().contains("GLASS")) {
            return Tipo.CRISTAL;
        }
        if (t.isSolid() && t.getHardness() >= 0.8f && b.getBlockData().requiresCorrectToolForDrops()) {
            return Tipo.PIEDRA;
        }
        return null;
    }
}
