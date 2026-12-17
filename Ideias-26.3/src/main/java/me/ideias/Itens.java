package me.ideias;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Arrays;
import java.util.List;

/** Cria e reconhece as reliquias, e controla os tempos de recarga. */
final class Itens {

    enum Reliquia {
        XRAY(Material.ENDER_EYE, "Relíquia do Xray", NamedTextColor.LIGHT_PURPLE,
                "Botão direito: ver minérios pelas paredes"),
        CONSTRUTOR(Material.DIAMOND_SHOVEL, "Relíquia do Construtor", NamedTextColor.YELLOW,
                "Botão direito em 2 blocos: marca o terreno",
                "Dentro dele você voa e não toma dano de queda",
                "Agachar + botão direito: apaga o terreno"),
        LAVA(Material.MAGMA_CREAM, "Relíquia da Lava", NamedTextColor.GOLD,
                "No inventário: imune a fogo e lava",
                "Permite nadar na lava"),
        GELO(Material.PACKED_ICE, "Relíquia do Gelo", NamedTextColor.AQUA,
                "Botão direito: congela todos ao redor"),
        PICARETA(Material.NETHERITE_PICKAXE, "Picareta Suprema", NamedTextColor.RED,
                "Quebra até blocos inquebráveis");

        final Material material;
        final String nome;
        final NamedTextColor cor;
        final String[] descricao;

        Reliquia(Material material, String nome, NamedTextColor cor, String... descricao) {
            this.material = material;
            this.nome = nome;
            this.cor = cor;
            this.descricao = descricao;
        }
    }

    private final Plugin plugin;
    private final NamespacedKey chave;

    Itens(Plugin plugin) {
        this.plugin = plugin;
        this.chave = new NamespacedKey(plugin, "reliquia");
    }

    ItemStack criar(Reliquia reliquia) {
        ItemStack item = new ItemStack(reliquia.material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(reliquia.nome, reliquia.cor)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = Arrays.stream(reliquia.descricao)
                .map(linha -> (Component) Component.text(linha, NamedTextColor.GRAY)
                        .decoration(TextDecoration.ITALIC, false))
                .toList();
        meta.lore(lore);
        meta.setEnchantmentGlintOverride(true);
        meta.setUnbreakable(true);
        meta.getPersistentDataContainer().set(chave, PersistentDataType.STRING, reliquia.name());
        if (reliquia == Reliquia.PICARETA) {
            meta.addEnchant(Enchantment.EFFICIENCY, 5, true);
        }
        item.setItemMeta(meta);
        return item;
    }

    boolean eh(ItemStack item, Reliquia reliquia) {
        if (item == null || item.getType() != reliquia.material || !item.hasItemMeta()) return false;
        String valor = item.getItemMeta().getPersistentDataContainer().get(chave, PersistentDataType.STRING);
        return reliquia.name().equals(valor);
    }

    boolean ehReliquia(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(chave, PersistentDataType.STRING);
    }

    boolean temNoInventario(Player player, Reliquia reliquia) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (eh(item, reliquia)) return true;
        }
        return false;
    }

    /** Se estiver recarregando, avisa e retorna false. Senao inicia a recarga e retorna true. */
    boolean usarRecarga(Player player, String nome, int segundos) {
        NamespacedKey k = new NamespacedKey(plugin, "recarga_" + nome);
        long agora = System.currentTimeMillis();
        long fim = player.getPersistentDataContainer().getOrDefault(k, PersistentDataType.LONG, 0L);
        if (agora < fim) {
            long falta = (fim - agora + 999) / 1000;
            player.sendActionBar(Component.text("Recarregando: " + falta + "s", NamedTextColor.RED));
            return false;
        }
        player.getPersistentDataContainer().set(k, PersistentDataType.LONG, agora + segundos * 1000L);
        return true;
    }
}
