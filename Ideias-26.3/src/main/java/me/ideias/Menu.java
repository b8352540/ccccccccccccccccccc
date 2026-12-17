package me.ideias;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** O bau do /ideias. */
final class Menu implements CommandExecutor, Listener {

    private static final int[] POSICOES = {11, 12, 13, 14, 15};

    private static final class Bau implements InventoryHolder {
        private Inventory inventario;

        @Override
        public Inventory getInventory() {
            return inventario;
        }
    }

    private final Itens itens;

    Menu(Itens itens) {
        this.itens = itens;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Apenas jogadores podem usar este comando.");
            return true;
        }
        Bau bau = new Bau();
        bau.inventario = Bukkit.createInventory(bau, 27, Component.text("Relíquias", NamedTextColor.DARK_PURPLE));
        Itens.Reliquia[] todas = Itens.Reliquia.values();
        for (int i = 0; i < todas.length; i++) {
            bau.inventario.setItem(POSICOES[i], itens.criar(todas[i]));
        }
        player.openInventory(bau.inventario);
        return true;
    }

    @EventHandler
    public void aoClicar(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Bau)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        for (Itens.Reliquia reliquia : Itens.Reliquia.values()) {
            if (itens.eh(event.getCurrentItem(), reliquia)) {
                if (!player.getInventory().addItem(itens.criar(reliquia)).isEmpty()) {
                    player.sendMessage(Component.text("Seu inventário está cheio.", NamedTextColor.RED));
                }
                return;
            }
        }
    }

    @EventHandler
    public void aoArrastar(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof Bau) event.setCancelled(true);
    }
}
