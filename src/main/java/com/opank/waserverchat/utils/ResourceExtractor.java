package com.opank.waserverchat.utils;

import com.opank.waserverchat.WaServerChat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;

/**
 * Utility untuk extract resources dari JAR ke filesystem.
 */
public class ResourceExtractor {
  private final WaServerChat plugin;
  private final File bridgeDir;

  public ResourceExtractor(WaServerChat plugin) {
    this.plugin = plugin;
    this.bridgeDir = new File(plugin.getDataFolder(), "whatsapp-bridge");
  }

  /**
   * Extract semua file JavaScript dari JAR ke folder whatsapp-bridge.
   */
  public boolean extractBridgeFiles() {
    try {
      // Create directory if not exists
      if (!bridgeDir.exists()) {
        bridgeDir.mkdirs();
      }

      // List of files to extract
      String[] files = {
          "whatsapp-bridge/package.json",
          "whatsapp-bridge/index.js",
          "whatsapp-bridge/config.js",
          "whatsapp-bridge/wa-client.js",
          "whatsapp-bridge/socket-server.js",
          "whatsapp-bridge/README.md",
          "whatsapp-bridge/.gitignore"
      };

      // Files that should NOT be overwritten if they exist
      String[] preserveFiles = {
          "package.json"  // Preserve package.json to avoid npm install issues
      };

      plugin.getLogger().info("Extracting WhatsApp bridge files...");

      for (String file : files) {
        String fileName = file.substring(file.lastIndexOf('/') + 1);
        File outputFile = new File(bridgeDir, fileName);

        // Check if this file should be preserved
        boolean shouldPreserve = false;
        for (String preserve : preserveFiles) {
          if (fileName.equals(preserve)) {
            shouldPreserve = true;
            break;
          }
        }

        // Skip if file should be preserved and already exists
        if (shouldPreserve && outputFile.exists()) {
          plugin.getLogger().info("  " + fileName + " already exists, preserving");
          continue;
        }

        // For JS files, always overwrite to ensure updates
        if (outputFile.exists() && (fileName.endsWith(".js") || fileName.endsWith(".md") || fileName.equals(".gitignore"))) {
          plugin.getLogger().info("  " + fileName + " updating...");
        }

        // Extract file from JAR
        try (InputStream in = plugin.getResource(file)) {
          if (in == null) {
            plugin.getLogger().warning("  " + fileName + " not found in JAR");
            continue;
          }

          try (OutputStream out = new FileOutputStream(outputFile)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = in.read(buffer)) != -1) {
              out.write(buffer, 0, bytesRead);
            }
          }

          if (outputFile.exists() && (fileName.endsWith(".js") || fileName.endsWith(".md") || fileName.equals(".gitignore"))) {
            plugin.getLogger().info("  Updated: " + fileName);
          } else {
            plugin.getLogger().info("  Extracted: " + fileName);
          }
        }
      }

      plugin.getLogger().info("Bridge files extracted successfully!");
      return true;

    } catch (Exception e) {
      plugin.getLogger().severe("Failed to extract bridge files: " + e.getMessage());
      e.printStackTrace();
      return false;
    }
  }

  /**
   * Install npm dependencies.
   */
  public boolean installDependencies(File nodeBinary) {
    try {
      File packageJson = new File(bridgeDir, "package.json");
      File nodeModules = new File(bridgeDir, "node_modules");

      // Check if package.json exists
      if (!packageJson.exists()) {
        plugin.getLogger().severe("package.json not found!");
        return false;
      }

      // Skip if node_modules already exists
      if (nodeModules.exists() && nodeModules.isDirectory()) {
        plugin.getLogger().info("node_modules already exists, skipping npm install");
        return true;
      }

      plugin.getLogger().info("Installing npm dependencies...");
      plugin.getLogger().info("This may take a few minutes on first run...");

      // Get npm path (should be in same directory as node)
      File npmBinary;
      String os = System.getProperty("os.name").toLowerCase();
      if (os.contains("win")) {
        // On Windows, npm is usually npm.cmd in the same directory
        npmBinary = new File(nodeBinary.getParentFile(), "npm.cmd");
        if (!npmBinary.exists()) {
          npmBinary = new File(nodeBinary.getParentFile(), "npm");
        }
      } else {
        // On Linux, npm is in the same directory as node
        npmBinary = new File(nodeBinary.getParentFile(), "npm");
      }

      // If npm not found, try using node with npm module
      ProcessBuilder pb;
      if (npmBinary.exists()) {
        pb = new ProcessBuilder(
            npmBinary.getAbsolutePath(),
            "install",
            "--production",
            "--no-audit",
            "--no-fund"
        );
      } else {
        // Fallback: use npx or download npm
        plugin.getLogger().warning("npm not found, trying alternative method...");
        pb = new ProcessBuilder(
            nodeBinary.getAbsolutePath(),
            "-e",
            "require('child_process').execSync('npm install --production', {stdio: 'inherit'})"
        );
      }

      pb.directory(bridgeDir);
      pb.redirectErrorStream(true);

      Process process = pb.start();

      // Read output
      try (java.io.BufferedReader reader = new java.io.BufferedReader(
          new java.io.InputStreamReader(process.getInputStream()))) {
        String line;
        while ((line = reader.readLine()) != null) {
          plugin.getLogger().info("[npm] " + line);
        }
      }

      int exitCode = process.waitFor();

      if (exitCode == 0) {
        plugin.getLogger().info("npm dependencies installed successfully!");
        return true;
      } else {
        plugin.getLogger().severe("npm install failed with exit code: " + exitCode);
        return false;
      }

    } catch (Exception e) {
      plugin.getLogger().severe("Failed to install dependencies: " + e.getMessage());
      e.printStackTrace();
      return false;
    }
  }

  /**
   * Check if bridge files are ready.
   */
  public boolean isBridgeReady() {
    File indexJs = new File(bridgeDir, "index.js");
    File packageJson = new File(bridgeDir, "package.json");
    File nodeModules = new File(bridgeDir, "node_modules");

    return indexJs.exists() && packageJson.exists() && nodeModules.exists();
  }
}
