/**
 * WaServerChat Bridge - Main Entry Point
 * Plugin WA buatan opank with vibe code
 */

import WhatsAppClient from './wa-client.js';
import SocketServer from './socket-server.js';
import config from './config.js';

console.log('=================================');
console.log('  WaServerChat Bridge v1.0.0');
console.log('  Plugin WA buatan opank');
console.log('  with vibe code 😎');
console.log('=================================');
console.log('');

// Initialize WhatsApp client
const waClient = new WhatsAppClient();

// Initialize socket server
const socketServer = new SocketServer(config.socketPort);

// Connect WhatsApp client to socket server
waClient.on('message', (sender, message) => {
    socketServer.sendToMinecraft('whatsapp_message', {
        sender: sender,
        message: message
    });
});

waClient.on('status', (status, info) => {
    console.log(`[Status] ${status}: ${info || ''}`);
    socketServer.sendToMinecraft('status', {
        status: status,
        info: info || ''
    });
});

waClient.on('error', (error) => {
    console.error(`[Error] ${error}`);
    socketServer.sendToMinecraft('error', {
        error: error
    });
});

// Connect socket server to WhatsApp client
socketServer.on('minecraft_message', (message) => {
    waClient.sendMessage(message);
});

socketServer.on('list_groups', async () => {
    const result = await waClient.listGroups();
    socketServer.sendToMinecraft('groups_list', result);
});

socketServer.on('select_group', async (groupNumber) => {
    const result = await waClient.selectGroup(groupNumber);
    socketServer.sendToMinecraft('group_selected', result);
});

socketServer.on('logout', async () => {
    const result = await waClient.logout();
    socketServer.sendToMinecraft('logout_result', result);
});

socketServer.on('request_qr', async () => {
    const result = await waClient.requestQR();
    socketServer.sendToMinecraft('qr_result', result);
});

socketServer.on('get_status', async () => {
    const status = await waClient.getConnectionStatus();
    socketServer.sendToMinecraft('connection_status', status);
});

socketServer.on('reconnect', async () => {
    const result = await waClient.reconnect();
    socketServer.sendToMinecraft('reconnect_result', result);
});

socketServer.on('server_notification', async (type, players) => {
    await waClient.sendServerNotification(type, players);
});

socketServer.on('advancement', async (player, advancement) => {
    await waClient.sendAdvancement(player, advancement);
});

// Start everything
async function start() {
    try {
        // Start socket server
        await socketServer.start();
        console.log(`[Socket] Server started on port ${config.socketPort}`);
        
        // Initialize WhatsApp
        await waClient.initialize();
        console.log('[WhatsApp] Client initialized');
        
    } catch (error) {
        console.error('[Fatal] Failed to start bridge:', error);
        process.exit(1);
    }
}

// Handle shutdown
process.on('SIGINT', async () => {
    console.log('\n[Shutdown] Stopping bridge...');
    await waClient.disconnect();
    socketServer.stop();
    process.exit(0);
});

process.on('SIGTERM', async () => {
    console.log('\n[Shutdown] Stopping bridge...');
    await waClient.disconnect();
    socketServer.stop();
    process.exit(0);
});

// Start the bridge
start();
