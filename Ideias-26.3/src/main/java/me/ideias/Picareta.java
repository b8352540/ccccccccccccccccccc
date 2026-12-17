package me.ideias;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Picareta: blocos inquebraveis quebram depois de um tempo segurando o clique. */
final class Picareta implements Listener {

    private final Plugin plugin;
    private final Itens itens;
    private final Map<UUID, BukkitRunnable> quebrando = new HashMap<>();

    Picareta(Plugin plugin, Itens itens) {
        this.plugin = plugin;
        this.itens = itens;
    }

    @EventHandler(ignoreCancelled = true)
    public void aoBater(BlockDamageEvent event) {
        Player player = event.getPlayer();
        cancelar(player);
        Block bloco = event.getBlock();
        Material tipo = bloco.getType();
        if (player.getGameMode() != GameMode.SURVIVAL) return;
        if (!itens.eh(event.getItemInHand(), Itens.Reliquia.PICARETA)) return;
        if (!plugin.getConfig().getStringList("picareta.blocos-inquebraveis").contains(tipo.name())) return;

        int total = Math.max(1, plugin.getConfig().getInt("picareta.segundos-bloco-inquebravel") * 20);
        BukkitRunnable tarefa = new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (!player.isOnline() || bloco.getType() != tipo
                        || !itens.eh(player.getInventory().getItemInMainHand(), Itens.Reliquia.PICARETA)
                        || !bloco.equals(player.getTargetBlockExact(6))) {
                    cancelar(player);
                    return;
                }
                ticks++;
                if (ticks < total) {
                    player.sendBlockDamage(bloco.getLocation(), (float) ticks / total);
                    return;
                }
                cancelar(player);
                player.sendBlockDamage(bloco.getLocation(), 0f);
                // breakBlock dispara o BlockBreakEvent, respeitando plugins de protecao
                if (player.breakBlock(bloco)) {
                    bloco.getWorld().dropItemNaturally(bloco.getLocation(), new ItemStack(tipo));
                }
            }
        };
        quebrando.put(player.getUniqueId(), tarefa);
        tarefa.runTaskTimer(plugin, 1L, 1L);
    }

    private void cancelar(Player player) {
        BukkitRunnable tarefa = quebrando.remove(player.getUniqueId());
        if (tarefa != null) tarefa.cancel();
    }

    @EventHandler
    public void aoSoltar(BlockDamageAbortEvent event) {
        if (quebrando.containsKey(event.getPlayer().getUniqueId())) {
            event.getPlayer().sendBlockDamage(event.getBlock().getLocation(), 0f);
            cancelar(event.getPlayer());
        }
    }

    @EventHandler
    public void aoSair(PlayerQuitEvent event) {
        cancelar(event.getPlayer());
    }
}
