package com.opank.waserverchat.bridge;

import com.opank.waserverchat.WaServerChat;

import java.io.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manages Node.js process lifecycle
 */
public class ProcessManager {
    private final WaServerChat plugin;
    private final File nodeBinary;
    private final File bridgeDir;
    private Process nodeProcess;
    private Thread outputReader;
    private final AtomicInteger restartAttempts = new AtomicInteger(0);
    private volatile boolean shouldRun = true;
    
    public ProcessManager(WaServerChat plugin, File nodeBinary) {
        this.plugin = plugin;
        this.nodeBinary = nodeBinary;
        this.bridgeDir = new File(plugin.getDataFolder(), "whatsapp-bridge");
        
        // Create bridge directory if not exists
        if (!bridgeDir.exists()) {
            bridgeDir.mkdirs();
        }
    }
    
    /**
     * Start Node.js process
     */
    public boolean start() {
        try {
            // Check if index.js exists
            File indexJs = new File(bridgeDir, "index.js");
            if (!indexJs.exists()) {
                plugin.getLogger().severe("index.js not found in whatsapp-bridge directory!");
                plugin.getLogger().severe("Please ensure all Node.js files are properly installed.");
                return false;
            }
            
            plugin.getLogger().info("Starting Node.js process...");
            plugin.getLogger().info("Node binary: " + nodeBinary.getAbsolutePath());
            plugin.getLogger().info("Bridge directory: " + bridgeDir.getAbsolutePath());
            
            ProcessBuilder pb = new ProcessBuilder(
                nodeBinary.getAbsolutePath(),
                "index.js"
            );
            pb.directory(bridgeDir);
            pb.redirectErrorStream(true);
            
            // Set environment variables
            pb.environment().put("SOCKET_PORT", String.valueOf(plugin.getConfigManager().getSocketPort()));
            pb.environment().put("GROUP_ID", plugin.getConfigManager().getGroupId());
            pb.environment().put("DEBUG", String.valueOf(plugin.getConfigManager().isDebug()));
            
            nodeProcess = pb.start();
            
            // Start output reader thread
            startOutputReader();
            
            // Start monitor thread
            startMonitor();
            
            plugin.getLogger().info("Node.js process started successfully!");
            return true;
            
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to start Node.js process: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Stop Node.js process
     */
    public void stop() {
        shouldRun = false;
        
        if (nodeProcess != null && nodeProcess.isAlive()) {
            plugin.getLogger().info("Stopping Node.js process...");
            nodeProcess.destroy();
            
            try {
                nodeProcess.waitFor();
                plugin.getLogger().info("Node.js process stopped.");
            } catch (InterruptedException e) {
                plugin.getLogger().warning("Interrupted while waiting for process to stop");
                nodeProcess.destroyForcibly();
            }
        }
        
        if (outputReader != null && outputReader.isAlive()) {
            outputReader.interrupt();
        }
    }
    
    /**
     * Restart Node.js process
     */
    public boolean restart() {
        plugin.getLogger().info("Restarting Node.js process...");
        stop();
        
        try {
            Thread.sleep(2000); // Wait 2 seconds
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        return start();
    }
    
    /**
     * Check if process is running
     */
    public boolean isRunning() {
        return nodeProcess != null && nodeProcess.isAlive();
    }
    
    /**
     * Start output reader thread
     */
    private void startOutputReader() {
        outputReader = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(nodeProcess.getInputStream()))) {
                
                String line;
                while (shouldRun && (line = reader.readLine()) != null) {
                    // Prefix with [Bridge] for clarity
                    plugin.getLogger().info("[Bridge] " + line);
                }
            } catch (IOException e) {
                if (shouldRun) {
                    plugin.getLogger().warning("Output reader error: " + e.getMessage());
                }
            }
        }, "WaServerChat-OutputReader");
        
        outputReader.setDaemon(true);
        outputReader.start();
    }
    
    /**
     * Start process monitor thread
     */
    private void startMonitor() {
        Thread monitor = new Thread(() -> {
            try {
                int exitCode = nodeProcess.waitFor();
                
                if (!shouldRun) {
                    return; // Normal shutdown
                }
                
                plugin.getLogger().warning("Node.js process exited unexpectedly! Exit code: " + exitCode);
                
                // Auto-restart if enabled
                if (plugin.getConfigManager().isAutoReconnect()) {
                    int attempts = restartAttempts.incrementAndGet();
                    int maxAttempts = plugin.getConfigManager().getMaxReconnectAttempts();
                    
                    if (attempts <= maxAttempts) {
                        plugin.getLogger().info("Auto-restart attempt " + attempts + "/" + maxAttempts);
                        
                        // Wait before restart
                        Thread.sleep(5000);
                        
                        if (restart()) {
                            restartAttempts.set(0); // Reset on successful restart
                            plugin.getLogger().info("Node.js process restarted successfully!");
                        } else {
                            plugin.getLogger().severe("Failed to restart Node.js process!");
                        }
                    } else {
                        plugin.getLogger().severe("Max restart attempts reached. Please check the logs and restart manually.");
                    }
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "WaServerChat-ProcessMonitor");
        
        monitor.setDaemon(true);
        monitor.start();
    }
}
