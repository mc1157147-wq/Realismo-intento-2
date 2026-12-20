package dev.realismo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerBedEnterEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Sueno: a veces no consigues dormir (insomnio) y a veces tienes una pesadilla que te despierta.
 * Tras una pesadilla hay una resaca con ruidos falsos, y una fogata encendida cerca puede calmarte.
 */
public final class SuenoModulo implements Modulo, Listener {

    private static final Sound[] RUIDOS_FALSOS = {
            Sound.ENTITY_CREEPER_PRIMED, Sound.ENTITY_ZOMBIE_AMBIENT, Sound.ENTITY_SKELETON_AMBIENT,
            Sound.ENTITY_SPIDER_AMBIENT, Sound.BLOCK_GRAVEL_STEP, Sound.AMBIENT_CAVE
    };

    private final RealismoPlugin plugin;
    private final Map<UUID, Long> sinSueno = new HashMap<>();
    private final Map<UUID, Long> resaca = new HashMap<>();
    private final Map<UUID, BukkitTask> pesadillas = new HashMap<>();
    private BukkitTask tarea;

    public SuenoModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        tarea = Bukkit.getScheduler().runTaskTimer(plugin, this::tickResaca, 20L, 20L);
    }

    @Override
    public void desactivar() {
        if (tarea != null) {
            tarea.cancel();
        }
        for (BukkitTask t : pesadillas.values()) {
            t.cancel();
        }
        pesadillas.clear();
        HandlerList.unregisterAll(this);
        sinSueno.clear();
        resaca.clear();
    }

    // ---------------- Al acostarse ----------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void alAcostarse(PlayerBedEnterEvent e) {
        if (e.getBedEnterResult() != PlayerBedEnterEvent.BedEnterResult.OK) {
            return;
        }
        Player p = e.getPlayer();
        if (!cfg().getBoolean("sueno.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        UUID id = p.getUniqueId();
        long ahora = System.currentTimeMillis();

        if (plugin.sangrado().estaSangrando(p)) {
            e.setCancelled(true);
            p.sendActionBar(plugin.msg("sueno-herida"));
            return;
        }
        if (sinSueno.getOrDefault(id, 0L) > ahora) {
            e.setCancelled(true);
            p.sendActionBar(plugin.msg("sueno-inquieto"));
            return;
        }

        double insomnio = cfg().getDouble("sueno.probabilidad-insomnio", 0.15);
        double pesadilla = cfg().getDouble("sueno.probabilidad-pesadilla", 0.20);
        if (p.getWorld().isThundering()) {
            pesadilla += cfg().getDouble("sueno.bonus-tormenta", 0.10);
        }
        double factor = plugin.refugio().factorSueno(p);
        insomnio *= factor;
        pesadilla *= factor;
        double tirada = ThreadLocalRandom.current().nextDouble();
        long espera = cfg().getLong("sueno.enfriamiento-segundos", 60) * 1000L;

        if (tirada < insomnio) {
            e.setCancelled(true);
            sinSueno.put(id, ahora + espera);
            p.sendActionBar(plugin.msg("sueno-insomnio"));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.6f, 0.7f);
        } else if (tirada < insomnio + pesadilla) {
            sinSueno.put(id, ahora + espera);
            iniciarPesadilla(p);
        }
    }

    private void iniciarPesadilla(Player p) {
        UUID id = p.getUniqueId();
        final int despertarEn = 40 + ThreadLocalRandom.current().nextInt(51);
        BukkitTask t = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                ticks++;
                if (!p.isOnline() || p.isDead()) {
                    pesadillas.remove(id);
                    cancel();
                    return;
                }
                if (!p.isSleeping()) {
                    if (ticks > 6) { // si se levanto antes, se cancela
                        pesadillas.remove(id);
                        cancel();
                    }
                    return;
                }
                if (ticks == 20) {
                    p.playSound(p.getLocation(), Sound.ENTITY_WARDEN_HEARTBEAT, 1.0f, 1.0f);
                }
                if (ticks == 40) {
                    p.playSound(p.getLocation(), Sound.AMBIENT_CAVE, 1.0f, 0.8f);
                }
                if (ticks >= despertarEn) {
                    pesadillas.remove(id);
                    cancel();
                    despertarAsustado(p);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        pesadillas.put(id, t);
    }

    private void despertarAsustado(Player p) {
        p.wakeup(true);
        p.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 240, 0, false, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 0, false, true, true));
        p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 160, 0, false, true, true));
        p.playSound(p.getLocation(), Sound.ENTITY_ENDERMAN_SCREAM, 0.8f, 0.6f);
        p.showTitle(Title.title(plugin.msg("pesadilla"), plugin.msg("pesadilla-sub")));
        long ms = cfg().getLong("sueno.resaca-segundos", 180) * 1000L;
        resaca.put(p.getUniqueId(), System.currentTimeMillis() + ms);
    }

    // ---------------- Resaca y fogata (cada segundo) ----------------

    private void tickResaca() {
        long ahora = System.currentTimeMillis();
        for (UUID id : new ArrayList<>(resaca.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline()) {
                continue;
            }
            if (resaca.get(id) <= ahora) {
                resaca.remove(id);
                continue;
            }
            // Ruidos falsos a tu espalda
            if (ThreadLocalRandom.current().nextDouble() < 0.06) {
                Location detras = p.getLocation().add(p.getLocation().getDirection().multiply(-4));
                Sound s = RUIDOS_FALSOS[ThreadLocalRandom.current().nextInt(RUIDOS_FALSOS.length)];
                p.playSound(detras, s, 1.0f, 1.0f);
            }
            // El calor de una fogata puede calmarte
            if (ThreadLocalRandom.current().nextDouble() < cfg().getDouble("sueno.probabilidad-fogata", 0.12)
                    && fogataCerca(p)) {
                calmar(p);
            }
        }
    }

    /** Si tienes resaca de una pesadilla, te calma (lo usan los refugios completos). */
    public void aliviar(Player p) {
        if (resaca.containsKey(p.getUniqueId())) {
            calmar(p);
        }
    }

    private void calmar(Player p) {
        UUID id = p.getUniqueId();
        resaca.remove(id);
        sinSueno.remove(id);
        p.removePotionEffect(PotionEffectType.DARKNESS);
        p.removePotionEffect(PotionEffectType.NAUSEA);
        p.removePotionEffect(PotionEffectType.SLOWNESS);
        plugin.miedo().calmar(p);
        p.sendActionBar(plugin.msg("fogata-calma"));
        p.playSound(p.getLocation(), Sound.BLOCK_CAMPFIRE_CRACKLE, 1.0f, 1.0f);
        p.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, p.getLocation().add(0, 1, 0), 10, 0.4, 0.5, 0.4, 0);
    }

    private boolean fogataCerca(Player p) {
        int radio = Math.max(1, cfg().getInt("sueno.radio-fogata", 4));
        Location l = p.getLocation();
        for (int dx = -radio; dx <= radio; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -radio; dz <= radio; dz++) {
                    Block b = l.getWorld().getBlockAt(l.getBlockX() + dx, l.getBlockY() + dy, l.getBlockZ() + dz);
                    Material m = b.getType();
                    if ((m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE)
                            && b.getBlockData() instanceof Campfire fogata && fogata.isLit()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    // ---------------- Limpieza ----------------

    @EventHandler
    public void alMorir(PlayerDeathEvent e) {
        UUID id = e.getEntity().getUniqueId();
        resaca.remove(id);
        BukkitTask t = pesadillas.remove(id);
        if (t != null) {
            t.cancel();
        }
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        BukkitTask t = pesadillas.remove(e.getPlayer().getUniqueId());
        if (t != null) {
            t.cancel();
        }
    }
}
