package dev.realismo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Objetos personalizados: guantes y vendas (con sus recetas). */
public final class Items {

    private final RealismoPlugin plugin;
    private final NamespacedKey claveGuantes;
    private final NamespacedKey claveVenda;
    private final NamespacedKey claveUsos;
    private final NamespacedKey recetaGuantes;
    private final NamespacedKey recetaVenda;
    private final NamespacedKey claveBasura;
    private final NamespacedKey claveTela;
    private final NamespacedKey recetaTela;
    private final NamespacedKey claveFerula;
    private final NamespacedKey recetaFerula;

    public Items(RealismoPlugin plugin) {
        this.plugin = plugin;
        this.claveGuantes = new NamespacedKey(plugin, "guantes");
        this.claveVenda = new NamespacedKey(plugin, "venda");
        this.claveUsos = new NamespacedKey(plugin, "usos");
        this.recetaGuantes = new NamespacedKey(plugin, "receta_guantes");
        this.recetaVenda = new NamespacedKey(plugin, "receta_venda");
        this.claveBasura = new NamespacedKey(plugin, "basura");
        this.claveTela = new NamespacedKey(plugin, "tela");
        this.recetaTela = new NamespacedKey(plugin, "receta_tela");
        this.claveFerula = new NamespacedKey(plugin, "ferula");
        this.recetaFerula = new NamespacedKey(plugin, "receta_ferula");
    }

    private static Component texto(String s, NamedTextColor color) {
        return Component.text(s, color).decoration(TextDecoration.ITALIC, false);
    }

    // ---------------- Guantes ----------------

    public ItemStack guantes() {
        return guantes(plugin.getConfig().getInt("guantes.usos", 60));
    }

