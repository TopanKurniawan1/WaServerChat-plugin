package com.opank.waserverchat.utils;

import com.opank.waserverchat.WaServerChat;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Smart downloader untuk Node.js binary dari GitHub Releases
 */
public class SmartDownloader {
    private final WaServerChat plugin;
    private final String NODEJS_VERSION = "v20.11.0";
    private final String NODEJS_BASE_URL = "https://nodejs.org/dist/" + NODEJS_VERSION + "/";
    private final File binariesDir;
    
    public SmartDownloader(WaServerChat plugin) {
        this.plugin = plugin;
        this.binariesDir = new File(plugin.getDataFolder(), "binaries");
        if (!binariesDir.exists()) {
            binariesDir.mkdirs();
        }
    }
    
    /**
     * Detect OS and architecture.
     */
    private String detectPlatform() {
        String os = System.getProperty("os.name").toLowerCase();
        String arch = System.getProperty("os.arch").toLowerCase();
        
        if (os.contains("win")) {
            return "node-" + NODEJS_VERSION + "-win-x64.zip";
        } else if (os.contains("linux")) {
            if (arch.contains("aarch64") || arch.contains("arm64")) {
                return "node-" + NODEJS_VERSION + "-linux-arm64.tar.xz";
            } else {
                return "node-" + NODEJS_VERSION + "-linux-x64.tar.xz";
            }
        } else {
            plugin.getLogger().warning("Unsupported OS: " + os);
            return null;
        }
    }
    
    /**
     * Get Node.js binary path
     */
    public File getNodeBinaryPath() {
        String os = System.getProperty("os.name").toLowerCase();
        if (os.contains("win")) {
            return new File(binariesDir, "node.exe");
        } else {
            return new File(binariesDir, "node");
        }
    }
    
    /**
     * Download and extract Node.js binary.
     */
    public boolean downloadAndExtract() {
        String platform = detectPlatform();
        if (platform == null) {
            plugin.getLogger().severe("Cannot detect platform!");
            return false;
        }
        
        String downloadUrl = NODEJS_BASE_URL + platform;
        File downloadFile = new File(binariesDir, platform);
        
        plugin.getLogger().info("Downloading Node.js from: " + downloadUrl);
        plugin.getLogger().info("Platform: " + platform);
        
        // Download
        if (!download(downloadUrl, downloadFile)) {
            return false;
        }
        
        // Extract
        plugin.getLogger().info("Extracting Node.js binary...");
        if (platform.endsWith(".zip")) {
            if (!extractZip(downloadFile)) {
                return false;
            }
        } else if (platform.endsWith(".tar.xz")) {
            if (!extractTarXz(downloadFile)) {
                return false;
            }
        }
        
        // Delete archive
        downloadFile.delete();
        
        // Make executable on Linux
        File nodeBinary = getNodeBinaryPath();
        if (!System.getProperty("os.name").toLowerCase().contains("win")) {
            try {
                nodeBinary.setExecutable(true);
                plugin.getLogger().info("Set executable permission for Node.js binary");
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to set executable permission: " + e.getMessage());
            }
        }
        
        plugin.getLogger().info("Node.js binary ready: " + nodeBinary.getAbsolutePath());
        return true;
    }
    
    /**
     * Download file with progress
     */
    private boolean download(String urlString, File outputFile) {
        try {
            URL url = new URL(urlString);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(plugin.getConfigManager().getDownloadTimeout() * 1000);
            
            int responseCode = conn.getResponseCode();
            if (responseCode != 200) {
                plugin.getLogger().severe("Download failed! HTTP " + responseCode);
                return false;
            }
            
            long fileSize = conn.getContentLengthLong();
            plugin.getLogger().info("File size: " + formatSize(fileSize));
            
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(outputFile)) {
                
                byte[] buffer = new byte[8192];
                long downloaded = 0;
                int bytesRead;
                int lastPercent = 0;
                
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                    downloaded += bytesRead;
                    
                    int percent = (int) ((downloaded * 100) / fileSize);
                    if (percent != lastPercent && percent % 10 == 0) {
                        plugin.getLogger().info("Progress: " + percent + "% (" + formatSize(downloaded) + "/" + formatSize(fileSize) + ")");
                        lastPercent = percent;
                    }
                }
                
                plugin.getLogger().info("Download completed!");
                return true;
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Download error: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Extract ZIP file (Windows).
     */
    private boolean extractZip(File zipFile) {
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                // Look for node.exe in the bin folder
                if (entry.getName().contains("/bin/node.exe") || entry.getName().endsWith("node.exe")) {
                    File outputFile = new File(binariesDir, "node.exe");
                    try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                        byte[] buffer = new byte[8192];
                        int len;
                        while ((len = zis.read(buffer)) > 0) {
                            fos.write(buffer, 0, len);
                        }
                    }
                    plugin.getLogger().info("Extracted: node.exe");
                    zis.closeEntry();
                    return true;
                }
                zis.closeEntry();
            }
            plugin.getLogger().severe("node.exe not found in archive!");
            return false;
        } catch (Exception e) {
            plugin.getLogger().severe("Extract error: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Extract TAR.XZ file (Linux).
     * Note: This is a simplified version. For production, consider using Apache Commons Compress.
     */
    private boolean extractTarXz(File tarXzFile) {
        try {
            // For now, we'll use system tar command
            String os = System.getProperty("os.name").toLowerCase();
            if (!os.contains("linux")) {
                plugin.getLogger().severe("TAR.XZ extraction only supported on Linux!");
                return false;
            }
            
            // Extract with proper path handling for Node.js official structure
            ProcessBuilder pb = new ProcessBuilder(
                "tar", "-xJf", tarXzFile.getAbsolutePath(),
                "-C", binariesDir.getAbsolutePath(),
                "--strip-components=2",
                "--wildcards", "*/bin/node"
            );
            pb.redirectErrorStream(true);
            Process process = pb.start();
            
            // Read output
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    plugin.getLogger().info(line);
                }
            }
            
            int exitCode = process.waitFor();
            if (exitCode == 0) {
                plugin.getLogger().info("Extracted: node");
                return true;
            } else {
                plugin.getLogger().severe("Extraction failed with exit code: " + exitCode);
                return false;
            }
        } catch (Exception e) {
            plugin.getLogger().severe("Extract error: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }
    
    /**
     * Format file size
     */
    private String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        int exp = (int) (Math.log(bytes) / Math.log(1024));
        char pre = "KMGTPE".charAt(exp - 1);
        return String.format("%.1f %sB", bytes / Math.pow(1024, exp), pre);
    }
}
