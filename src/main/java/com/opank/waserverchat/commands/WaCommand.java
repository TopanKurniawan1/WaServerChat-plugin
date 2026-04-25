package com.opank.waserverchat.commands;

import com.opank.waserverchat.WaServerChat;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Command handler untuk /wa
 */
public class WaCommand implements CommandExecutor, TabCompleter {
    private final WaServerChat plugin;
    
    public WaCommand(WaServerChat plugin) {
        this.plugin = plugin;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("waserverchat.admin")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission to use this command!");
            return true;
        }
        
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        
        switch (args[0].toLowerCase()) {
            case "reload":
                handleReload(sender);
                break;
                
            case "status":
                handleStatus(sender);
                break;
                
            case "reconnect":
                handleReconnect(sender);
                break;
                
            case "listgroups":
                handleListGroups(sender);
                break;
                
            case "selectgroup":
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /wa selectgroup <number>");
                    return true;
                }
                try {
                    int groupNumber = Integer.parseInt(args[1]);
                    handleSelectGroup(sender, groupNumber);
                } catch (NumberFormatException e) {
                    sender.sendMessage(ChatColor.RED + "Invalid number! Usage: /wa selectgroup <number>");
                }
                break;
                
            case "qr":
                handleQR(sender);
                break;
                
            case "logout":
                handleLogout(sender);
                break;
                
            case "help":
                sendHelp(sender);
                break;
                
