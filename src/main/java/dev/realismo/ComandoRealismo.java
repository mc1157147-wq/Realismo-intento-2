package dev.realismo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ComandoRealismo implements CommandExecutor, TabCompleter {

    private final RealismoPlugin plugin;

    public ComandoRealismo(RealismoPlugin plugin) {
        this.plugin = plugin;
    }

    private static void decir(CommandSender s, String texto, NamedTextColor color) {
        s.sendMessage(Component.text(texto, color));
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("refugio")) {
            refugio(sender);
            return true;
        }
        if (!sender.hasPermission("realismo.admin")) {
            decir(sender, "No tienes permiso.", NamedTextColor.RED);
            return true;
        }
        if (args.length == 0) {
            decir(sender, "Uso: /realismo refugio | reload | dar <guantes|venda|tela|ferula|basura> [jugador] [cantidad] | estado [jugador]", NamedTextColor.YELLOW);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.recargar();
                decir(sender, "Configuración recargada.", NamedTextColor.GREEN);
            }
            case "dar" -> dar(sender, args);
            case "estado" -> estado(sender, args);
            default -> decir(sender, "Subcomando desconocido.", NamedTextColor.RED);
        }
        return true;
    }

    private void refugio(CommandSender sender) {
        if (!(sender instanceof Player p)) {
            decir(sender, "Solo los jugadores pueden usar este comando.", NamedTextColor.RED);
            return;
        }
        RefugioModulo.Analisis a = plugin.refugio().analizar(p.getLocation());
        var cfg = plugin.getConfig();
        if (a.exterior) {
            decir(sender, "Estás al aire libre. Entra en un espacio cerrado con techo y paredes.", NamedTextColor.YELLOW);
            return;
        }
        if (a.desbordado) {
            decir(sender, "El espacio es demasiado grande o está muy abierto (máximo "
                    + cfg.getInt("refugio.volumen-maximo", 400) + " bloques).", NamedTextColor.YELLOW);
            return;
        }
        int maxAb = cfg.getInt("refugio.max-aberturas", 4);
        int maxOsc = cfg.getInt("refugio.max-zonas-oscuras", 3);
        decir(sender, "Refugio: " + (a.valido ? "sí (nivel " + a.nivel + ")" : "no"),
                a.valido ? NamedTextColor.GREEN : NamedTextColor.YELLOW);
        decir(sender, "Tamaño: " + a.volumen + " bloques", NamedTextColor.GRAY);
        decir(sender, "Salidas de humo: " + a.aberturas + " (hacen falta entre 1 y " + maxAb + ")", NamedTextColor.GRAY);
        decir(sender, "Zonas oscuras: " + a.oscuras + " (máximo " + maxOsc + ")", NamedTextColor.GRAY);
        decir(sender, "Cama: " + (a.cama ? "sí" : "no") + " | Fogata encendida: " + (a.fogata ? "sí" : "no"), NamedTextColor.GRAY);
        if (a.humo) {
            decir(sender, "¡PELIGRO! Hay una fogata encendida y no hay salida de humo. Abre al menos 1 bloque al exterior.", NamedTextColor.RED);
        } else if (a.aberturas == 0) {
            decir(sender, "Falta una salida de humo: abre al menos 1 bloque al exterior.", NamedTextColor.YELLOW);
        } else if (a.aberturas > maxAb) {
            decir(sender, "Hay demasiadas aberturas: tapa algunas (máximo " + maxAb + ").", NamedTextColor.YELLOW);
        } else if (a.oscuras > maxOsc) {
            decir(sender, "Hay zonas oscuras: pon más antorchas.", NamedTextColor.YELLOW);
        } else if (!a.cama) {
            decir(sender, "Pon una cama dentro para subir de nivel.", NamedTextColor.AQUA);
        } else if (!a.fogata) {
            decir(sender, "Pon una fogata encendida dentro (con salida de humo) para el nivel máximo.", NamedTextColor.AQUA);
        }
    }

    private void dar(CommandSender sender, String[] args) {
        if (args.length < 2) {
            decir(sender, "Uso: /realismo dar <guantes|venda|tela|ferula|basura> [jugador] [cantidad]", NamedTextColor.YELLOW);
            return;
        }
        Player objetivo = null;
        if (args.length >= 3) {
            objetivo = Bukkit.getPlayerExact(args[2]);
        } else if (sender instanceof Player p) {
            objetivo = p;
        }
        if (objetivo == null) {
            decir(sender, "Jugador no encontrado.", NamedTextColor.RED);
            return;
        }
        int cantidad = 1;
        if (args.length >= 4) {
            try {
                cantidad = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
            } catch (NumberFormatException ex) {
                decir(sender, "La cantidad debe ser un número.", NamedTextColor.RED);
                return;
            }
        }
        List<ItemStack> entregas = new ArrayList<>();
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "guantes" -> {
                for (int i = 0; i < cantidad; i++) {
                    entregas.add(plugin.items().guantes());
                }
            }
            case "venda" -> entregas.add(plugin.items().venda(cantidad));
            case "tela" -> entregas.add(plugin.items().tela(cantidad));
            case "basura" -> entregas.add(plugin.items().basura(cantidad));
            case "ferula" -> entregas.add(plugin.items().ferula(cantidad));
            default -> {
                decir(sender, "Objeto desconocido: usa guantes, venda, tela, ferula o basura.", NamedTextColor.RED);
                return;
            }
        }
        for (ItemStack item : entregas) {
            for (ItemStack sobra : objetivo.getInventory().addItem(item).values()) {
                objetivo.getWorld().dropItemNaturally(objetivo.getLocation(), sobra);
            }
        }
        decir(sender, "Entregado a " + objetivo.getName() + ".", NamedTextColor.GREEN);
    }

    private void estado(CommandSender sender, String[] args) {
        Player objetivo = null;
        if (args.length >= 2) {
            objetivo = Bukkit.getPlayerExact(args[1]);
        } else if (sender instanceof Player p) {
            objetivo = p;
        }
        if (objetivo == null) {
            decir(sender, "Jugador no encontrado.", NamedTextColor.RED);
            return;
        }
        SangradoModulo sangrado = plugin.sangrado();
        String texto = objetivo.getName() + ": "
                + (sangrado.estaSangrando(objetivo) ? "sangrando (" + sangrado.segundosRestantes(objetivo) + " s)" : "sin sangrado")
                + ", " + (plugin.fractura().estaFracturado(objetivo) ? "pierna rota" : "sin fractura")
                + ", peso " + Math.round(plugin.peso().pesoDe(objetivo)) + "/" + Math.round(plugin.peso().capacidad()) + ".";
        decir(sender, texto, NamedTextColor.YELLOW);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("realismo.admin")) {
            if (args.length == 1 && "refugio".startsWith(args[0].toLowerCase(Locale.ROOT))) {
                out.add("refugio");
            }
            return out;
        }
        if (args.length == 1) {
            out.addAll(List.of("reload", "dar", "estado", "refugio"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("dar")) {
            out.addAll(List.of("guantes", "venda", "tela", "ferula", "basura"));
        } else if ((args.length == 3 && args[0].equalsIgnoreCase("dar"))
                || (args.length == 2 && args[0].equalsIgnoreCase("estado"))) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                out.add(p.getName());
            }
        }
        String ultimo = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(ultimo));
        return out;
    }
}
