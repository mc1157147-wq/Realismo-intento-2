package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Sangrado equilibrado: solo lo provocan caidas fuertes y armas de hierro o mejores.
 * Es corto, no es mortal y la armadura reduce la probabilidad.
 */
public final class SangradoModulo implements Modulo, Listener {

    private static final class Estado {
        int restante;
        int desdeDano;

        Estado(int restante) {
            this.restante = restante;
        }
    }

    private final RealismoPlugin plugin;
    private final Map<UUID, Estado> sangrando = new HashMap<>();
    private final Map<UUID, Long> inmunes = new HashMap<>();
    private BukkitTask tarea;

    public SangradoModulo(RealismoPlugin plugin) {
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
        sangrando.clear();
        inmunes.clear();
    }

    // ---------------- API publica ----------------

    public boolean estaSangrando(Player p) {
        return sangrando.containsKey(p.getUniqueId());
    }

    public int segundosRestantes(Player p) {
        Estado e = sangrando.get(p.getUniqueId());
        return e == null ? 0 : e.restante;
    }

    public void detener(Player p) {
        if (sangrando.remove(p.getUniqueId()) != null) {
            quitarEfectos(p);
        }
    }

    public void empezar(Player p) {
        if (!cfg().getBoolean("sangrado.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        UUID id = p.getUniqueId();
        if (sangrando.containsKey(id)) {
            return;
        }
        Long hasta = inmunes.get(id);
        if (hasta != null && hasta > System.currentTimeMillis()) {
            return;
        }
        sangrando.put(id, new Estado(Math.max(1, cfg().getInt("sangrado.duracion-segundos", 15))));
        p.sendActionBar(plugin.msg("sangrando"));
        p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT, 0.6f, 0.7f);
    }

    // ---------------- Eventos ----------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void alRecibirDano(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !plugin.aplicaA(p)) {
            return;
        }
        if (e instanceof EntityDamageByEntityEvent porEntidad) {
            porArma(p, porEntidad);
            return;
        }
        if (e.getCause() == DamageCause.FALL) {
            double umbral = cfg().getDouble("sangrado.umbral-caida", 6.0);
            if (e.getFinalDamage() >= umbral && RealismoPlugin.suerte(cfg().getDouble("sangrado.probabilidad-caida", 0.6))) {
                empezar(p);
            }
        }
    }

    private void porArma(Player victima, EntityDamageByEntityEvent e) {
        Entity atacante = e.getDamager();
        if (!(atacante instanceof LivingEntity vivo)) {
            return;
        }
        if (e.getCause() != DamageCause.ENTITY_ATTACK && e.getCause() != DamageCause.ENTITY_SWEEP_ATTACK) {
            return;
        }
        EntityEquipment equipo = vivo.getEquipment();
        if (equipo == null) {
            return;
        }
        Material arma = equipo.getItemInMainHand().getType();
        if (!esArmaQueCorta(arma)) {
            return;
        }
        double prob = cfg().getDouble("sangrado.probabilidad-arma", 0.25);
        double reduccion = cfg().getDouble("sangrado.reduccion-por-pieza", 0.12);
        prob *= Math.max(0.0, 1.0 - reduccion * piezasDeArmadura(victima));
        if (RealismoPlugin.suerte(prob)) {
            empezar(victima);
        }
    }

    private boolean esArmaQueCorta(Material m) {
        for (String nombre : cfg().getStringList("sangrado.armas")) {
            Material lista = Material.matchMaterial(nombre);
            if (lista != null && lista == m) {
                return true;
            }
        }
        return false;
    }

    private int piezasDeArmadura(Player p) {
        int n = 0;
        for (ItemStack pieza : p.getInventory().getArmorContents()) {
            if (pieza != null && !pieza.getType().isAir()) {
                n++;
            }
        }
        return n;
    }

    @EventHandler
    public void alMorir(PlayerDeathEvent e) {
        sangrando.remove(e.getEntity().getUniqueId());
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        sangrando.remove(e.getPlayer().getUniqueId());
    }

    // ---------------- Bucle (cada segundo) ----------------

    private void tick() {
        int intervalo = Math.max(1, cfg().getInt("sangrado.intervalo-segundos", 3));
        long ahora = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Estado>> it = sangrando.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Estado> entrada = it.next();
            Player p = Bukkit.getPlayer(entrada.getKey());
            if (p == null || !p.isOnline() || p.isDead()) {
                it.remove();
                continue;
            }
            Estado s = entrada.getValue();
            s.restante--;
            s.desdeDano++;
            sangre(p);
            aplicarEfectos(p);
            if (s.desdeDano >= intervalo) {
                s.desdeDano = 0;
                dano(p);
            }
            if (s.restante <= 0) {
                it.remove();
                long inmunidad = cfg().getLong("sangrado.inmunidad-segundos", 30) * 1000L;
                inmunes.put(entrada.getKey(), ahora + inmunidad);
                quitarEfectos(p);
                p.sendActionBar(plugin.msg("sangrado-para"));
            }
        }
    }

    private void dano(Player p) {
        double dano = cfg().getDouble("sangrado.dano", 1.0);
        double margen = p.getHealth() - cfg().getDouble("sangrado.vida-minima", 2.0);
        double aplicar = Math.min(dano, margen);
        if (aplicar > 0) {
            p.damage(aplicar);
        }
    }

    private void sangre(Player p) {
        p.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(0, 1, 0), 8, 0.25, 0.4, 0.25, 0,
                new Particle.DustOptions(Color.fromRGB(140, 0, 0), 1.0f));
    }

    // ---------------- Efectos mientras sangras ----------------

    private int duracionEfectos() {
        return Math.max(20, cfg().getInt("sangrado.efectos.duracion-ticks", 50));
    }

    private void aplicarEfectos(Player p) {
        int ticks = duracionEfectos();
        if (cfg().getBoolean("sangrado.efectos.lentitud", true)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, ticks,
                    cfg().getInt("sangrado.efectos.nivel-lentitud", 0), false, true, true));
        }
        if (cfg().getBoolean("sangrado.efectos.hambre", true)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.HUNGER, ticks,
                    cfg().getInt("sangrado.efectos.nivel-hambre", 0), false, true, true));
        }
        if (cfg().getBoolean("sangrado.efectos.fatiga-minera", true)) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, ticks,
                    cfg().getInt("sangrado.efectos.nivel-fatiga-minera", 0), false, true, true));
        }
    }

    /** Quita los efectos del sangrado sin tocar los de otras fuentes (los nuestros son cortos). */
    private void quitarEfectos(Player p) {
        int ticks = duracionEfectos();
        PotionEffectType[] tipos = {PotionEffectType.SLOWNESS, PotionEffectType.HUNGER, PotionEffectType.MINING_FATIGUE};
        for (PotionEffectType tipo : tipos) {
            PotionEffect actual = p.getPotionEffect(tipo);
            if (actual != null && actual.getDuration() <= ticks) {
                p.removePotionEffect(tipo);
            }
        }
    }
}
