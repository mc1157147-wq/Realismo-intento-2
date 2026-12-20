package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerHarvestBlockEvent;
import org.bukkit.inventory.ItemStack;

import java.util.EnumSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Set;

/**
 * Cosecha: una parte de lo que recoges sale echada a perder y se convierte en "Basura"
 * (una patata podrida). Con una azada en la mano se echa a perder menos.
 */
public final class CosechaModulo implements Modulo, Listener {

    private final RealismoPlugin plugin;

    public CosechaModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void desactivar() {
        HandlerList.unregisterAll(this);
    }

    private Set<Material> alimentos() {
        Set<Material> set = EnumSet.noneOf(Material.class);
        for (String nombre : cfg().getStringList("cosecha.alimentos")) {
            Material m = Material.matchMaterial(nombre);
            if (m != null) {
                set.add(m);
            }
        }
        return set;
    }

    private double probabilidad(Player p) {
        double prob = cfg().getDouble("cosecha.probabilidad-danado", 0.10);
        if (p.getInventory().getItemInMainHand().getType().name().endsWith("_HOE")) {
            prob *= cfg().getDouble("cosecha.factor-azada", 0.5);
        }
        return Math.max(0.0, Math.min(1.0, prob));
    }

    /** Cuantas unidades de un montón salen malas. */
    private int malas(int cantidad, double prob) {
        int n = 0;
        for (int i = 0; i < cantidad; i++) {
            if (RealismoPlugin.suerte(prob)) {
                n++;
            }
        }
        return n;
    }

    /** Al romper un cultivo, arbusto u hoja: los objetos que caen. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void alSoltarBloque(BlockDropItemEvent e) {
        Player p = e.getPlayer();
        if (!cfg().getBoolean("cosecha.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        Set<Material> comida = alimentos();
        double prob = probabilidad(p);
        int sueltas = 0;
        boolean alguna = false;

        for (Item suelto : e.getItems()) {
            ItemStack pila = suelto.getItemStack();
            if (!comida.contains(pila.getType()) || plugin.items().esPersonalizado(pila)) {
                continue;
            }
            int malas = malas(pila.getAmount(), prob);
            if (malas <= 0) {
                continue;
            }
            alguna = true;
            int quedan = pila.getAmount() - malas;
            if (quedan <= 0) {
                suelto.setItemStack(plugin.items().basura(malas));
            } else {
                pila.setAmount(quedan);
                suelto.setItemStack(pila);
                sueltas += malas;
            }
        }
        if (sueltas > 0) {
            Location donde = e.getBlock().getLocation().add(0.5, 0.5, 0.5);
            e.getBlock().getWorld().dropItemNaturally(donde, plugin.items().basura(sueltas));
        }
        if (alguna) {
            p.sendActionBar(plugin.msg("cosecha-danada"));
        }
    }

    /** Cosechas con clic derecho (bayas dulces y bayas brillantes). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void alCosechar(PlayerHarvestBlockEvent e) {
        Player p = e.getPlayer();
        if (!cfg().getBoolean("cosecha.activado", true) || !plugin.aplicaA(p)) {
            return;
        }
        Set<Material> comida = alimentos();
        double prob = probabilidad(p);
        List<ItemStack> lista = e.getItemsHarvested();
        int sueltas = 0;
        boolean alguna = false;
        try {
            ListIterator<ItemStack> it = lista.listIterator();
            while (it.hasNext()) {
                ItemStack pila = it.next();
                if (!comida.contains(pila.getType()) || plugin.items().esPersonalizado(pila)) {
                    continue;
                }
                int malas = malas(pila.getAmount(), prob);
                if (malas <= 0) {
                    continue;
                }
                alguna = true;
                int quedan = pila.getAmount() - malas;
                if (quedan <= 0) {
                    it.set(plugin.items().basura(malas));
                } else {
                    pila.setAmount(quedan);
                    sueltas += malas;
                }
            }
            if (sueltas > 0) {
                lista.add(plugin.items().basura(sueltas));
            }
        } catch (UnsupportedOperationException ignorado) {
            return; // la lista no se puede modificar en esta version
        }
        if (alguna) {
            p.sendActionBar(plugin.msg("cosecha-danada"));
        }
    }
}
