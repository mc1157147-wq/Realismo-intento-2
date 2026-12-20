package dev.realismo;

import io.papermc.paper.event.player.PlayerJumpEvent;
import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Fracturas: una caida muy fuerte puede romperte la pierna (no puedes saltar ni correr y vas lento).
 * Se cura sola con el tiempo o al instante con una ferula, que deja una cojera corta.
 */
public final class FracturaModulo implements Modulo, Listener {

    private static final int TICKS_LENTITUD = 50;

    private final RealismoPlugin plugin;
    private final Map<UUID, Long> hasta = new HashMap<>();
    private final Map<UUID, BukkitTask> aplicando = new HashMap<>();
    private BukkitTask tarea;

    public FracturaModulo(RealismoPlugin plugin) {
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
        for (BukkitTask t : aplicando.values()) {
            t.cancel();
        }
        aplicando.clear();
        HandlerList.unregisterAll(this);
        hasta.clear();
    }

    public boolean estaFracturado(Player p) {
        Long fin = hasta.get(p.getUniqueId());
        return fin != null && fin > System.currentTimeMillis();
    }

    // ---------------- Cuando se produce ----------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void alCaer(EntityDamageEvent e) {
        if (e.getCause() != DamageCause.FALL || !(e.getEntity() instanceof Player p) || !plugin.aplicaA(p)) {
            return;
        }
        if (!cfg().getBoolean("fractura.activado", true) || estaFracturado(p)) {
            return;
        }
        if (e.getFinalDamage() >= cfg().getDouble("fractura.umbral-caida", 8.0)
                && RealismoPlugin.suerte(cfg().getDouble("fractura.probabilidad", 0.4))) {
            long ms = cfg().getLong("fractura.duracion-segundos", 75) * 1000L;
            hasta.put(p.getUniqueId(), System.currentTimeMillis() + ms);
            p.sendActionBar(plugin.msg("fractura"));
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_PLAYER_BIG_FALL, 1.0f, 0.6f);
        }
    }

    // ---------------- Efectos de la fractura ----------------

    @EventHandler
    public void alSaltar(PlayerJumpEvent e) {
        if (estaFracturado(e.getPlayer())) {
            e.setCancelled(true);
            e.getPlayer().sendActionBar(plugin.msg("salto-bloqueado"));
        }
    }

    @EventHandler
    public void alCorrer(PlayerToggleSprintEvent e) {
        if (e.isSprinting() && estaFracturado(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    private void tick() {
        long ahora = System.currentTimeMillis();
        Iterator<Map.Entry<UUID, Long>> it = hasta.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> entrada = it.next();
            Player p = Bukkit.getPlayer(entrada.getKey());
            if (entrada.getValue() <= ahora) {
                it.remove();
                if (p != null && p.isOnline()) {
                    p.sendActionBar(plugin.msg("fractura-sana"));
                }
                continue;
            }
            if (p != null && p.isOnline()) {
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, TICKS_LENTITUD,
                        cfg().getInt("fractura.nivel-lentitud", 1), false, true, true));
                if (p.isSprinting()) {
                    p.setSprinting(false);
                }
            }
        }
    }

    @EventHandler
    public void alMorir(PlayerDeathEvent e) {
        hasta.remove(e.getEntity().getUniqueId());
        cancelar(e.getEntity());
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        cancelar(e.getPlayer());
    }

    // ---------------- Uso de la ferula ----------------

    @EventHandler
    public void alUsar(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action accion = e.getAction();
        if (accion != Action.RIGHT_CLICK_AIR && accion != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!plugin.items().esFerula(e.getItem())) {
            return;
        }
        if (accion == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !e.getPlayer().isSneaking()) {
            return;
        }
        e.setUseItemInHand(Event.Result.DENY);
        comenzar(e.getPlayer());
    }

    @EventHandler
    public void alRecibirDano(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getCause() != DamageCause.CUSTOM
                && aplicando.containsKey(p.getUniqueId())) {
            cancelar(p);
            p.sendActionBar(plugin.msg("ferula-interrumpida"));
        }
    }

    private void comenzar(Player p) {
        UUID id = p.getUniqueId();
        if (aplicando.containsKey(id)) {
            return;
        }
        if (!estaFracturado(p)) {
            p.sendActionBar(plugin.msg("ferula-no-necesaria"));
            return;
        }
        final int total = Math.max(1, cfg().getInt("fractura.ferula-ticks", 60));
        final int ranura = p.getInventory().getHeldItemSlot();
        p.sendActionBar(plugin.msg("ferula-colocando"));

        BukkitTask t = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                boolean sigue = p.isOnline() && !p.isDead()
                        && p.getInventory().getHeldItemSlot() == ranura
                        && plugin.items().esFerula(p.getInventory().getItemInMainHand());
                if (!sigue) {
                    cancelar(p);
                    return;
                }
                ticks++;
                if (ticks % 8 == 0) {
                    p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.6f, 1.2f);
                }
                if (ticks >= total) {
                    terminar(p);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        aplicando.put(id, t);
    }

    private void terminar(Player p) {
        cancelar(p);
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (!plugin.items().esFerula(mano)) {
            return;
        }
        mano.setAmount(mano.getAmount() - 1);
        p.getInventory().setItemInMainHand(mano.getAmount() <= 0 ? null : mano);

        hasta.remove(p.getUniqueId());
        PotionEffect actual = p.getPotionEffect(PotionEffectType.SLOWNESS);
        if (actual != null && actual.getDuration() <= TICKS_LENTITUD) {
            p.removePotionEffect(PotionEffectType.SLOWNESS);
        }
        int cojera = Math.max(0, cfg().getInt("fractura.cojera-segundos", 15));
        if (cojera > 0) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, cojera * 20, 0, false, true, true));
        }
        p.sendActionBar(plugin.msg("ferula-puesta"));
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.8, 0), 3, 0.3, 0.2, 0.3, 0);
    }

    private void cancelar(Player p) {
        BukkitTask t = aplicando.remove(p.getUniqueId());
        if (t != null) {
            t.cancel();
        }
    }
}
