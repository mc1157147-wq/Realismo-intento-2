package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Uso de las vendas: clic derecho, tarda un momento y se interrumpe si te hieren. */
public final class VendaModulo implements Modulo, Listener {

    private final RealismoPlugin plugin;
    private final SangradoModulo sangrado;
    private final Map<UUID, BukkitTask> aplicando = new HashMap<>();

    public VendaModulo(RealismoPlugin plugin, SangradoModulo sangrado) {
        this.plugin = plugin;
        this.sangrado = sangrado;
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void desactivar() {
        for (BukkitTask t : aplicando.values()) {
            t.cancel();
        }
        aplicando.clear();
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void alEntrar(PlayerJoinEvent e) {
        plugin.items().descubrirRecetas(e.getPlayer());
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        cancelar(e.getPlayer());
    }

    @EventHandler
    public void alUsar(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action accion = e.getAction();
        if (accion != Action.RIGHT_CLICK_AIR && accion != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!plugin.items().esVenda(e.getItem())) {
            return;
        }
        // Si haces clic en algo interactivo (cofre, puerta...) no se usa la venda, salvo agachado.
        if (accion == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !e.getPlayer().isSneaking()) {
            return;
        }
        e.setUseItemInHand(Event.Result.DENY);
        comenzar(e.getPlayer());
    }

    /** Si recibes dano de otra fuente mientras te vendas, se interrumpe. */
    @EventHandler
    public void alRecibirDano(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p && e.getCause() != EntityDamageEvent.DamageCause.CUSTOM
                && aplicando.containsKey(p.getUniqueId())) {
            cancelar(p);
            p.sendActionBar(plugin.msg("venda-interrumpida"));
        }
    }

    private void comenzar(Player p) {
        UUID id = p.getUniqueId();
        if (aplicando.containsKey(id)) {
            return;
        }
        double vidaMax = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue();
        if (!sangrado.estaSangrando(p) && p.getHealth() >= vidaMax - 0.01) {
            p.sendActionBar(plugin.msg("venda-no-necesaria"));
            return;
        }
        final int total = Math.max(1, plugin.getConfig().getInt("vendas.tiempo-aplicar-ticks", 30));
        final int ranura = p.getInventory().getHeldItemSlot();
        p.sendActionBar(plugin.msg("vendando"));

        BukkitTask tarea = new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                boolean sigueIgual = p.isOnline() && !p.isDead()
                        && p.getInventory().getHeldItemSlot() == ranura
                        && plugin.items().esVenda(p.getInventory().getItemInMainHand());
                if (!sigueIgual) {
                    cancelar(p);
                    return;
                }
                t++;
                if (t % 6 == 0) {
                    p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.6f, 1.4f);
                }
                if (t >= total) {
                    terminar(p);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        aplicando.put(id, tarea);
    }

    private void terminar(Player p) {
        cancelar(p);
        ItemStack mano = p.getInventory().getItemInMainHand();
        if (!plugin.items().esVenda(mano)) {
            return;
        }
        mano.setAmount(mano.getAmount() - 1);
        p.getInventory().setItemInMainHand(mano.getAmount() <= 0 ? null : mano);

        sangrado.detener(p);
        double vidaMax = p.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH).getValue();
        double cura = plugin.getConfig().getDouble("vendas.curar-vida", 2.0);
        p.setHealth(Math.min(vidaMax, p.getHealth() + cura));
        p.sendActionBar(plugin.msg("vendado"));
        p.getWorld().spawnParticle(Particle.HEART, p.getLocation().add(0, 1.8, 0), 4, 0.3, 0.2, 0.3, 0);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.8f, 0.8f);
    }

    private void cancelar(Player p) {
        BukkitTask t = aplicando.remove(p.getUniqueId());
        if (t != null) {
            t.cancel();
        }
    }
}
