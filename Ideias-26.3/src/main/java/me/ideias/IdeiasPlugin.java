package me.ideias;

import org.bukkit.plugin.java.JavaPlugin;

public final class IdeiasPlugin extends JavaPlugin {

    private Construtor construtor;
    private Xray xray;
    private Gelo gelo;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Itens itens = new Itens(this);

        Menu menu = new Menu(itens);
        getCommand("ideias").setExecutor(menu);

        xray = new Xray(this, itens);
        construtor = new Construtor(this, itens);
        gelo = new Gelo(this, itens);
        Lava lava = new Lava(this, itens);
        Picareta picareta = new Picareta(this, itens);

        for (var listener : new org.bukkit.event.Listener[]{
                menu, new Protecao(itens), xray, construtor, gelo, lava, picareta}) {
            getServer().getPluginManager().registerEvents(listener, this);
        }

        getServer().getScheduler().runTaskTimer(this, lava::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, construtor::tick, 1L, 5L);
    }

    @Override
    public void onDisable() {
        if (xray != null) xray.desligarTudo();
        if (construtor != null) construtor.desligarTudo();
        if (gelo != null) gelo.descongelarTudo();
    }
}
