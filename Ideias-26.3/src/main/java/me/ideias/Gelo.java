package me.ideias;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Gelo: congela jogadores e mobs ao redor. */
final class Gelo implements Listener {

    private record Congelado(LivingEntity alvo, long fim) { }

    private final Plugin plugin;
    private final Itens itens;
    private final NamespacedKey chaveSemIA;
    private final Map<UUID, Congelado> congelados = new HashMap<>();

    Gelo(Plugin plugin, Itens itens) {
        this.plugin = plugin;
        this.itens = itens;
        this.chaveSemIA = new NamespacedKey(plugin, "congelado");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 2L);
    }

    @EventHandler
    public void aoUsar(PlayerInteractEvent event) {
        Action acao = event.getAction();
        if (acao != Action.RIGHT_CLICK_AIR && acao != Action.RIGHT_CLICK_BLOCK) return;
        if (!itens.eh(event.getItem(), Itens.Reliquia.GELO)) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (congelados.containsKey(player.getUniqueId())) return;
        if (!itens.usarRecarga(player, "gelo", plugin.getConfig().getInt("gelo.recarga-segundos"))) return;

        double raio = plugin.getConfig().getDouble("gelo.raio");
        int segundos = plugin.getConfig().getInt("gelo.duracao-segundos");
        long fim = System.currentTimeMillis() + segundos * 1000L;
        int total = 0;

        for (Entity entidade : player.getNearbyEntities(raio, raio, raio)) {
            if (!(entidade instanceof LivingEntity alvo) || alvo instanceof ArmorStand) continue;
            if (alvo.getLocation().distanceSquared(player.getLocation()) > raio * raio) continue;
            if (alvo instanceof Player outro && (outro.getGameMode() == GameMode.CREATIVE
                    || outro.getGameMode() == GameMode.SPECTATOR)) continue;

            if (alvo instanceof Mob mob && mob.hasAI()) {
                mob.getPersistentDataContainer().set(chaveSemIA, PersistentDataType.BYTE, (byte) 1);
                mob.setAI(false);
            }
            alvo.setVelocity(new Vector());
            if (alvo instanceof Player outro) {
                outro.sendMessage(Component.text("Você foi congelado!", NamedTextColor.AQUA));
            }
            congelados.put(alvo.getUniqueId(), new Congelado(alvo, fim));
            total++;
        }

        player.playSound(player.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        player.sendActionBar(Component.text(total + " alvo(s) congelado(s)", NamedTextColor.AQUA));
    }

    private void tick() {
        long agora = System.currentTimeMillis();
        for (Congelado c : new ArrayList<>(congelados.values())) {
            if (agora >= c.fim() || !c.alvo().isValid()) {
                descongelar(c.alvo());
                continue;
            }
            c.alvo().setFreezeTicks(c.alvo().getMaxFreezeTicks() - 1); // efeito de gelo na tela
            c.alvo().getWorld().spawnParticle(Particle.SNOWFLAKE,
                    c.alvo().getLocation().add(0, 1, 0), 3, 0.3, 0.5, 0.3, 0);
        }
    }

    private void descongelar(LivingEntity alvo) {
        congelados.remove(alvo.getUniqueId());
        alvo.setFreezeTicks(0);
        devolverIA(alvo);
    }

    private void devolverIA(Entity entidade) {
        if (entidade instanceof Mob mob && mob.getPersistentDataContainer().has(chaveSemIA, PersistentDataType.BYTE)) {
            mob.setAI(true);
            mob.getPersistentDataContainer().remove(chaveSemIA);
        }
    }

    void descongelarTudo() {
        new ArrayList<>(congelados.values()).forEach(c -> descongelar(c.alvo()));
    }

    // Mob que ficou em um chunk descarregado enquanto estava congelado.
    @EventHandler
    public void aoCarregar(EntitiesLoadEvent event) {
        event.getEntities().stream()
                .filter(e -> !congelados.containsKey(e.getUniqueId()))
                .forEach(this::devolverIA);
    }

    private boolean preso(Player player) {
        return congelados.containsKey(player.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void aoMover(PlayerMoveEvent event) {
        if (!preso(event.getPlayer())) return;
        Location de = event.getFrom();
        Location para = event.getTo();
        if (de.getX() == para.getX() && de.getY() == para.getY() && de.getZ() == para.getZ()) return;
        Location travado = de.clone();
        travado.setYaw(para.getYaw());
        travado.setPitch(para.getPitch());
        event.setTo(travado);
    }

    @EventHandler(ignoreCancelled = true)
    public void aoTeleportar(PlayerTeleportEvent event) {
        var causa = event.getCause();
        if (preso(event.getPlayer()) && (causa == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                || causa == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aoAtacar(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player && preso(player)) event.setCancelled(true);
    }

    @EventHandler
    public void aoSair(PlayerQuitEvent event) {
        if (preso(event.getPlayer())) descongelar(event.getPlayer());
    }
}
