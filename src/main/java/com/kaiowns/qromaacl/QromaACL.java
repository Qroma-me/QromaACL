package com.kaiowns.qromaacl;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class QromaACL extends JavaPlugin implements Listener {

    private final Map<UUID, Long> combatTagged = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> barTasks = new ConcurrentHashMap<>();
    private long combatTagDuration;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        combatTagDuration = getConfig().getLong("cooldown", 5000L);
        Bukkit.getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        combatTagged.clear();
        barTasks.values().forEach(BukkitTask::cancel);
        barTasks.clear();
    }

    @EventHandler
    public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getEntity() instanceof Player victim && event.getDamager() instanceof Player attacker) {
            long now = System.currentTimeMillis();
            long end = now + combatTagDuration;
            combatTagged.put(victim.getUniqueId(), end);
            combatTagged.put(attacker.getUniqueId(), end);
            showActionBar(victim.getUniqueId(), end);
            showActionBar(attacker.getUniqueId(), end);
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        Long tagEnd = combatTagged.get(player.getUniqueId());
        if (tagEnd != null && System.currentTimeMillis() < tagEnd) {
            String cmd = event.getMessage().toLowerCase();
            if (cmd.startsWith("/home") || cmd.startsWith("/spawn") || cmd.startsWith("/kill")) {
                event.setCancelled(true);
                player.sendMessage("§cYou cannot use that command while in combat!");
            }
        }
    }

    private void showActionBar(UUID uuid, long endTime) {
        BukkitTask oldTask = barTasks.remove(uuid);
        if (oldTask != null) oldTask.cancel();

        BukkitTask task = Bukkit.getScheduler().runTaskTimer(this, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline()) {
                combatTagged.remove(uuid);
                BukkitTask t = barTasks.remove(uuid);
                if (t != null) t.cancel();
                return;
            }

            long now = System.currentTimeMillis();
            long remain = Math.max(0, endTime - now);
            int secondsLeft = (int) Math.ceil(remain / 1000.0);

            if (remain > 0) {
                player.sendActionBar(Component.text("Combat: " + secondsLeft + "s")
                        .color(NamedTextColor.RED));
            } else {
                combatTagged.remove(uuid);
                BukkitTask t = barTasks.remove(uuid);
                if (t != null) t.cancel();
                player.sendActionBar(Component.empty());
            }
        }, 0L, 20L);

        barTasks.put(uuid, task);
    }
}
