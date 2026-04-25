package com.opank.waserverchat;

import com.opank.waserverchat.bridge.ProcessManager;
import com.opank.waserverchat.bridge.SocketBridge;
import com.opank.waserverchat.commands.WaCommand;
import com.opank.waserverchat.config.ConfigManager;
import com.opank.waserverchat.listeners.ChatListener;
import com.opank.waserverchat.utils.ResourceExtractor;
import com.opank.waserverchat.utils.SmartDownloader;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * WaServerChat - Plugin WA buatan opank with vibe code
 * Bridge Minecraft server chat dengan WhatsApp Group
 */
public class WaServerChat extends JavaPlugin {
    private static WaServerChat instance;
    private ConfigManager configManager;
    private ProcessManager processManager;
    private SocketBridge socketBridge;
    private SmartDownloader downloader;
    private ResourceExtractor extractor;
    
    @Override
    public void onEnable() {
        instance = this;
        
        getLogger().info("=================================");
        getLogger().info("  WaServerChat v" + getDescription().getVersion());
        getLogger().info("  Plugin WA buatan opank");
        getLogger().info("  with vibe code 😎");
        getLogger().info("=================================");
        
        // Load configuration
        configManager = new ConfigManager(this);
        if (!configManager.load()) {
            getLogger().severe("Failed to load configuration! Disabling plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Check if WhatsApp is enabled
        if (!configManager.isWhatsAppEnabled()) {
            getLogger().warning("WhatsApp is disabled in config.yml");
            getLogger().warning("Set 'whatsapp.enabled: true' to enable the plugin");
            return;
        }
        
        // Initialize downloader
        downloader = new SmartDownloader(this);
        
        // Initialize extractor
        extractor = new ResourceExtractor(this);
        
        // Extract bridge files from JAR
        getLogger().info("Setting up WhatsApp bridge...");
        if (!extractor.extractBridgeFiles()) {
            getLogger().severe("Failed to extract bridge files! Disabling plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Check and download Node.js if needed
        File nodeBinary = downloader.getNodeBinaryPath();
        if (!nodeBinary.exists()) {
            getLogger().info("Node.js binary not found. Starting download...");
            if (!downloader.downloadAndExtract()) {
                getLogger().severe("Failed to download Node.js! Disabling plugin...");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        } else {
            getLogger().info("Node.js binary found: " + nodeBinary.getAbsolutePath());
        }
        
        // Install npm dependencies if needed
        if (!extractor.isBridgeReady()) {
            getLogger().info("Installing npm dependencies...");
            if (!extractor.installDependencies(nodeBinary)) {
                getLogger().severe("Failed to install npm dependencies! Disabling plugin...");
                getServer().getPluginManager().disablePlugin(this);
                return;
            }
        } else {
            getLogger().info("npm dependencies already installed");
        }
        
        // Initialize socket bridge
        socketBridge = new SocketBridge(this);
        
        // Initialize process manager
        processManager = new ProcessManager(this, nodeBinary);
        
        // Start Node.js process
        if (!processManager.start()) {
            getLogger().severe("Failed to start Node.js process! Disabling plugin...");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Connect socket bridge
        getServer().getScheduler().runTaskLaterAsynchronously(this, () -> {
            if (!socketBridge.connect()) {
                getLogger().severe("Failed to connect to Node.js bridge!");
            }
        }, 40L); // Wait 2 seconds for Node.js to start
        
        // Register listeners
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        
        // Register commands
        getCommand("wa").setExecutor(new WaCommand(this));
        
        getLogger().info("Plugin enabled successfully!");
        getLogger().info("Waiting for WhatsApp connection...");
        
        // Send server start notification after bridge is ready
        getServer().getScheduler().runTaskLaterAsynchronously(this, () -> {
            if (socketBridge.isConnected()) {
                getLogger().info("Sending server start notification...");
                socketBridge.sendServerNotification("start");
            } else {
                getLogger().warning("Bridge not connected yet, skipping server start notification");
            }
        }, 200L); // Wait 10 seconds for everything to be ready
    }
    
    @Override
    public void onDisable() {
        getLogger().info("Shutting down WaServerChat...");
        
        // Send server stop notification with player list
        if (socketBridge != null && socketBridge.isConnected()) {
            socketBridge.sendServerNotification("stop");
            
            // Wait a bit for message to be sent
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        
        // Disconnect socket
        if (socketBridge != null) {
            socketBridge.disconnect();
        }
        
        // Stop Node.js process
        if (processManager != null) {
            processManager.stop();
        }
        
        getLogger().info("Plugin disabled. Goodbye!");
    }
    
    public static WaServerChat getInstance() {
        return instance;
    }
    
    public ConfigManager getConfigManager() {
        return configManager;
    }
    
    public ProcessManager getProcessManager() {
        return processManager;
    }
    
    public SocketBridge getSocketBridge() {
        return socketBridge;
    }
    
    public void reload() {
        configManager.load();
        getLogger().info("Configuration reloaded!");
    }
}