            default:
                sender.sendMessage(ChatColor.RED + "Unknown subcommand. Use /wa help for help.");
        }
        
        return true;
    }
    
    /**
     * Handle reload command
     */
    private void handleReload(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Reloading WaServerChat configuration...");
        
        try {
            plugin.reload();
            sender.sendMessage(ChatColor.GREEN + "✓ Configuration reloaded successfully!");
        } catch (Exception e) {
            sender.sendMessage(ChatColor.RED + "✗ Failed to reload configuration: " + e.getMessage());
            plugin.getLogger().severe("Reload error: " + e.getMessage());
        }
    }
    
    /**
     * Handle status command
     */
    private void handleStatus(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "=== WaServerChat Status ===");
        sender.sendMessage("");
        
        // Plugin version
        sender.sendMessage(ChatColor.AQUA + "Version: " + ChatColor.WHITE + plugin.getDescription().getVersion());
        
        // Node.js process status
        boolean processRunning = plugin.getProcessManager().isRunning();
        sender.sendMessage(ChatColor.AQUA + "Node.js Process: " + 
            (processRunning ? ChatColor.GREEN + "✓ Running" : ChatColor.RED + "✗ Not Running"));
        
        // Socket connection status
        boolean socketConnected = plugin.getSocketBridge().isConnected();
        sender.sendMessage(ChatColor.AQUA + "Socket Bridge: " + 
            (socketConnected ? ChatColor.GREEN + "✓ Connected" : ChatColor.RED + "✗ Disconnected"));
        
        // Configuration
        sender.sendMessage(ChatColor.AQUA + "WhatsApp Enabled: " + 
            (plugin.getConfigManager().isWhatsAppEnabled() ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
        
        sender.sendMessage(ChatColor.AQUA + "Socket Port: " + ChatColor.WHITE + 
            plugin.getConfigManager().getSocketPort());
        
        sender.sendMessage(ChatColor.AQUA + "Auto-Reconnect: " + 
            (plugin.getConfigManager().isAutoReconnect() ? ChatColor.GREEN + "Enabled" : ChatColor.RED + "Disabled"));
        
        sender.sendMessage("");
        
        // Request WhatsApp status update
        plugin.getSocketBridge().requestStatusUpdate();
        
        // Wait for response with retry logic
        plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            String phone = plugin.getSocketBridge().getWhatsAppPhone();
            String groupName = plugin.getSocketBridge().getWhatsAppGroupName();
            int groupParticipants = plugin.getSocketBridge().getWhatsAppGroupParticipants();
            boolean groupSelected = plugin.getSocketBridge().isWhatsAppGroupSelected();
            
            // If no data yet, wait a bit more and retry once
            if (phone == null && socketConnected) {
                plugin.getServer().getScheduler().runTaskLaterAsynchronously(plugin, () -> {
                    String phone2 = plugin.getSocketBridge().getWhatsAppPhone();
                    String groupName2 = plugin.getSocketBridge().getWhatsAppGroupName();
                    int groupParticipants2 = plugin.getSocketBridge().getWhatsAppGroupParticipants();
                    boolean groupSelected2 = plugin.getSocketBridge().isWhatsAppGroupSelected();
                    
                    displayWhatsAppStatus(sender, phone2, groupName2, groupParticipants2, groupSelected2);
                }, 40L); // Wait another 2 seconds
                return;
            }
            
            displayWhatsAppStatus(sender, phone, groupName, groupParticipants, groupSelected);
        }, 40L); // Wait 2 seconds for response
        
        sender.sendMessage(ChatColor.GOLD + "========================");
    }
    
    /**
     * Handle reconnect command
     */
    private void handleReconnect(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Reconnecting to WhatsApp...");
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getSocketBridge().requestReconnect(sender);
        });
    }
    
    /**
     * Handle list groups command
     */
    private void handleListGroups(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Fetching WhatsApp groups...");
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getSocketBridge().requestGroupsList(sender);
        });
    }
    
    /**
     * Handle select group command
     */
    private void handleSelectGroup(CommandSender sender, int groupNumber) {
        sender.sendMessage(ChatColor.YELLOW + "Selecting group #" + groupNumber + "...");
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getSocketBridge().selectGroup(groupNumber, sender);
        });
    }
    
    /**
     * Handle QR command
     */
    private void handleQR(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Requesting QR code...");
        sender.sendMessage(ChatColor.GRAY + "QR code will appear in server console");
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getSocketBridge().requestQR(sender);
        });
    }
    
    /**
     * Handle logout command
     */
    private void handleLogout(CommandSender sender) {
        sender.sendMessage(ChatColor.YELLOW + "Logging out from WhatsApp...");
        
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            plugin.getSocketBridge().logout(sender);
        });
    }
    
    /**
     * Display WhatsApp status information
     */
    private void displayWhatsAppStatus(CommandSender sender, String phone, String groupName, 
                                       int groupParticipants, boolean groupSelected) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            sender.sendMessage(ChatColor.GOLD + "=== WhatsApp Status ===");
            
            if (phone != null) {
                sender.sendMessage(ChatColor.AQUA + "Phone Number: " + ChatColor.WHITE + "+" + phone);
                sender.sendMessage(ChatColor.AQUA + "Connection: " + ChatColor.GREEN + "✓ Connected");
            } else {
                sender.sendMessage(ChatColor.AQUA + "Connection: " + ChatColor.RED + "✗ Not Connected");
            }
            
            if (groupSelected && groupName != null) {
                sender.sendMessage(ChatColor.AQUA + "Active Group: " + ChatColor.WHITE + groupName);
                sender.sendMessage(ChatColor.AQUA + "Participants: " + ChatColor.WHITE + groupParticipants + " members");
                sender.sendMessage(ChatColor.AQUA + "Chat Sync: " + ChatColor.GREEN + "✓ Active");
            } else {
                sender.sendMessage(ChatColor.AQUA + "Active Group: " + ChatColor.YELLOW + "None");
                sender.sendMessage(ChatColor.AQUA + "Chat Sync: " + ChatColor.RED + "✗ Inactive");
            }
            
            sender.sendMessage("");
            sender.sendMessage(ChatColor.GOLD + "========================");
        });
    }
    
    /**
     * Send help message
     */
    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "=== WaServerChat Commands ===");
        sender.sendMessage(ChatColor.AQUA + "/wa status" + ChatColor.WHITE + " - Show connection status");
        sender.sendMessage(ChatColor.AQUA + "/wa qr" + ChatColor.WHITE + " - Show QR code for login");
        sender.sendMessage(ChatColor.AQUA + "/wa logout" + ChatColor.WHITE + " - Logout from WhatsApp");
        sender.sendMessage(ChatColor.AQUA + "/wa listgroups" + ChatColor.WHITE + " - List available WhatsApp groups");
        sender.sendMessage(ChatColor.AQUA + "/wa selectgroup <number>" + ChatColor.WHITE + " - Select a group for chat sync");
        sender.sendMessage(ChatColor.AQUA + "/wa reconnect" + ChatColor.WHITE + " - Reconnect to WhatsApp");
        sender.sendMessage(ChatColor.AQUA + "/wa reload" + ChatColor.WHITE + " - Reload configuration");
        sender.sendMessage(ChatColor.AQUA + "/wa help" + ChatColor.WHITE + " - Show this help message");
        sender.sendMessage(ChatColor.GOLD + "===========================");
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("waserverchat.admin")) {
            return new ArrayList<>();
        }
        
        if (args.length == 1) {
            List<String> completions = Arrays.asList("status", "qr", "logout", "listgroups", "selectgroup", "reconnect", "reload", "help");
            List<String> result = new ArrayList<>();
            
            for (String completion : completions) {
                if (completion.toLowerCase().startsWith(args[0].toLowerCase())) {
                    result.add(completion);
                }
            }
            
            return result;
        }
        
        return new ArrayList<>();
    }
}
