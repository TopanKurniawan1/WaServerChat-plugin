package com.opank.waserverchat.config;

import com.opank.waserverchat.WaServerChat;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Manages plugin configuration
 */
public class ConfigManager {
    private final WaServerChat plugin;
    private FileConfiguration config;
    
    public ConfigManager(WaServerChat plugin) {
        this.plugin = plugin;
    }
    
    public boolean load() {
        try {
            plugin.saveDefaultConfig();
            plugin.reloadConfig();
            config = plugin.getConfig();
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Error loading config: " + e.getMessage());
            return false;
        }
    }
    
    // WhatsApp Settings
    public boolean isWhatsAppEnabled() {
        return config.getBoolean("whatsapp.enabled", true);
    }
    
    public String getGroupId() {
        return config.getString("whatsapp.group-id", "");
    }
    
    // Socket Settings
    public int getSocketPort() {
        return config.getInt("socket.port", 25566);
    }
    
    public String getSocketHost() {
        return config.getString("socket.host", "localhost");
    }
    
    // Message Formatting
    public String getMinecraftToWaFormat() {
        return config.getString("messages.minecraft-to-wa", "[MC] {player}: {message}");
    }
    
    public String getWaToMinecraftFormat() {
        return config.getString("messages.wa-to-minecraft", "&b[WA] &f{sender}: {message}");
    }
    
    public String getPlayerJoinFormat() {
        return config.getString("messages.player-join", "&a{player} joined the game");
    }
    
    public String getPlayerLeaveFormat() {
        return config.getString("messages.player-leave", "&c{player} left the game");
    }
    
    public String getPlayerDeathFormat() {
        return config.getString("messages.player-death", "&7{death_message}");
    }
    
    // Features
    public boolean isSendJoinLeave() {
        return config.getBoolean("features.send-join-leave", true);
    }
    
    public boolean isSendDeathMessages() {
        return config.getBoolean("features.send-death-messages", true);
    }
    
    public boolean isSendAchievements() {
        return config.getBoolean("features.send-achievements", false);
    }
    
    // Advanced Settings
    public boolean isAutoReconnect() {
        return config.getBoolean("advanced.auto-reconnect", true);
    }
    
    public int getMaxReconnectAttempts() {
        return config.getInt("advanced.max-reconnect-attempts", 3);
    }
    
    public boolean isDebug() {
        return config.getBoolean("advanced.debug", false);
    }
    
    public int getDownloadTimeout() {
        return config.getInt("advanced.download-timeout", 300);
    }
}
