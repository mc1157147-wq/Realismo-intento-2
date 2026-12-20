package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Sound;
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
 * Miedo a la oscuridad: en sitios muy oscuros se acumula miedo (latidos y, despues, oscuridad).
 * Se quita con luz o llevando una antorcha o linterna en la mano.
 */
public final class MiedoModulo implements Modulo, Listener {

    private static final int MAXIMO = 60;

    private final RealismoPlugin plugin;
    private final Map<UUID, Integer> miedo = new HashMap<>();
    private BukkitTask tarea;

    public MiedoModulo(RealismoPlugin plugin) {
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
        miedo.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        miedo.remove(e.getPlayer().getUniqueId());
    }

    public void calmar(Player p) {
        miedo.put(p.getUniqueId(), 0);
    }

    private void tick() {
        boolean activo = cfg().getBoolean("miedo.activado", true);
        int inquieto = cfg().getInt("miedo.segundos-inquieto", 10);
        int pavor = cfg().getInt("miedo.segundos-pavor", 25);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!activo || !plugin.aplicaA(p)) {
                miedo.remove(id);
                continue;
            }
            boolean oscuro = Util.luzBruta(p) <= 3 && !Util.llevaLuz(p);
            int m = miedo.getOrDefault(id, 0);
            m = oscuro ? Math.min(MAXIMO, m + 1) : Math.max(0, m - 3);
            miedo.put(id, m);

            if (m == inquieto && oscuro) {
                p.sendActionBar(plugin.msg("miedo-inquieto"));
            }
            if (m >= inquieto && m % 2 == 0) {
                p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 0.8f, 1.0f);
            }
            if (m >= pavor) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 80, 0, false, false, true));
                if (m % 3 == 0) {
                    p.playSound(p.getLocation(), Sound.AMBIENT_CAVE, 0.8f, 0.7f);
                }
            }
        }
    }
}
