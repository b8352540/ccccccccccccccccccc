package me.ideias;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/** Impede que uma reliquia seja gasta por engano. */
final class Protecao implements Listener {

    private final Itens itens;

    Protecao(Itens itens) {
        this.itens = itens;
    }

    @EventHandler
    public void aoColocar(BlockPlaceEvent event) {
        if (itens.ehReliquia(event.getItemInHand())) event.setCancelled(true);
    }

    @EventHandler
    public void aoCraftar(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (itens.ehReliquia(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }
}
