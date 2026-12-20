package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Refugios y humo.
 * Un refugio es un espacio cerrado (techo y paredes), bien iluminado y con al menos UN bloque abierto
 * al exterior por donde pueda salir el humo. Si ademas hay cama y fogata, da mas ventajas.
 * Una fogata encendida en un espacio sellado (sin salida de humo) intoxica y asfixia.
 */
public final class RefugioModulo implements Modulo, Listener {

    /** Resultado de analizar el espacio alrededor de un jugador. */
    public static final class Analisis {
        public boolean exterior;    // al aire libre (o en una dimension sin refugios)
        public boolean desbordado;  // espacio demasiado grande o demasiado abierto
        public int volumen;
        public int aberturas;       // bloques abiertos al exterior alcanzables desde dentro
        public int oscuras;         // celdas con poca luz
        public boolean cama;
        public boolean fogata;      // fogata encendida dentro
        public boolean humo;        // sellado (sin aberturas) y con fogata encendida
        public boolean valido;
        public int nivel;           // 0 = nada, 1 = refugio, 2 = + cama, 3 = + fogata
    }

    private static final int[][] DIRS = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}
    };

    private final RealismoPlugin plugin;
    private final Map<UUID, Analisis> cache = new HashMap<>();
    private final Map<UUID, Integer> exposicion = new HashMap<>();
    private BukkitTask tareaRefugio;
    private BukkitTask tareaHumo;

    public RefugioModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        tareaRefugio = Bukkit.getScheduler().runTaskTimer(plugin, this::tickRefugio, 60L, 60L);
        tareaHumo = Bukkit.getScheduler().runTaskTimer(plugin, this::tickHumo, 20L, 20L);
    }

    @Override
    public void desactivar() {
        if (tareaRefugio != null) {
            tareaRefugio.cancel();
        }
        if (tareaHumo != null) {
            tareaHumo.cancel();
        }
        HandlerList.unregisterAll(this);
        cache.clear();
        exposicion.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        cache.remove(e.getPlayer().getUniqueId());
        exposicion.remove(e.getPlayer().getUniqueId());
    }

    // ---------------- API publica ----------------

    /** Nivel de refugio del jugador segun el ultimo analisis (0 si no esta en un refugio). */
    public int nivel(Player p) {
        Analisis a = cache.get(p.getUniqueId());
        return a == null ? 0 : a.nivel;
    }

    /** Multiplicador de las probabilidades de insomnio y pesadilla segun el refugio donde duermes. */
    public double factorSueno(Player p) {
        if (!cfg().getBoolean("refugio.activado", true)) {
            return 1.0;
        }
        Analisis a = analizar(p.getLocation());
        return a.nivel >= 2 ? Math.max(0.0, 1.0 - cfg().getDouble("refugio.reduccion-sueno", 0.5)) : 1.0;
    }

    // ---------------- Analisis del espacio ----------------

    public Analisis analizar(Location inicio) {
        Analisis a = new Analisis();
        World w = inicio.getWorld();
        if (w == null || w.getEnvironment() != World.Environment.NORMAL) {
            a.exterior = true;
            return a;
        }
        int maxVolumen = Math.max(10, cfg().getInt("refugio.volumen-maximo", 400));
        int maxAberturas = Math.max(1, cfg().getInt("refugio.max-aberturas", 4));
        int luzMinima = cfg().getInt("refugio.luz-minima", 8);
        int maxOscuras = cfg().getInt("refugio.max-zonas-oscuras", 3);

        int sx = inicio.getBlockX();
        int sy = inicio.getBlockY();
        int sz = inicio.getBlockZ();
        if (expuesto(w, sx, sy, sz)) {
            a.exterior = true;
            return a;
        }

        Set<Long> visto = new HashSet<>();
        ArrayDeque<int[]> cola = new ArrayDeque<>();
        visto.add(clave(sx, sy, sz));
        cola.add(new int[]{sx, sy, sz});
        a.volumen = 1;
        if (w.getBlockAt(sx, sy, sz).getLightLevel() < luzMinima) {
            a.oscuras++;
        }

        while (!cola.isEmpty()) {
            int[] c = cola.poll();
            for (int[] d : DIRS) {
                int x = c[0] + d[0];
                int y = c[1] + d[1];
                int z = c[2] + d[2];
                if (y < w.getMinHeight() || y >= w.getMaxHeight()) {
                    continue;
                }
                if (!visto.add(clave(x, y, z))) {
                    continue;
                }
                Block b = w.getBlockAt(x, y, z);
                if (!b.isPassable()) {
                    Material m = b.getType();
                    if (Tag.BEDS.isTagged(m)) {
                        a.cama = true;
                    } else if ((m == Material.CAMPFIRE || m == Material.SOUL_CAMPFIRE)
                            && b.getBlockData() instanceof Campfire fogata && fogata.isLit()) {
                        a.fogata = true;
                    }
                    continue;
                }
                if (expuesto(w, x, y, z)) {
                    a.aberturas++; // salida al exterior: no se sigue por ahi
                    continue;
                }
                a.volumen++;
                if (a.volumen > maxVolumen) {
                    a.desbordado = true;
                    return a;
                }
                if (b.getLightLevel() < luzMinima) {
                    a.oscuras++;
                }
                cola.add(new int[]{x, y, z});
            }
        }

        a.humo = a.fogata && a.aberturas == 0;
        a.valido = a.aberturas >= 1 && a.aberturas <= maxAberturas && a.oscuras <= maxOscuras;
        a.nivel = !a.valido ? 0 : (a.cama ? (a.fogata ? 3 : 2) : 1);
        return a;
    }

    /** Una celda esta expuesta al cielo si no hay ningun bloque que frene el movimiento sobre ella. */
    private boolean expuesto(World w, int x, int y, int z) {
        return y > w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING);
    }

    private static long clave(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | ((y + 2048) & 0xFFFL);
    }

    // ---------------- Refugio: revision cada 3 segundos ----------------

    private void tickRefugio() {
        boolean activo = cfg().getBoolean("refugio.activado", true);
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!activo || !plugin.aplicaA(p)) {
                cache.remove(id);
                continue;
            }
            Analisis a = analizar(p.getLocation());
            Analisis previo = cache.put(id, a);
            int nivelPrevio = previo == null ? 0 : previo.nivel;
            boolean humoPrevio = previo != null && previo.humo;

            if (a.humo && !humoPrevio) {
                p.sendActionBar(plugin.msg("humo-aviso"));
            } else if (a.nivel > nivelPrevio) {
                p.sendActionBar(plugin.msg("refugio-nivel" + a.nivel));
            }
            beneficios(p, a);
        }
    }

    private void beneficios(Player p, Analisis a) {
        if (a.nivel >= 1) {
            plugin.miedo().calmar(p);
        }
        if (a.nivel >= 2 && !plugin.sangrado().estaSangrando(p)) {
            double max = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue();
            if (p.getHealth() < max) {
                p.setHealth(Math.min(max, p.getHealth() + cfg().getDouble("refugio.regeneracion", 0.5)));
            }
        }
        if (a.nivel >= 3) {
            plugin.sueno().aliviar(p);
        }
    }

    // ---------------- Humo: cada segundo ----------------

    private void tickHumo() {
        if (!cfg().getBoolean("humo.activado", true)) {
            return;
        }
        int tos = cfg().getInt("humo.segundos-tos", 3);
        int intoxicado = cfg().getInt("humo.segundos-intoxicado", 6);
        int asfixia = cfg().getInt("humo.segundos-asfixia", 18);
        int intervalo = Math.max(1, cfg().getInt("humo.intervalo-dano-segundos", 2));

        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Analisis a = cache.get(id);
            boolean enHumo = a != null && a.humo && plugin.aplicaA(p);
            int e = exposicion.getOrDefault(id, 0);
            e = enHumo ? e + 1 : Math.max(0, e - 2);
            if (e == 0) {
                exposicion.remove(id);
            } else {
                exposicion.put(id, e);
            }
            if (!enHumo) {
                continue;
            }

            p.getWorld().spawnParticle(Particle.SMOKE, p.getLocation().add(0, 1.2, 0), 6, 0.4, 0.4, 0.4, 0.01);
            if (e == tos) {
                p.sendActionBar(plugin.msg("humo-tos"));
                p.playSound(p.getLocation(), Sound.BLOCK_CAMPFIRE_CRACKLE, 1.0f, 0.6f);
            }
            if (e >= intoxicado) {
                if (e == intoxicado) {
                    p.sendActionBar(plugin.msg("humo-intoxicado"));
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0, false, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 120, 0, false, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1, false, false, true));
                p.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 120, 0, false, false, true));
            }
            if (e >= asfixia && (e - asfixia) % intervalo == 0) {
                double dano = cfg().getDouble("humo.dano", 1.0);
                if (!cfg().getBoolean("humo.puede-matar", false)) {
                    dano = Math.min(dano, p.getHealth() - 1.0);
                }
                if (dano > 0) {
                    p.damage(dano);
                }
            }
        }
    }
}
