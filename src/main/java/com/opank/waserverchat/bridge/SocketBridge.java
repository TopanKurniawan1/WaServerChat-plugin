package com.opank.waserverchat.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.opank.waserverchat.WaServerChat;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Socket bridge untuk komunikasi dengan Node.js
 */
public class SocketBridge {
    private final WaServerChat plugin;
    private final Gson gson = new Gson();
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private Thread listenerThread;
    private volatile boolean connected = false;
    
    // Cache for WhatsApp status
    private volatile String waPhone = null;
    private volatile String waGroupName = null;
    private volatile int waGroupParticipants = 0;
    private volatile boolean waGroupSelected = false;
    
    public SocketBridge(WaServerChat plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Connect to Node.js socket server
     */
    public boolean connect() {
        try {
            String host = plugin.getConfigManager().getSocketHost();
            int port = plugin.getConfigManager().getSocketPort();
            
            plugin.getLogger().info("Connecting to Node.js bridge at " + host + ":" + port);
            
            socket = new Socket(host, port);
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
            
            connected = true;
            
            // Start listener thread
            startListener();
            
            plugin.getLogger().info("Connected to Node.js bridge!");
            return true;
            
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to connect to Node.js bridge: " + e.getMessage());
            
            // Retry after delay
            plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                plugin.getLogger().info("Retrying connection...");
                connect();
            }, 100L); // Retry after 5 seconds
            
            return false;
        }
    }
    
    /**
     * Disconnect from socket
     */
    public void disconnect() {
        connected = false;
        
        try {
            if (writer != null) {
                writer.close();
            }
            if (reader != null) {
                reader.close();
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
            if (listenerThread != null && listenerThread.isAlive()) {
                listenerThread.interrupt();
            }
            
            plugin.getLogger().info("Disconnected from Node.js bridge");
        } catch (Exception e) {
            plugin.getLogger().warning("Error during disconnect: " + e.getMessage());
        }
    }
    
    /**
     * Send message to WhatsApp
     */
    public void sendToWhatsApp(String message) {
        if (!connected || writer == null) {
            plugin.getLogger().warning("Cannot send message: Not connected to bridge");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "minecraft_message");
            json.addProperty("message", message);
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Sent to WA: " + message);
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error sending message: " + e.getMessage());
        }
    }
    
    /**
     * Send server notification (start/stop)
     */
    public void sendServerNotification(String type) {
        if (!connected || writer == null) {
            plugin.getLogger().warning("Cannot send notification: Not connected to bridge");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "server_notification");
            json.addProperty("notificationType", type);
            
            // Add player list if stopping
            if ("stop".equals(type)) {
                com.google.gson.JsonArray players = new com.google.gson.JsonArray();
                plugin.getServer().getOnlinePlayers().forEach(p -> players.add(p.getName()));
                json.add("players", players);
            }
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            plugin.getLogger().info("Sent server " + type + " notification");
        } catch (Exception e) {
            plugin.getLogger().severe("Error sending notification: " + e.getMessage());
        }
    }
    
    /**
     * Send advancement notification
     */
    public void sendAdvancement(String playerName, String advancement) {
        if (!connected || writer == null) {
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "advancement");
            json.addProperty("player", playerName);
            json.addProperty("advancement", advancement);
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Sent advancement: " + playerName + " - " + advancement);
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error sending advancement: " + e.getMessage());
        }
    }
    
    /**
     * Start listener thread for incoming messages
     */
    private void startListener() {
        listenerThread = new Thread(() -> {
            try {
                String line;
                while (connected && (line = reader.readLine()) != null) {
                    handleIncomingMessage(line);
                }
            } catch (IOException e) {
                if (connected) {
                    plugin.getLogger().warning("Connection lost: " + e.getMessage());
                    connected = false;
                    
                    // Try to reconnect
                    if (plugin.getConfigManager().isAutoReconnect()) {
                        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                            plugin.getLogger().info("Attempting to reconnect...");
                            connect();
                        }, 100L);
                    }
                }
            }
        }, "WaServerChat-SocketListener");
        
        listenerThread.setDaemon(true);
        listenerThread.start();
    }
    
    /**
     * Handle incoming message from Node.js
     */
    private void handleIncomingMessage(String jsonString) {
        try {
            JsonObject json = gson.fromJson(jsonString, JsonObject.class);
            String type = json.get("type").getAsString();
            
            switch (type) {
                case "whatsapp_message":
                    handleWhatsAppMessage(json);
                    break;
                    
                case "status":
                    handleStatusUpdate(json);
                    break;
                    
                case "error":
                    handleError(json);
                    break;
                    
                case "groups_list":
                    handleGroupsList(json);
                    break;
                    
                case "group_selected":
                    handleGroupSelected(json);
                    break;
                    
                case "qr_result":
                    handleQRResult(json);
                    break;
                    
                case "logout_result":
                    handleLogoutResult(json);
                    break;
                    
                case "reconnect_result":
                    handleReconnectResult(json);
                    break;
                    
                case "connection_status":
                    handleConnectionStatus(json);
                    break;
                    
                default:
                    if (plugin.getConfigManager().isDebug()) {
                        plugin.getLogger().info("Unknown message type: " + type);
                    }
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Error handling message: " + e.getMessage());
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().severe("Raw message: " + jsonString);
            }
        }
    }
    
    /**
     * Handle WhatsApp message
     */
    private void handleWhatsAppMessage(JsonObject json) {
        String sender = json.get("sender").getAsString();
        String message = json.get("message").getAsString();
        
        // Format message
        String format = plugin.getConfigManager().getWaToMinecraftFormat();
        String formatted = format
            .replace("{sender}", sender)
            .replace("{message}", message);
        
        // Translate color codes
        formatted = ChatColor.translateAlternateColorCodes('&', formatted);
        
        // Broadcast to all players
        final String finalMessage = formatted;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            Bukkit.broadcastMessage(finalMessage);
        });
        
        if (plugin.getConfigManager().isDebug()) {
            plugin.getLogger().info("WA -> MC: " + sender + ": " + message);
        }
    }
    
    /**
     * Handle status update
     */
    private void handleStatusUpdate(JsonObject json) {
        String status = json.get("status").getAsString();
        String info = json.has("info") ? json.get("info").getAsString() : "";
        
        switch (status) {
            case "connected":
                plugin.getLogger().info("✓ WhatsApp connected!");
                break;
                
            case "disconnected":
                plugin.getLogger().warning("WhatsApp disconnected: " + info);
                break;
                
            case "qr":
                // Don't log here to avoid interfering with QR code display
                // QR code is already displayed by Node.js bridge
                break;
                
            case "ready":
                plugin.getLogger().info("WhatsApp bridge is ready!");
                break;
                
            default:
                plugin.getLogger().info("Status: " + status + " - " + info);
        }
    }
    
    /**
     * Handle error
     */
    private void handleError(JsonObject json) {
        String error = json.get("error").getAsString();
        plugin.getLogger().severe("Bridge error: " + error);
    }
    
    /**
     * Request groups list from WhatsApp
     */
    public void requestGroupsList(org.bukkit.command.CommandSender sender) {
        if (!connected || writer == null) {
            String msg = ChatColor.RED + "✗ Not connected to WhatsApp bridge!";
            sender.sendMessage(msg);
            plugin.getLogger().warning("Not connected to WhatsApp bridge!");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "list_groups");
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Requested groups list");
            }
        } catch (Exception e) {
            String msg = ChatColor.RED + "✗ Error requesting groups: " + e.getMessage();
            sender.sendMessage(msg);
            plugin.getLogger().severe("Error requesting groups: " + e.getMessage());
        }
    }
    
    /**
     * Select a WhatsApp group
     */
    public void selectGroup(int groupNumber, org.bukkit.command.CommandSender sender) {
        if (!connected || writer == null) {
            sender.sendMessage(ChatColor.RED + "✗ Not connected to WhatsApp bridge!");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "select_group");
            json.addProperty("groupNumber", groupNumber);
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Selecting group #" + groupNumber);
            }
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "✗ Error selecting group: " + e.getMessage());
            plugin.getLogger().severe("Error selecting group: " + e.getMessage());
        }
    }
    
    /**
     * Request QR code for login
     */
    public void requestQR(org.bukkit.command.CommandSender sender) {
        if (!connected || writer == null) {
            sender.sendMessage(ChatColor.RED + "✗ Not connected to WhatsApp bridge!");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "request_qr");
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Requesting QR code");
            }
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "✗ Error requesting QR: " + e.getMessage());
            plugin.getLogger().severe("Error requesting QR: " + e.getMessage());
        }
    }
    
    /**
     * Logout from WhatsApp
     */
    public void logout(org.bukkit.command.CommandSender sender) {
        if (!connected || writer == null) {
            sender.sendMessage(ChatColor.RED + "✗ Not connected to WhatsApp bridge!");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "logout");
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Logging out from WhatsApp");
            }
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "✗ Error logging out: " + e.getMessage());
            plugin.getLogger().severe("Error logging out: " + e.getMessage());
        }
    }
    
    /**
     * Request reconnect to WhatsApp
     */
    public void requestReconnect(org.bukkit.command.CommandSender sender) {
        if (!connected || writer == null) {
            sender.sendMessage(ChatColor.RED + "✗ Not connected to WhatsApp bridge!");
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "reconnect");
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
            
            if (plugin.getConfigManager().isDebug()) {
                plugin.getLogger().info("Requesting WhatsApp reconnect");
            }
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "✗ Error requesting reconnect: " + e.getMessage());
            plugin.getLogger().severe("Error requesting reconnect: " + e.getMessage());
        }
    }
    
    /**
     * Handle groups list response
     */
    private void handleGroupsList(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        
        if (!success) {
            String error = json.has("error") ? json.get("error").getAsString() : "Unknown error";
            plugin.getLogger().warning("Failed to get groups: " + error);
            
            // Broadcast error to console and all online ops
            String errorMsg = ChatColor.RED + "✗ Failed to get groups: " + error;
            plugin.getLogger().info(ChatColor.stripColor(errorMsg));
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().getOnlinePlayers().stream()
                    .filter(p -> p.isOp())
                    .forEach(p -> p.sendMessage(errorMsg));
            });
            return;
        }
        
        // Parse groups array
        com.google.gson.JsonArray groupsArray = json.getAsJsonArray("groups");
        
        // Log to console
        plugin.getLogger().info("=== WhatsApp Groups ===");
        plugin.getLogger().info("");
        for (int i = 0; i < groupsArray.size(); i++) {
            JsonObject group = groupsArray.get(i).getAsJsonObject();
            int number = group.get("number").getAsInt();
            String name = group.get("name").getAsString();
            int participants = group.get("participants").getAsInt();
            
            plugin.getLogger().info("#" + number + " - " + name + " (" + participants + " members)");
        }
        plugin.getLogger().info("");
        plugin.getLogger().info("Use /wa selectgroup <number> to select a group");
        plugin.getLogger().info("=====================");
        
        // Send to online ops
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> p.isOp())
                .forEach(p -> {
                    p.sendMessage(ChatColor.GOLD + "=== WhatsApp Groups ===");
                    p.sendMessage("");
                    
                    for (int i = 0; i < groupsArray.size(); i++) {
                        JsonObject group = groupsArray.get(i).getAsJsonObject();
                        int number = group.get("number").getAsInt();
                        String name = group.get("name").getAsString();
                        int participants = group.get("participants").getAsInt();
                        
                        p.sendMessage(ChatColor.AQUA + "#" + number + ChatColor.WHITE + " - " + 
                                    ChatColor.YELLOW + name + ChatColor.GRAY + " (" + participants + " members)");
                    }
                    
                    p.sendMessage("");
                    p.sendMessage(ChatColor.GREEN + "Use " + ChatColor.WHITE + "/wa selectgroup <number>" + 
                                ChatColor.GREEN + " to select a group");
                    p.sendMessage(ChatColor.GOLD + "=====================");
                });
        });
    }
    
    /**
     * Handle group selected response
     */
    private void handleGroupSelected(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        
        if (!success) {
            String error = json.has("error") ? json.get("error").getAsString() : "Unknown error";
            plugin.getLogger().warning("Failed to select group: " + error);
            
            // Broadcast error to all online ops
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().getOnlinePlayers().stream()
                    .filter(p -> p.isOp())
                    .forEach(p -> p.sendMessage(ChatColor.RED + "✗ Failed to select group: " + error));
            });
            return;
        }
        
        // Parse group info
        JsonObject group = json.getAsJsonObject("group");
        String name = group.get("name").getAsString();
        String id = group.get("id").getAsString();
        int participants = group.get("participants").getAsInt();
        
        plugin.getLogger().info("Selected group: " + name + " (" + participants + " members)");
        
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> p.isOp())
                .forEach(p -> {
                    p.sendMessage(ChatColor.GREEN + "✓ Successfully selected group!");
                    p.sendMessage(ChatColor.AQUA + "Group: " + ChatColor.WHITE + name);
                    p.sendMessage(ChatColor.AQUA + "Members: " + ChatColor.WHITE + participants);
                    p.sendMessage(ChatColor.GREEN + "Chat sync is now active!");
                });
        });
    }
    
    /**
     * Handle QR result response
     */
    private void handleQRResult(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        
        if (!success) {
            String error = json.has("error") ? json.get("error").getAsString() : "Unknown error";
            plugin.getLogger().warning("Failed to get QR: " + error);
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().getOnlinePlayers().stream()
                    .filter(p -> p.isOp())
                    .forEach(p -> p.sendMessage(ChatColor.RED + "✗ " + error));
            });
            return;
        }
        
        String message = json.has("message") ? json.get("message").getAsString() : "QR code generated";
        plugin.getLogger().info(message);
        
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> p.isOp())
                .forEach(p -> {
                    p.sendMessage(ChatColor.GREEN + "✓ " + message);
                    p.sendMessage(ChatColor.YELLOW + "Check server console for QR code!");
                });
        });
    }
    
    /**
     * Handle logout result response
     */
    private void handleLogoutResult(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        
        if (!success) {
            String error = json.has("error") ? json.get("error").getAsString() : "Unknown error";
            plugin.getLogger().warning("Failed to logout: " + error);
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().getOnlinePlayers().stream()
                    .filter(p -> p.isOp())
                    .forEach(p -> p.sendMessage(ChatColor.RED + "✗ Failed to logout: " + error));
            });
            return;
        }
        
        String message = json.has("message") ? json.get("message").getAsString() : "Logged out successfully";
        plugin.getLogger().info(message);
        
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> p.isOp())
                .forEach(p -> {
                    p.sendMessage(ChatColor.GREEN + "✓ " + message);
                    p.sendMessage(ChatColor.YELLOW + "Use /wa qr to login again");
                });
        });
    }
    
    /**
     * Handle reconnect result response
     */
    private void handleReconnectResult(JsonObject json) {
        boolean success = json.get("success").getAsBoolean();
        
        if (!success) {
            String error = json.has("error") ? json.get("error").getAsString() : "Unknown error";
            plugin.getLogger().warning("Failed to reconnect: " + error);
            
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                plugin.getServer().getOnlinePlayers().stream()
                    .filter(p -> p.isOp())
                    .forEach(p -> p.sendMessage(ChatColor.RED + "✗ Failed to reconnect: " + error));
            });
            return;
        }
        
        String message = json.has("message") ? json.get("message").getAsString() : "Reconnecting...";
        plugin.getLogger().info(message);
        
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            plugin.getServer().getOnlinePlayers().stream()
                .filter(p -> p.isOp())
                .forEach(p -> p.sendMessage(ChatColor.GREEN + "✓ " + message));
        });
    }
    
    /**
     * Handle connection status response
     */
    private void handleConnectionStatus(JsonObject json) {
        boolean waConnected = json.has("connected") && json.get("connected").getAsBoolean();
        
        if (waConnected) {
            waPhone = json.has("phone") ? json.get("phone").getAsString() : null;
            waGroupSelected = json.has("groupSelected") && json.get("groupSelected").getAsBoolean();
            waGroupName = json.has("groupName") && !json.get("groupName").isJsonNull() 
                ? json.get("groupName").getAsString() : null;
            waGroupParticipants = json.has("groupParticipants") 
                ? json.get("groupParticipants").getAsInt() : 0;
        } else {
            waPhone = null;
            waGroupSelected = false;
            waGroupName = null;
            waGroupParticipants = 0;
        }
    }
    
    /**
     * Request WhatsApp status update
     */
    public void requestStatusUpdate() {
        if (!connected || writer == null) {
            return;
        }
        
        try {
            JsonObject json = new JsonObject();
            json.addProperty("type", "get_status");
            
            String jsonString = gson.toJson(json);
            writer.println(jsonString);
        } catch (Exception e) {
            plugin.getLogger().severe("Error requesting status: " + e.getMessage());
        }
    }
    
    /**
     * Get WhatsApp phone number
     */
    public String getWhatsAppPhone() {
        return waPhone;
    }
    
    /**
     * Get WhatsApp group name
     */
    public String getWhatsAppGroupName() {
        return waGroupName;
    }
    
    /**
     * Get WhatsApp group participants count
     */
    public int getWhatsAppGroupParticipants() {
        return waGroupParticipants;
    }
    
    /**
     * Check if WhatsApp group is selected
     */
    public boolean isWhatsAppGroupSelected() {
        return waGroupSelected;
    }
    
    /**
     * Check if connected
     */
    public boolean isConnected() {
        return connected && socket != null && !socket.isClosed();
    }
}
