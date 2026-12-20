package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Tropiezos y resbalones: frecuentes pero suaves.
 * Agacharse te hace inmune, las botas reducen la probabilidad y el hielo y la lluvia la aumentan.
 */
public final class TropiezoModulo implements Modulo, Listener {

    private static final int PERIODO_TICKS = 10;

    private final RealismoPlugin plugin;
    private final Map<UUID, Location> ultima = new HashMap<>();
    private final Map<UUID, Long> enfriamiento = new HashMap<>();
    private BukkitTask tarea;

    public TropiezoModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        tarea = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, PERIODO_TICKS, PERIODO_TICKS);
    }

    @Override
    public void desactivar() {
        if (tarea != null) {
            tarea.cancel();
        }
        HandlerList.unregisterAll(this);
        ultima.clear();
        enfriamiento.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        ultima.remove(e.getPlayer().getUniqueId());
        enfriamiento.remove(e.getPlayer().getUniqueId());
    }

    private void tick() {
        boolean activo = cfg().getBoolean("tropiezo.activado", true);
        long ahora = System.currentTimeMillis();
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Location actual = p.getLocation();
            Location previa = ultima.put(id, actual);
            if (!activo || previa == null || previa.getWorld() != actual.getWorld()) {
                continue;
            }
            if (!plugin.aplicaA(p) || p.isInsideVehicle() || p.isGliding() || p.isFlying()
                    || p.isSwimming() || p.isInWater() || p.isSneaking() || !p.isOnGround()) {
                continue;
            }
            double dx = actual.getX() - previa.getX();
            double dz = actual.getZ() - previa.getZ();
            if (Math.sqrt(dx * dx + dz * dz) < 0.3) {
                continue; // quieto
            }
            if (enfriamiento.getOrDefault(id, 0L) > ahora) {
                continue;
            }

            double porSegundo = cfg().getDouble(p.isSprinting() ? "tropiezo.probabilidad-correr" : "tropiezo.probabilidad-caminar", 0.01);
            double mult = 1.0;
            boolean resbalon = false;
            if (esHielo(actual.clone().subtract(0, 0.2, 0).getBlock().getType())) {
                mult *= cfg().getDouble("tropiezo.multiplicador-hielo", 3.0);
                resbalon = true;
            }
            if (lloviendoSobre(p)) {
                mult *= cfg().getDouble("tropiezo.multiplicador-lluvia", 1.8);
                resbalon = true;
            }
            if (p.getInventory().getBoots() != null) {
                mult *= cfg().getDouble("tropiezo.multiplicador-botas", 0.5);
            }
            // Se comprueba cada medio segundo, asi que se reparte la probabilidad por segundo.
            double prob = Math.min(1.0, porSegundo * mult * (PERIODO_TICKS / 20.0));
            if (RealismoPlugin.suerte(prob)) {
                tropezar(p, resbalon);
                enfriamiento.put(id, ahora + cfg().getLong("tropiezo.enfriamiento-segundos", 15) * 1000L);
            }
        }
    }

    private boolean esHielo(Material m) {
        return m == Material.ICE || m == Material.PACKED_ICE || m == Material.BLUE_ICE || m == Material.FROSTED_ICE;
    }

    private boolean lloviendoSobre(Player p) {
        World w = p.getWorld();
        if (!w.hasStorm()) {
            return false;
        }
        Location l = p.getLocation();
        if (w.getHighestBlockYAt(l) > l.getBlockY()) {
            return false; // hay techo
        }
        Block b = l.getBlock();
        return b.getTemperature() <= 0.95; // en biomas muy calientes no llueve
    }

    private void tropezar(Player p, boolean resbalon) {
        int ticks = cfg().getInt("tropiezo.duracion-ticks", 30);
        int nivel = cfg().getInt("tropiezo.nivel-lentitud", 1);
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks, nivel, false, true, true));

        Vector dir = p.getLocation().getDirection().setY(0);
        if (dir.lengthSquared() > 0.0001) {
            dir.normalize().multiply(resbalon ? 0.55 : 0.35);
            p.setVelocity(p.getVelocity().add(dir).setY(0.15));
        }

        double dano = cfg().getDouble("tropiezo.dano", 0.0);
        if (dano > 0 && p.getHealth() > dano + 1.0) {
            p.damage(dano);
        }
        p.getWorld().playSound(p.getLocation(), Sound.BLOCK_GRAVEL_STEP, 0.8f, 0.7f);
        p.getWorld().spawnParticle(Particle.CLOUD, p.getLocation().add(0, 0.1, 0), 6, 0.25, 0.05, 0.25, 0.02);
        p.sendActionBar(plugin.msg(resbalon ? "resbalon" : "tropiezo"));
    }
}
