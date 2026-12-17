package me.ideias;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Xray: minerios proximos brilham atraves das paredes, so para quem usou. */
final class Xray implements Listener {

    private static final int LIMITE = 250;

    private static final class Sessao {
        final Map<Location, BlockDisplay> marcas = new HashMap<>();
        BukkitRunnable tarefa;
    }

    private final Plugin plugin;
    private final Itens itens;
    private final Map<UUID, Sessao> sessoes = new HashMap<>();

    Xray(Plugin plugin, Itens itens) {
        this.plugin = plugin;
        this.itens = itens;
    }

    @EventHandler
    public void aoUsar(PlayerInteractEvent event) {
        Action acao = event.getAction();
        if (acao != Action.RIGHT_CLICK_AIR && acao != Action.RIGHT_CLICK_BLOCK) return;
        if (!itens.eh(event.getItem(), Itens.Reliquia.XRAY)) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!itens.usarRecarga(player, "xray", plugin.getConfig().getInt("xray.recarga-segundos"))) return;

        desligar(player.getUniqueId());
        int duracao = plugin.getConfig().getInt("xray.duracao-segundos");
        Sessao sessao = new Sessao();
        sessoes.put(player.getUniqueId(), sessao);
        sessao.tarefa = new BukkitRunnable() {
            int restante = duracao;

            @Override
            public void run() {
                if (restante <= 0 || !player.isOnline()) {
                    desligar(player.getUniqueId());
                    return;
                }
                if (restante % 2 == 0) atualizar(player, sessao);
                player.sendActionBar(Component.text("Xray: " + restante + "s", NamedTextColor.LIGHT_PURPLE));
                restante--;
            }
        };
        atualizar(player, sessao);
        sessao.tarefa.runTaskTimer(plugin, 0L, 20L);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.5f);
    }

    private void atualizar(Player player, Sessao sessao) {
        int raio = plugin.getConfig().getInt("xray.raio");
        Location centro = player.getLocation();
        List<Block> achados = new ArrayList<>();
        int minY = Math.max(centro.getWorld().getMinHeight(), centro.getBlockY() - raio);
        int maxY = Math.min(centro.getWorld().getMaxHeight() - 1, centro.getBlockY() + raio);
        for (int x = centro.getBlockX() - raio; x <= centro.getBlockX() + raio; x++) {
            for (int z = centro.getBlockZ() - raio; z <= centro.getBlockZ() + raio; z++) {
                if (!centro.getWorld().isChunkLoaded(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= maxY; y++) {
                    Block bloco = centro.getWorld().getBlockAt(x, y, z);
                    if (cor(bloco.getType()) != null) achados.add(bloco);
                }
            }
        }
        achados.sort(Comparator.comparingDouble(b -> b.getLocation().distanceSquared(centro)));

        Set<Location> atuais = new HashSet<>();
        for (Block bloco : achados.subList(0, Math.min(LIMITE, achados.size()))) {
            Location local = bloco.getLocation();
            atuais.add(local);
            sessao.marcas.computeIfAbsent(local, l -> marcar(player, bloco));
        }
        sessao.marcas.entrySet().removeIf(entrada -> {
            if (atuais.contains(entrada.getKey())) return false;
            entrada.getValue().remove();
            return true;
        });
    }

    private BlockDisplay marcar(Player player, Block bloco) {
        BlockDisplay marca = bloco.getWorld().spawn(bloco.getLocation(), BlockDisplay.class, d -> {
            d.setBlock(bloco.getBlockData());
            d.setVisibleByDefault(false);
            d.setPersistent(false);
            d.setGlowing(true);
            d.setGlowColorOverride(cor(bloco.getType()));
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(new Transformation(
                    new Vector3f(0.01f, 0.01f, 0.01f), new AxisAngle4f(),
                    new Vector3f(0.98f, 0.98f, 0.98f), new AxisAngle4f()));
        });
        player.showEntity(plugin, marca);
        return marca;
    }

    private static Color cor(Material tipo) {
        if (tipo == Material.ANCIENT_DEBRIS) return Color.fromRGB(150, 75, 40);
        String nome = tipo.name();
        if (!nome.endsWith("_ORE")) return null;
        if (nome.contains("DIAMOND")) return Color.AQUA;
        if (nome.contains("EMERALD")) return Color.LIME;
        if (nome.contains("GOLD")) return Color.YELLOW;
        if (nome.contains("REDSTONE")) return Color.RED;
        if (nome.contains("LAPIS")) return Color.BLUE;
        if (nome.contains("IRON")) return Color.fromRGB(230, 180, 150);
        if (nome.contains("COPPER")) return Color.ORANGE;
        if (nome.contains("COAL")) return Color.GRAY;
        return Color.WHITE;
    }

    private void desligar(UUID id) {
        Sessao sessao = sessoes.remove(id);
        if (sessao == null) return;
        sessao.tarefa.cancel();
        sessao.marcas.values().forEach(BlockDisplay::remove);
    }

    void desligarTudo() {
        new ArrayList<>(sessoes.keySet()).forEach(this::desligar);
    }

    @EventHandler
    public void aoSair(PlayerQuitEvent event) {
        desligar(event.getPlayer().getUniqueId());
    }

    @EventHandler
    public void aoTrocarMundo(PlayerChangedWorldEvent event) {
        desligar(event.getPlayer().getUniqueId());
    }
}