    public ItemStack guantes(int usos) {
        ItemStack item = new ItemStack(Material.LEATHER_HORSE_ARMOR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(texto("Guantes de cuero", NamedTextColor.GOLD));
        meta.lore(loreGuantes(usos));
        meta.getPersistentDataContainer().set(claveGuantes, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(claveUsos, PersistentDataType.INTEGER, usos);
        if (meta instanceof LeatherArmorMeta cuero) {
            cuero.setColor(Color.fromRGB(150, 100, 50));
        }
        meta.addItemFlags(ItemFlag.HIDE_DYE, ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> loreGuantes(int usos) {
        return List.of(
                texto("Protegen tus manos al picar sin herramienta.", NamedTextColor.GRAY),
                texto("Llevalos en la mano izquierda.", NamedTextColor.GRAY),
                texto("Usos restantes: " + usos, NamedTextColor.DARK_GRAY));
    }

    public boolean esGuantes(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(claveGuantes, PersistentDataType.BYTE);
    }

    /** Gasta un uso. Devuelve el objeto actualizado, o null si se ha roto. */
    public ItemStack gastarUso(ItemStack guantes) {
        ItemMeta meta = guantes.getItemMeta();
        int usos = meta.getPersistentDataContainer().getOrDefault(claveUsos, PersistentDataType.INTEGER, 1) - 1;
        if (usos <= 0) {
            return null;
        }
        meta.getPersistentDataContainer().set(claveUsos, PersistentDataType.INTEGER, usos);
        meta.lore(loreGuantes(usos));
        guantes.setItemMeta(meta);
        return guantes;
    }

    // ---------------- Vendas ----------------

    public ItemStack venda(int cantidad) {
        ItemStack item = new ItemStack(Material.PAPER, Math.max(1, cantidad));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(texto("Venda", NamedTextColor.WHITE));
        meta.lore(List.of(
                texto("Clic derecho para vendarte.", NamedTextColor.GRAY),
                texto("Cierra heridas y cura un poco.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(claveVenda, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean esVenda(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(claveVenda, PersistentDataType.BYTE);
    }

    // ---------------- Basura ----------------

    /** Comida echada a perder: una patata podrida llamada Basura (sirve para el compostador). */
    public ItemStack basura(int cantidad) {
        ItemStack item = new ItemStack(Material.POISONOUS_POTATO, Math.max(1, cantidad));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(texto("Basura", NamedTextColor.DARK_GREEN));
        meta.lore(List.of(
                texto("Comida echada a perder.", NamedTextColor.GRAY),
                texto("No la comas. Sirve para el compostador.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(claveBasura, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean esBasura(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(claveBasura, PersistentDataType.BYTE);
    }

    // ---------------- Tela ----------------

    public ItemStack tela(int cantidad) {
        ItemStack item = new ItemStack(Material.WHITE_CARPET, Math.max(1, cantidad));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(texto("Tela", NamedTextColor.WHITE));
        meta.lore(List.of(
                texto("Se corta de la lana con unas tijeras.", NamedTextColor.GRAY),
                texto("Combinala con papel para hacer vendas.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(claveTela, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean esTela(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(claveTela, PersistentDataType.BYTE);
    }

    public NamespacedKey claveRecetaTela() {
        return recetaTela;
    }

    /** Cualquier objeto propio del plugin (guantes, vendas, tela o ferula). */
    public boolean esPersonalizado(ItemStack item) {
        return esGuantes(item) || esVenda(item) || esTela(item) || esFerula(item);
    }

    // ---------------- Ferula ----------------

    public ItemStack ferula(int cantidad) {
        ItemStack item = new ItemStack(Material.STICK, Math.max(1, cantidad));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(texto("Férula", NamedTextColor.AQUA));
        meta.lore(List.of(
                texto("Clic derecho para entablillar una pierna rota.", NamedTextColor.GRAY),
                texto("Deja una cojera corta mientras se recupera.", NamedTextColor.GRAY)));
        meta.getPersistentDataContainer().set(claveFerula, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean esFerula(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        return item.getItemMeta().getPersistentDataContainer().has(claveFerula, PersistentDataType.BYTE);
    }

    // ---------------- Recetas ----------------

    public void registrarRecetas() {
        quitarRecetas();

        // Guantes: 5 cuero  ->  L.L / LLL
        ShapedRecipe rg = new ShapedRecipe(recetaGuantes, guantes());
        rg.shape("L L", "LLL");
        rg.setIngredient('L', Material.LEATHER);
        Bukkit.addRecipe(rg);

        // Tela: 1 lana (cualquier color) + tijeras. Las tijeras se desgastan y vuelven a la mesa.
        ShapelessRecipe rt = new ShapelessRecipe(recetaTela, tela(plugin.getConfig().getInt("tela.por-receta", 2)));
        rt.addIngredient(new RecipeChoice.MaterialChoice(Tag.WOOL));
        rt.addIngredient(Material.SHEARS);
        Bukkit.addRecipe(rt);

        // Venda: 1 tela + 1 papel
        int cantidad = plugin.getConfig().getInt("vendas.por-receta", 1);
        ShapelessRecipe rv = new ShapelessRecipe(recetaVenda, venda(cantidad));
        rv.addIngredient(new RecipeChoice.ExactChoice(tela(1)));
        rv.addIngredient(Material.PAPER);
        Bukkit.addRecipe(rv);

        // Ferula: 2 palos + 1 hilo + 1 cuero
        ShapelessRecipe rf = new ShapelessRecipe(recetaFerula, ferula(1));
        rf.addIngredient(Material.STICK);
        rf.addIngredient(Material.STICK);
        rf.addIngredient(Material.STRING);
        rf.addIngredient(Material.LEATHER);
        Bukkit.addRecipe(rf);

        for (Player p : Bukkit.getOnlinePlayers()) {
            descubrirRecetas(p);
        }
    }

    public void quitarRecetas() {
        Bukkit.removeRecipe(recetaGuantes);
        Bukkit.removeRecipe(recetaTela);
        Bukkit.removeRecipe(recetaVenda);
        Bukkit.removeRecipe(recetaFerula);
    }

    public void descubrirRecetas(Player p) {
        p.discoverRecipe(recetaGuantes);
        p.discoverRecipe(recetaTela);
        p.discoverRecipe(recetaVenda);
        p.discoverRecipe(recetaFerula);
    }
}
