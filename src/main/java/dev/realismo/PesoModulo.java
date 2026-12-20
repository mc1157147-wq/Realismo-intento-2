package dev.realismo;

import io.papermc.paper.event.player.PlayerJumpEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Peso del inventario. Los bloques pesados cuentan mas que los objetos.
 * Por encima de la capacidad vas mas lento; muy por encima tampoco puedes saltar.
 * Montado en un vehiculo (caballo, barco...) no hay penalizacion.
 */
public final class PesoModulo implements Modulo, Listener {

    private final RealismoPlugin plugin;
    private final Map<UUID, Integer> nivel = new HashMap<>();
    private BukkitTask tarea;

    public PesoModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        tarea = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    @Override
    public void desactivar() {
        if (tarea != null) {
            tarea.cancel();
        }
        HandlerList.unregisterAll(this);
        nivel.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        nivel.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void alSaltar(PlayerJumpEvent e) {
        if (nivel.getOrDefault(e.getPlayer().getUniqueId(), 0) >= 2) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(plugin.msg("salto-bloqueado"));
        }
    }

    public double capacidad() {
        return Math.max(1.0, cfg().getDouble("peso.capacidad", 1600));
    }

    public double pesoDe(Player p) {
        double total = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            total += pesoDeItem(it);
        }
        total += pesoDeItem(p.getInventory().getItemInOffHand());
        return total;
    }

    private double pesoDeItem(ItemStack it) {
        if (it == null || it.getType().isAir()) {
            return 0;
        }
        Material m = it.getType();
        double factor;
        if (esPesado(m)) {
            factor = cfg().getDouble("peso.factor-pesado", 1.0);
        } else if (m.isBlock()) {
            factor = cfg().getDouble("peso.factor-bloque", 0.5);
        } else {
            factor = cfg().getDouble("peso.factor-objeto", 0.1);
        }
        return it.getAmount() * factor;
    }

    private boolean esPesado(Material m) {
        if (!m.isBlock()) {
            return false;
        }
        if (m == Material.DIRT || m == Material.COARSE_DIRT || m == Material.SAND
                || m == Material.RED_SAND || m == Material.GRAVEL || m == Material.CLAY) {
            return true;
        }
        return m.getHardness() >= 1.5f;
    }

    private void tick() {
        boolean activo = cfg().getBoolean("peso.activado", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            int previo = nivel.getOrDefault(id, 0);
            if (!activo || !plugin.aplicaA(p) || p.isInsideVehicle()) {
                nivel.put(id, 0);
                continue;
            }
            double ratio = pesoDe(p) / capacidad();
            int n = ratio >= cfg().getDouble("peso.limite-sobrecarga", 1.5) ? 2 : (ratio >= 1.0 ? 1 : 0);
            nivel.put(id, n);
            if (n >= 1) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 50, n == 2 ? 1 : 0, false, false, true));
                if (n != previo) {
                    p.sendActionBar(plugin.msg(n == 2 ? "peso-sobrecarga" : "peso-cargado"));
                }
            } else if (previo >= 1) {
                p.sendActionBar(plugin.msg("peso-normal"));
            }
        }
    }
}
