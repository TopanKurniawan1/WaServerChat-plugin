package com.opank.waserverchat.listeners;

import com.opank.waserverchat.WaServerChat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerAdvancementDoneEvent;

/**
 * Listener untuk event Minecraft
 */
public class ChatListener implements Listener {
    private final WaServerChat plugin;
    
    public ChatListener(WaServerChat plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Handle player chat
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String message = event.getMessage();
        
        // Format message
        String format = plugin.getConfigManager().getMinecraftToWaFormat();
        String formatted = format
            .replace("{player}", player.getName())
            .replace("{message}", message);
        
        // Send to WhatsApp
        plugin.getSocketBridge().sendToWhatsApp(formatted);
    }
    
    /**
     * Handle player join
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!plugin.getConfigManager().isSendJoinLeave()) {
            plugin.getLogger().info("Player join/leave notifications disabled");
            return;
        }
        
        Player player = event.getPlayer();
        
        // Get online player count and max players
        int onlineCount = plugin.getServer().getOnlinePlayers().size();
        int maxPlayers = plugin.getServer().getMaxPlayers();
        
        // Format message with player count
        String format = plugin.getConfigManager().getPlayerJoinFormat();
        String message = format
            .replace("{player}", player.getName())
            .replace("{online}", String.valueOf(onlineCount))
            .replace("{max}", String.valueOf(maxPlayers));
        
        // Remove color codes for WhatsApp
        message = message.replaceAll("&[0-9a-fk-or]", "");
        
        plugin.getLogger().info("[PlayerJoin] Sending to WA: " + message);
        plugin.getSocketBridge().sendToWhatsApp(message);
    }
    
    /**
     * Handle player quit
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!plugin.getConfigManager().isSendJoinLeave()) {
            plugin.getLogger().info("Player join/leave notifications disabled");
            return;
        }
        
        Player player = event.getPlayer();
        
        // Get online player count and max players (subtract 1 because player hasn't left yet)
        int onlineCount = plugin.getServer().getOnlinePlayers().size() - 1;
        int maxPlayers = plugin.getServer().getMaxPlayers();
        
        // Format message with player count
        String format = plugin.getConfigManager().getPlayerLeaveFormat();
        String message = format
            .replace("{player}", player.getName())
            .replace("{online}", String.valueOf(onlineCount))
            .replace("{max}", String.valueOf(maxPlayers));
        
        // Remove color codes for WhatsApp
        message = message.replaceAll("&[0-9a-fk-or]", "");
        
        plugin.getLogger().info("[PlayerQuit] Sending to WA: " + message);
        plugin.getSocketBridge().sendToWhatsApp(message);
    }
    
    /**
     * Handle player death
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerDeath(PlayerDeathEvent event) {
        if (!plugin.getConfigManager().isSendDeathMessages()) {
            return;
        }
        
        String deathMessage = event.getDeathMessage();
        if (deathMessage == null || deathMessage.isEmpty()) {
            return;
        }
        
        String format = plugin.getConfigManager().getPlayerDeathFormat();
        String message = format.replace("{death_message}", deathMessage);
        
        // Remove color codes for WhatsApp
        message = message.replaceAll("&[0-9a-fk-or]", "");
        
        plugin.getSocketBridge().sendToWhatsApp(message);
    }
    
    /**
     * Handle player advancement
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerAdvancement(PlayerAdvancementDoneEvent event) {
        Player player = event.getPlayer();
        String advancementKey = event.getAdvancement().getKey().getKey();
        
        // Skip recipe advancements (too spammy)
        if (advancementKey.startsWith("recipes/")) {
            return;
        }
        
        // Get advancement display name
        String advancementName = advancementKey;
        try {
            if (event.getAdvancement().getDisplay() != null) {
                // Use title() method for Paper API
                advancementName = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(event.getAdvancement().getDisplay().title());
            }
        } catch (Exception e) {
            // Use key if display not available
        }
        
        // Send to WhatsApp
        plugin.getSocketBridge().sendAdvancement(player.getName(), advancementName);
    }
}
