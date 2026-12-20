package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Brazos cansados (version suave): picar muchos bloques seguidos acumula esfuerzo.
 * Primero hay un aviso; si sigues, un calambre breve (pausa corta) y puedes continuar.
 * Los guantes, la eficiencia y la prisa reducen el esfuerzo.
 */
public final class BrazosModulo implements Modulo, Listener {

    private static final class Estado {
        double esfuerzo;
        boolean cansado;
        boolean avisado;
        int pausa; // segundos que quedan de calambre
    }

    private final RealismoPlugin plugin;
    private final Map<UUID, Estado> estados = new HashMap<>();
    private BukkitTask tarea;

    public BrazosModulo(RealismoPlugin plugin) {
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
        estados.clear();
    }

    @EventHandler
    public void alSalir(PlayerQuitEvent e) {
        estados.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void alRomper(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!cfg().getBoolean("brazos.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        ItemStack herramienta = p.getInventory().getItemInMainHand();
        String nombre = herramienta.getType().name();
        if (!(nombre.endsWith("_PICKAXE") || nombre.endsWith("_AXE") || nombre.endsWith("_SHOVEL"))) {
            return;
        }
        Estado s = estados.computeIfAbsent(p.getUniqueId(), k -> new Estado());
        if (s.cansado) {
            return; // durante el calambre no se acumula mas
        }

        double gana = cfg().getDouble("brazos.ganancia-por-bloque", 40);
        if (plugin.items().esGuantes(p.getInventory().getItemInOffHand())) {
            gana *= cfg().getDouble("brazos.factor-guantes", 0.6);
        }
        int eficiencia = herramienta.getEnchantmentLevel(Enchantment.EFFICIENCY);
        if (eficiencia > 0) {
            gana *= Math.max(0.2, 1.0 - cfg().getDouble("brazos.reduccion-por-eficiencia", 0.12) * eficiencia);
        }
        if (p.hasPotionEffect(PotionEffectType.HASTE)) {
            gana *= cfg().getDouble("brazos.factor-prisa", 0.5);
        }

        s.esfuerzo = Math.min(5000.0, s.esfuerzo + gana);
        double umbral = Math.max(1.0, cfg().getDouble("brazos.umbral", 1400));
        if (s.esfuerzo >= umbral) {
            s.cansado = true;
            s.pausa = Math.max(1, cfg().getInt("brazos.pausa-segundos", 6));
            p.sendActionBar(plugin.msg("brazos-cansados"));
            aplicarFatiga(p);
        } else if (!s.avisado && s.esfuerzo >= umbral * cfg().getDouble("brazos.aviso", 0.7)) {
            s.avisado = true;
            p.sendActionBar(plugin.msg("brazos-aviso"));
        }
    }

    private void aplicarFatiga(Player p) {
        p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 40,
                cfg().getInt("brazos.nivel-fatiga", 0), false, true, true));
    }

    /** Cada segundo: el esfuerzo baja y se cuenta la pausa del calambre. */
    private void tick() {
        double recupera = cfg().getDouble("brazos.recuperacion-por-segundo", 30);
        double umbral = Math.max(1.0, cfg().getDouble("brazos.umbral", 1400));
        Iterator<Map.Entry<UUID, Estado>> it = estados.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Estado> entrada = it.next();
            Player p = Bukkit.getPlayer(entrada.getKey());
            Estado s = entrada.getValue();
            if (p == null || !p.isOnline()) {
                s.esfuerzo = Math.max(0.0, s.esfuerzo - recupera);
                if (s.esfuerzo <= 0.0) {
                    it.remove();
                }
                continue;
            }
            if (s.cansado) {
                s.pausa--;
                if (s.pausa <= 0) {
                    s.cansado = false;
                    s.esfuerzo = Math.min(s.esfuerzo, umbral * cfg().getDouble("brazos.reinicio", 0.5));
                    p.sendActionBar(plugin.msg("brazos-recuperados"));
                } else {
                    aplicarFatiga(p);
                }
                continue;
            }
            s.esfuerzo = Math.max(0.0, s.esfuerzo - recupera);
            if (s.avisado && s.esfuerzo < umbral * 0.4) {
                s.avisado = false;
            }
            if (s.esfuerzo <= 0.0) {
                it.remove();
            }
        }
    }
}
