package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Ruido: correr y picar hacen ruido. Si hay mucho ruido en un sitio oscuro, puede aparecer
 * un mob cerca que te ha oido. Nunca hay mas de unos pocos a la vez.
 */
public final class RuidoModulo implements Modulo, Listener {

    private static final String ETIQUETA = "realismo_ruido";
    private static final EntityType[] TIPOS = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER};

    private final RealismoPlugin plugin;
    private final Map<UUID, Double> ruido = new HashMap<>();
    private final Map<UUID, Long> enfriamiento = new HashMap<>();
    private BukkitTask tarea;

    public RuidoModulo(RealismoPlugin plugin) {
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
        ruido.clear();
        enfriamiento.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        ruido.remove(e.getPlayer().getUniqueId());
        enfriamiento.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void alRomper(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!cfg().getBoolean("ruido.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        if (Util.esHerramientaDeMinar(p.getInventory().getItemInMainHand().getType())) {
            ruido.merge(p.getUniqueId(), cfg().getDouble("ruido.picar-por-bloque", 15), Double::sum);
        }
    }

    private void tick() {
        if (!cfg().getBoolean("ruido.activado", true)) {
            return;
        }
        double umbral = cfg().getDouble("ruido.umbral", 100);
        double decae = cfg().getDouble("ruido.decaimiento-por-segundo", 4);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!plugin.aplicaA(p)) {
                ruido.remove(id);
                continue;
            }
            double r = ruido.getOrDefault(id, 0.0);
            if (p.isSprinting()) {
                r += cfg().getDouble("ruido.correr-por-segundo", 8);
            }
            r = Math.max(0.0, r - decae);
            if (r >= umbral) {
                r = 0.0;
                intentar(p);
            }
            ruido.put(id, r);
        }
    }

    private void intentar(Player p) {
        long ahora = System.currentTimeMillis();
        if (enfriamiento.getOrDefault(p.getUniqueId(), 0L) > ahora) {
            return;
        }
        if (plugin.refugio().nivel(p) >= 1) {
            return; // dentro de un refugio no te oyen
        }
        World w = p.getWorld();
        if (w.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        if (p.getLocation().getBlock().getLightLevel() > 7) {
            return; // solo en sitios oscuros
        }
        if (!RealismoPlugin.suerte(cfg().getDouble("ruido.probabilidad", 0.35))) {
            return;
        }
        if (aparecer(p)) {
            enfriamiento.put(p.getUniqueId(), ahora + cfg().getLong("ruido.enfriamiento-segundos", 30) * 1000L);
        }
    }

    private boolean aparecer(Player p) {
        int cerca = 0;
        for (Entity e : p.getNearbyEntities(40, 20, 40)) {
            if (e.getScoreboardTags().contains(ETIQUETA)) {
                cerca++;
            }
        }
        if (cerca >= cfg().getInt("ruido.maximo-cerca", 4)) {
            return false;
        }
        World w = p.getWorld();
        Location base = p.getLocation();
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        for (int intento = 0; intento < 8; intento++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = 6 + rnd.nextDouble() * 3;
            int x = base.getBlockX() + (int) Math.round(Math.cos(ang) * dist);
            int z = base.getBlockZ() + (int) Math.round(Math.sin(ang) * dist);
            Location sitio = buscarSitio(w, x, base.getBlockY(), z);
            if (sitio == null) {
                continue;
            }
            Entity mob = w.spawnEntity(sitio, TIPOS[rnd.nextInt(TIPOS.length)]);
            mob.addScoreboardTag(ETIQUETA);
            if (mob instanceof Mob m) {
                m.setTarget(p); // te ha oido
            }
            w.playSound(sitio, Sound.ENTITY_ZOMBIE_AMBIENT, 1.0f, 0.7f);
            return true;
        }
        return false;
    }

    private Location buscarSitio(World w, int x, int yBase, int z) {
        for (int dy = 2; dy >= -3; dy--) {
            int y = yBase + dy;
            Block pies = w.getBlockAt(x, y, z);
            Block cabeza = w.getBlockAt(x, y + 1, z);
            Block suelo = w.getBlockAt(x, y - 1, z);
            if (pies.isPassable() && !pies.isLiquid() && cabeza.isPassable() && !cabeza.isLiquid()
                    && suelo.getType().isSolid()) {
                return new Location(w, x + 0.5, y, z + 0.5);
            }
        }
        return null;
    }
}
