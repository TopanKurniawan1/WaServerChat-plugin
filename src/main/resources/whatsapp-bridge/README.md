# WhatsApp Bridge - Node.js Setup

This directory contains the Node.js bridge for WaServerChat.

## Installation

Before building the plugin, you need to install Node.js dependencies:

```bash
cd src/main/resources/whatsapp-bridge
npm install
```

This will install:
- `@whiskeysockets/baileys` - WhatsApp client library
- `qrcode-terminal` - QR code display in terminal
- `pino` - Logging library

## Files

- `index.js` - Main entry point
- `wa-client.js` - WhatsApp client logic
- `socket-server.js` - TCP socket server for Java communication
- `config.js` - Configuration
- `package.json` - Node.js dependencies

## Running Standalone (for testing)

```bash
# Set environment variables
export SOCKET_PORT=25566
export GROUP_ID=""
export DEBUG=true

# Run
node index.js
```

## Notes

- The plugin will copy these files to `plugins/WaServerChat/whatsapp-bridge/` on first run
- Session data is stored in `session/` directory
- Don't commit `node_modules/` or `session/` to git
