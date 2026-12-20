package dev.realismo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class RealismoPlugin extends JavaPlugin {

    private final List<Modulo> modulos = new ArrayList<>();
    private Items items;
    private SangradoModulo sangrado;
    private PesoModulo peso;
    private FracturaModulo fractura;
    private MiedoModulo miedo;
    private SuenoModulo sueno;
    private RefugioModulo refugio;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        items = new Items(this);
        items.registrarRecetas();

        sangrado = new SangradoModulo(this);
        modulos.add(sangrado);
        modulos.add(new VendaModulo(this, sangrado));
        modulos.add(new TropiezoModulo(this));
        modulos.add(new ManosModulo(this));
        modulos.add(new TelaModulo(this));
        modulos.add(new CosechaModulo(this));
        peso = new PesoModulo(this);
        fractura = new FracturaModulo(this);
        modulos.add(new ResistenciaModulo(this));
        modulos.add(peso);
        modulos.add(new BrazosModulo(this));
        modulos.add(fractura);
        modulos.add(new CaidaBlandaModulo(this));
        miedo = new MiedoModulo(this);
        modulos.add(miedo);
        sueno = new SuenoModulo(this);
        refugio = new RefugioModulo(this);
        modulos.add(sueno);
        modulos.add(refugio);
        modulos.add(new VertigoModulo(this));
        modulos.add(new RuidoModulo(this));
        modulos.add(new LuzModulo(this));
        for (Modulo m : modulos) {
            m.activar();
        }

        PluginCommand cmd = getCommand("realismo");
        if (cmd != null) {
            ComandoRealismo ejecutor = new ComandoRealismo(this);
            cmd.setExecutor(ejecutor);
            cmd.setTabCompleter(ejecutor);
        }
        getLogger().info("Realismo activado (versión completa).");
    }

    @Override
    public void onDisable() {
        for (Modulo m : modulos) {
            m.desactivar();
        }
        modulos.clear();
        if (items != null) {
            items.quitarRecetas();
        }
    }

    public void recargar() {
        reloadConfig();
        items.quitarRecetas();
        items.registrarRecetas();
    }

    public Items items() {
        return items;
    }

    public SangradoModulo sangrado() {
        return sangrado;
    }

    public PesoModulo peso() {
        return peso;
    }

    public FracturaModulo fractura() {
        return fractura;
    }

    public MiedoModulo miedo() {
        return miedo;
    }

    public SuenoModulo sueno() {
        return sueno;
    }

    public RefugioModulo refugio() {
        return refugio;
    }

    /** Mensaje de config.yml con codigos de color tipo &c. */
    public Component msg(String clave) {
        String texto = getConfig().getString("mensajes." + clave, "&c[falta el mensaje " + clave + "]");
        return LegacyComponentSerializer.legacyAmpersand().deserialize(texto);
    }

    /** Las mecanicas solo afectan a supervivencia y aventura (configurable). */
    public boolean aplicaA(Player p) {
        if (!getConfig().getBoolean("general.solo-supervivencia", true)) {
            return !p.isDead();
        }
        GameMode gm = p.getGameMode();
        return (gm == GameMode.SURVIVAL || gm == GameMode.ADVENTURE) && !p.isDead();
    }

    /** true con probabilidad p (0.0 a 1.0). */
    public static boolean suerte(double p) {
        return ThreadLocalRandom.current().nextDouble() < p;
    }
}
