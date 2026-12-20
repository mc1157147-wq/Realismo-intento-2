package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Vertigo: al borde de una caida alta vas mas lento y se te mueve la vista.
 * Agacharse evita el mareo y con el tiempo te acostumbras a la altura.
 */
public final class VertigoModulo implements Modulo, Listener {

    private static final int PERIODO = 10;
    private static final int[][] VECINOS = {
            {2, 0}, {-2, 0}, {0, 2}, {0, -2}, {2, 2}, {2, -2}, {-2, 2}, {-2, -2}
    };

    private final RealismoPlugin plugin;
    private final Map<UUID, Double> expuesto = new HashMap<>();
    private BukkitTask tarea;

    public VertigoModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        tarea = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, PERIODO, PERIODO);
    }

    @Override
    public void desactivar() {
        if (tarea != null) {
            tarea.cancel();
        }
        HandlerList.unregisterAll(this);
        expuesto.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        expuesto.remove(e.getPlayer().getUniqueId());
    }

    private void tick() {
        if (!cfg().getBoolean("vertigo.activado", true)) {
            return;
        }
        int nivel1 = cfg().getInt("vertigo.profundidad-1", 12);
        int nivel2 = cfg().getInt("vertigo.profundidad-2", 24);
        double habituacion = cfg().getDouble("vertigo.habituacion-segundos", 40);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!plugin.aplicaA(p) || p.isInsideVehicle() || p.isFlying() || p.isGliding() || !p.isOnGround()) {
                continue;
            }
            int max = profundidadMaxima(p.getLocation());
            double seg = expuesto.getOrDefault(id, 0.0);
            if (max < nivel1) {
                seg = Math.max(0.0, seg - 1.0);
                expuesto.put(id, seg);
                continue;
            }
            seg += PERIODO / 20.0;
            expuesto.put(id, seg);

            boolean fuerte = max >= nivel2;
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, fuerte ? 1 : 0, false, false, true));
            boolean acostumbrado = seg >= habituacion;
            if (!acostumbrado && !p.isSneaking()) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, fuerte ? 100 : 80, 0, false, false, true));
            }
            if (fuerte && !acostumbrado) {
                p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.7f, 1.2f);
            }
        }
    }

    private int profundidadMaxima(Location l) {
        World w = l.getWorld();
        int bx = l.getBlockX();
        int by = l.getBlockY() - 1;
        int bz = l.getBlockZ();
        int max = 0;
        for (int[] v : VECINOS) {
            max = Math.max(max, profundidad(w, bx + v[0], by, bz + v[1]));
        }
        return max;
    }

    private int profundidad(World w, int x, int y, int z) {
        int d = 0;
        while (d < 40 && y - d > w.getMinHeight()) {
            if (!w.getBlockAt(x, y - d, z).getType().isAir()) {
                break;
            }
            d++;
        }
        return d;
    }
}
