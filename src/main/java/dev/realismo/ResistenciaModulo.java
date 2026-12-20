package dev.realismo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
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
 * Resistencia al correr. Te quedas sin aliento tras unos segundos corriendo,
 * pero recuperas rapido si paras. Estar bien alimentado aumenta el aliento.
 */
public final class ResistenciaModulo implements Modulo, Listener {

    private static final int PERIODO = 2;

    private static final class Estado {
        double aliento;
        boolean agotado;
        Location ultima;

        Estado(double aliento) {
            this.aliento = aliento;
        }
    }

    private final RealismoPlugin plugin;
    private final Map<UUID, Estado> estados = new HashMap<>();
    private BukkitTask tarea;

    public ResistenciaModulo(RealismoPlugin plugin) {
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
        estados.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        estados.remove(e.getPlayer().getUniqueId());
    }

    /** Aliento maximo en ticks de carrera. */
    private double maximo(Player p) {
        double base = Math.max(1.0, cfg().getDouble("resistencia.segundos-correr", 18)) * 20.0;
        int comida = p.getFoodLevel();
        if (comida >= 18) {
            base *= cfg().getDouble("resistencia.bonus-bien-alimentado", 1.25);
        } else if (comida <= 10) {
            base *= cfg().getDouble("resistencia.penalizacion-hambriento", 0.7);
        }
        return base;
    }

    private void tick() {
        if (!cfg().getBoolean("resistencia.activado", true)) {
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            Estado s = estados.computeIfAbsent(p.getUniqueId(), k -> new Estado(maximo(p)));
            Location actual = p.getLocation();
            boolean seMueve = s.ultima != null && s.ultima.getWorld() == actual.getWorld()
                    && distanciaHorizontal(s.ultima, actual) > 0.05;
            s.ultima = actual;
            if (!plugin.aplicaA(p)) {
                s.agotado = false;
                continue;
            }

            double max = maximo(p);
            if (p.isSprinting() && !s.agotado) {
                s.aliento -= PERIODO;
            } else {
                double rec = seMueve
                        ? cfg().getDouble("resistencia.recuperacion-caminando", 0.7)
                        : cfg().getDouble("resistencia.recuperacion-quieto", 1.5);
                s.aliento += rec * PERIODO;
            }
            s.aliento = Math.max(0.0, Math.min(max, s.aliento));

            if (!s.agotado && s.aliento <= 0.0) {
                s.agotado = true;
                p.sendActionBar(plugin.msg("sin-aliento"));
                p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_BREATH, 1.0f, 0.8f);
                p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 1.5, 0), 6, 0.2, 0.1, 0.2, 0.02);
            }
            if (s.agotado) {
                if (p.isSprinting()) {
                    p.setSprinting(false);
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20,
                        cfg().getInt("resistencia.nivel-lentitud", 0), false, false, true));
                if (s.aliento >= max * cfg().getDouble("resistencia.recuperar-fraccion", 0.35)) {
                    s.agotado = false;
                    p.sendActionBar(plugin.msg("aliento-recuperado"));
                }
            } else if (p.isSprinting() && s.aliento < max * 0.6) {
                p.sendActionBar(barra(s.aliento / max));
            }
        }
    }

    private static double distanciaHorizontal(Location a, Location b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static Component barra(double fraccion) {
        int llenos = (int) Math.round(Math.max(0.0, Math.min(1.0, fraccion)) * 10);
        NamedTextColor color = fraccion > 0.35 ? NamedTextColor.YELLOW : NamedTextColor.RED;
        return Component.text("Aliento ", NamedTextColor.GRAY)
                .append(Component.text("▮".repeat(llenos), color))
                .append(Component.text("▯".repeat(10 - llenos), NamedTextColor.DARK_GRAY));
    }
}
