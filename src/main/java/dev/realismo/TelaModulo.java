package dev.realismo;

import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Locale;

/**
 * Tela: se corta de la lana con unas tijeras en la mesa de crafteo.
 * Las tijeras se desgastan pero vuelven a la mesa (no desaparecen hasta romperse).
 * Ademas protege los objetos del plugin para que no se usen en recetas normales.
 */
public final class TelaModulo implements Modulo, Listener {

    private final RealismoPlugin plugin;

    public TelaModulo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void activar() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
    }

    @Override
    public void desactivar() {
        HandlerList.unregisterAll(this);
    }

    /** La tela usa un bloque de alfombra como icono, pero no se puede colocar. */
    @EventHandler
    public void alColocar(BlockPlaceEvent e) {
        if (plugin.items().esPersonalizado(e.getItemInHand())) {
            e.setCancelled(true);
        }
    }

    /** Los objetos del plugin no valen como ingredientes de recetas normales. */
    @EventHandler
    public void alPrepararReceta(PrepareItemCraftEvent e) {
        Recipe receta = e.getRecipe();
        if (receta == null) {
            return;
        }
        if (receta instanceof Keyed k
                && k.getKey().getNamespace().equals(plugin.getName().toLowerCase(Locale.ROOT))) {
            return; // nuestras recetas
        }
        for (ItemStack it : e.getInventory().getMatrix()) {
            if (plugin.items().esPersonalizado(it)) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Al cortar tela: desgasta las tijeras y las devuelve a la mesa. */
    @EventHandler
    public void alCraftear(CraftItemEvent e) {
        if (!(e.getRecipe() instanceof Keyed k) || !k.getKey().equals(plugin.items().claveRecetaTela())) {
            return;
        }
        if (!(e.getWhoClicked() instanceof Player jugador)) {
            return;
        }
        CraftingInventory mesa = e.getInventory();
        ItemStack[] matriz = mesa.getMatrix();
        int pos = -1;
        for (int i = 0; i < matriz.length; i++) {
            if (matriz[i] != null && matriz[i].getType() == Material.SHEARS) {
                pos = i;
            }
        }
        if (pos < 0) {
            return;
        }
        ItemStack tijeras = matriz[pos].clone();
        ItemMeta meta = tijeras.getItemMeta();
        if (!(meta instanceof Damageable desgaste)) {
            return;
        }

        int golpes = Math.max(0, plugin.getConfig().getInt("tela.desgaste-tijeras", 2));
        int irrompibilidad = tijeras.getEnchantmentLevel(Enchantment.UNBREAKING);
        int dano = 0;
        for (int i = 0; i < golpes; i++) {
            if (!meta.isUnbreakable() && RealismoPlugin.suerte(1.0 / (irrompibilidad + 1))) {
                dano++;
            }
        }
        desgaste.setDamage(desgaste.getDamage() + dano);
        boolean rotas = desgaste.getDamage() >= Material.SHEARS.getMaxDurability();
        if (rotas) {
            jugador.getWorld().playSound(jugador.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1.0f);
            jugador.sendActionBar(plugin.msg("tijeras-rotas"));
            return;
        }
        tijeras.setItemMeta(meta);

        final int ranura = pos;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (mesa.getViewers().contains(jugador)) {
                ItemStack[] actual = mesa.getMatrix();
                if (ranura < actual.length && (actual[ranura] == null || actual[ranura].getType().isAir())) {
                    actual[ranura] = tijeras;
                    mesa.setMatrix(actual);
                    jugador.updateInventory();
                    return;
                }
            }
            // La mesa ya no esta disponible: se las damos al jugador
            for (ItemStack sobra : jugador.getInventory().addItem(tijeras).values()) {
                jugador.getWorld().dropItemNaturally(jugador.getLocation(), sobra);
            }
        });
    }
}
