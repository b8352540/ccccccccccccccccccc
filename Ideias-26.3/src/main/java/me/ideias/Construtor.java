package me.ideias;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Construtor: marca um terreno e permite voar dentro dele. */
final class Construtor implements Listener {

    private final Plugin plugin;
    private final Itens itens;
    private final NamespacedKey chaveArea;
    private final Map<UUID, Location> primeiroPonto = new HashMap<>();
    private final Set<UUID> voando = new HashSet<>();   // voo dado por este plugin
    private final Set<UUID> semQueda = new HashSet<>(); // protegidos ate pousar

    Construtor(Plugin plugin, Itens itens) {
        this.plugin = plugin;
        this.itens = itens;
        this.chaveArea = new NamespacedKey(plugin, "terreno");
    }

    @EventHandler
    public void aoUsar(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Action acao = event.getAction();
        if (acao != Action.RIGHT_CLICK_AIR && acao != Action.RIGHT_CLICK_BLOCK) return;
        if (!itens.eh(event.getItem(), Itens.Reliquia.CONSTRUTOR)) return;
        event.setCancelled(true); // nao cria caminho de terra

        Player player = event.getPlayer();
        if (player.isSneaking()) {
            player.getPersistentDataContainer().remove(chaveArea);
            primeiroPonto.remove(player.getUniqueId());
            aviso(player, "Terreno apagado.", NamedTextColor.YELLOW);
            return;
        }

        Block bloco = event.getClickedBlock();
        if (bloco == null) return;

        Location a = primeiroPonto.remove(player.getUniqueId());
        if (a == null || !a.getWorld().equals(bloco.getWorld())) {
            primeiroPonto.put(player.getUniqueId(), bloco.getLocation());
            aviso(player, "Ponto 1 marcado. Clique no ponto 2.", NamedTextColor.YELLOW);
            return;
        }

        int larguraX = Math.abs(a.getBlockX() - bloco.getX()) + 1;
        int larguraZ = Math.abs(a.getBlockZ() - bloco.getZ()) + 1;
        int maximo = plugin.getConfig().getInt("construtor.lado-maximo");
        if (larguraX > maximo || larguraZ > maximo) {
            primeiroPonto.put(player.getUniqueId(), a);
            aviso(player, "Terreno grande demais (" + larguraX + "x" + larguraZ
                    + "). Máximo: " + maximo + "x" + maximo, NamedTextColor.RED);
            return;
        }

        String area = bloco.getWorld().getUID() + ";"
                + Math.min(a.getBlockX(), bloco.getX()) + ";" + Math.max(a.getBlockX(), bloco.getX()) + ";"
                + Math.min(a.getBlockZ(), bloco.getZ()) + ";" + Math.max(a.getBlockZ(), bloco.getZ());
        player.getPersistentDataContainer().set(chaveArea, PersistentDataType.STRING, area);
        aviso(player, "Terreno " + larguraX + "x" + larguraZ + " marcado!", NamedTextColor.GREEN);
    }

    private boolean dentroDaArea(Player player) {
        String area = player.getPersistentDataContainer().get(chaveArea, PersistentDataType.STRING);
        if (area == null) return false;
        String[] p = area.split(";");
        Location l = player.getLocation();
        return l.getWorld().getUID().toString().equals(p[0])
                && l.getBlockX() >= Integer.parseInt(p[1]) && l.getBlockX() <= Integer.parseInt(p[2])
                && l.getBlockZ() >= Integer.parseInt(p[3]) && l.getBlockZ() <= Integer.parseInt(p[4]);
    }

    @SuppressWarnings("deprecation") // isOnGround vem do cliente, suficiente aqui
    void tick() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            UUID id = player.getUniqueId();
            if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                voando.remove(id);
                semQueda.remove(id);
                continue;
            }
            boolean pode = dentroDaArea(player) && itens.temNoInventario(player, Itens.Reliquia.CONSTRUTOR);
            if (pode) {
                semQueda.add(id);
                if (!player.getAllowFlight()) {
                    player.setAllowFlight(true);
                    voando.add(id);
                    aviso(player, "Voo ativado", NamedTextColor.GREEN);
                }
            } else {
                if (voando.contains(id)) {
                    retirarVoo(player);
                    aviso(player, "Voo desativado", NamedTextColor.RED);
                } else if (player.isOnGround() || player.isInWater()) {
                    semQueda.remove(id);
                }
            }
        }
    }

    private void retirarVoo(Player player) {
        if (!voando.remove(player.getUniqueId())) return;
        player.setFlying(false);
        player.setAllowFlight(false);
        player.setFallDistance(0);
    }

    void desligarTudo() {
        plugin.getServer().getOnlinePlayers().forEach(this::retirarVoo);
    }

    private static void aviso(Player player, String texto, NamedTextColor cor) {
        player.sendActionBar(Component.text(texto, cor));
    }

    @EventHandler(ignoreCancelled = true)
    public void aoCair(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        if (!(event.getEntity() instanceof Player player)) return;
        if (semQueda.contains(player.getUniqueId())) event.setCancelled(true);
    }

    @EventHandler
    public void aoSair(PlayerQuitEvent event) {
        retirarVoo(event.getPlayer());
        primeiroPonto.remove(event.getPlayer().getUniqueId());
        semQueda.remove(event.getPlayer().getUniqueId());
    }
}
