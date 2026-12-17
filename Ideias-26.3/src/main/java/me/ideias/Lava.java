package me.ideias;

import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityToggleSwimEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

/** Lava: imunidade a fogo e natacao na lava. */
final class Lava implements Listener {

    private static final double VELOCIDADE = 0.17;
    private static final double VELOCIDADE_CORRENDO = 0.30;

    private final Plugin plugin;
    private final Itens itens;

    Lava(Plugin plugin, Itens itens) {
        this.plugin = plugin;
        this.itens = itens;
    }

    void tick() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            if (!itens.temNoInventario(player, Itens.Reliquia.LAVA)) continue;
            if (player.getFireTicks() > 0) player.setFireTicks(0);
            if (!player.isInLava()) continue;
            if (player.isFlying() || player.isInsideVehicle()
                    || player.getGameMode() == GameMode.SPECTATOR) continue;

            // melhora a visao dentro da lava
            player.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 40, 0, true, false, true));
            nadar(player);
        }
    }

    // O cliente trata lava como algo lento, entao o movimento e empurrado pelo servidor.
    private void nadar(Player player) {
        Input input = player.getCurrentInput();
        Vector olhar = player.getLocation().getDirection();
        Vector frente = olhar.clone().setY(0);
        if (frente.lengthSquared() > 0) frente.normalize();
        Vector direita = new Vector(-frente.getZ(), 0, frente.getX());

        Vector rumo = new Vector();
        if (input.isForward()) rumo.add(olhar);
        if (input.isBackward()) rumo.subtract(olhar);
        if (input.isRight()) rumo.add(direita);
        if (input.isLeft()) rumo.subtract(direita);
        if (input.isJump()) rumo.add(new Vector(0, 1, 0));
        if (input.isSneak()) rumo.add(new Vector(0, -1, 0));

        boolean correndo = input.isSprint() && input.isForward();
        if (rumo.lengthSquared() > 0) {
            rumo.normalize().multiply(correndo ? VELOCIDADE_CORRENDO : VELOCIDADE);
        } else {
            rumo.setY(-0.02); // afunda devagar, como na agua
        }
        player.setVelocity(rumo);
        player.setFallDistance(0);
        if (correndo) player.setSwimming(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void aoPararDeNadar(EntityToggleSwimEvent event) {
        if (event.isSwimming() || !(event.getEntity() instanceof Player player)) return;
        if (player.isInLava() && player.isSprinting()
                && itens.temNoInventario(player, Itens.Reliquia.LAVA)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aoQueimar(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        switch (event.getCause()) {
            case FIRE, FIRE_TICK, LAVA, HOT_FLOOR, CAMPFIRE -> {
                if (itens.temNoInventario(player, Itens.Reliquia.LAVA)) {
                    event.setCancelled(true);
                    player.setFireTicks(0);
                }
            }
            default -> { }
        }
    }
}
