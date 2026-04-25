/**
 * WhatsApp Client using Baileys
 */

import makeWASocket, { DisconnectReason, useMultiFileAuthState, fetchLatestBaileysVersion } from '@whiskeysockets/baileys';
import qrcode from 'qrcode-terminal';
import pino from 'pino';
import { EventEmitter } from 'events';
import config from './config.js';
import fs from 'fs';

class WhatsAppClient extends EventEmitter {
    constructor() {
        super();
        this.sock = null;
        this.groupJid = null;
        this.groupName = null;
        this.groupParticipants = 0;
        this.reconnectAttempts = 0;
        this.qrShown = false;
        
        // Load saved group selection
        this.loadGroupSelection();
    }
    
    /**
     * Load saved group selection from file
     */
    loadGroupSelection() {
        try {
            if (fs.existsSync(config.groupSelectionFile)) {
                const data = fs.readFileSync(config.groupSelectionFile, 'utf8');
                const saved = JSON.parse(data);
                this.groupJid = saved.groupJid;
                this.groupName = saved.groupName || null;
                this.groupParticipants = saved.groupParticipants || 0;
                console.log('[WhatsApp] Loaded saved group selection:', this.groupJid);
            }
        } catch (error) {
            console.error('[WhatsApp] Failed to load group selection:', error.message);
        }
    }
    
    /**
     * Save group selection to file
     */
    saveGroupSelection() {
        try {
            // Create session directory if not exists
            if (!fs.existsSync(config.sessionDir)) {
                fs.mkdirSync(config.sessionDir, { recursive: true });
            }
            
            const data = JSON.stringify({
                groupJid: this.groupJid,
                groupName: this.groupName,
                groupParticipants: this.groupParticipants,
                savedAt: new Date().toISOString()
            }, null, 2);
            
            fs.writeFileSync(config.groupSelectionFile, data, 'utf8');
            console.log('[WhatsApp] Saved group selection:', this.groupJid);
        } catch (error) {
            console.error('[WhatsApp] Failed to save group selection:', error.message);
        }
    }

    async initialize() {
        try {
            // Create session directory if not exists
            if (!fs.existsSync(config.sessionDir)) {
                fs.mkdirSync(config.sessionDir, { recursive: true });
            }

            // Load auth state
            const { state, saveCreds } = await useMultiFileAuthState(config.sessionDir);
            
            // Check if we have existing session
            const hasSession = fs.existsSync(`${config.sessionDir}/creds.json`);
            if (hasSession) {
                console.log('[WhatsApp] Found existing session, attempting to restore...');
            }

            // Get latest Baileys version
            const { version } = await fetchLatestBaileysVersion();

            // Create socket
            this.sock = makeWASocket({
                version,
                auth: state,
                printQRInTerminal: false, // We'll handle QR ourselves
                logger: pino({ level: config.debug ? 'debug' : 'silent' }),
                browser: ['WaServerChat', 'Chrome', '1.0.0'],
                connectTimeoutMs: 60000, // 60 seconds timeout
                defaultQueryTimeoutMs: 60000, // 60 seconds for queries
                keepAliveIntervalMs: 30000, // Keep alive every 30 seconds
                retryRequestDelayMs: 5000, // 5 seconds retry delay
            });

            // Save credentials on update
            this.sock.ev.on('creds.update', saveCreds);

            // Handle connection updates
            this.sock.ev.on('connection.update', async (update) => {
                const { connection, lastDisconnect, qr } = update;

                // Show QR code only if:
                // 1. QR is available
                // 2. Not already shown
                // 3. No existing session
                // 4. Not already connected
                if (qr && !this.qrShown && !hasSession && !this.sock?.user) {
                    console.log('\n=================================');
                    console.log('  SCAN QR CODE WITH WHATSAPP');
                    console.log('=================================\n');
                    qrcode.generate(qr, { small: true });
                    console.log('\n=================================\n');
                    this.emit('status', 'qr', 'QR code generated');
                    
                    // Set flag to prevent multiple QR
                    this.qrShown = true;
                }

                // Handle connection status
                if (connection === 'close') {
                    const statusCode = lastDisconnect?.error?.output?.statusCode;
                    const shouldReconnect = statusCode !== DisconnectReason.loggedOut;
                    
                    console.log('[WhatsApp] Connection closed. Status code:', statusCode, 'Reconnect:', shouldReconnect);

                    // Don't reconnect if it's a timeout or connection error during initial setup
                    if (statusCode === 408 || statusCode === DisconnectReason.timedOut) {
                        console.log('[WhatsApp] Connection timeout. Not reconnecting automatically.');
                        this.emit('status', 'timeout', 'Connection timeout. Please try /wa reconnect');
                        return;
                    }

                    if (shouldReconnect) {
                        this.reconnectAttempts++;
                        if (this.reconnectAttempts <= config.maxReconnectAttempts) {
                            console.log(`[WhatsApp] Reconnecting... (${this.reconnectAttempts}/${config.maxReconnectAttempts})`);
                            this.emit('status', 'disconnected', `Reconnecting (${this.reconnectAttempts}/${config.maxReconnectAttempts})`);
                            
                            // Longer delay to prevent rapid reconnection
                            setTimeout(() => {
                                this.initialize();
                            }, config.reconnectDelay * this.reconnectAttempts);
                        } else {
                            console.error('[WhatsApp] Max reconnect attempts reached');
                            this.emit('error', 'Max reconnect attempts reached');
                        }
                    } else {
                        console.log('[WhatsApp] Logged out. Please scan QR code again.');
                        this.emit('status', 'logged_out', 'Please restart and scan QR code');
                    }
                } else if (connection === 'open') {
                    console.log('[WhatsApp] ✓ Connected successfully!');
                    this.reconnectAttempts = 0;
                    this.qrShown = false; // Reset QR flag
                    
                    // Check if group is configured or already selected
                    if (this.groupJid) {
                        console.log('[WhatsApp] Restoring previous group selection:', this.groupJid);
                        this.emit('status', 'connected', 'WhatsApp connected');
                        this.emit('status', 'ready', 'Bridge is ready');
                    } else if (config.groupId) {
                        this.groupJid = config.groupId;
                        console.log('[WhatsApp] Using configured group:', this.groupJid);
                        this.emit('status', 'connected', 'WhatsApp connected');
                        this.emit('status', 'ready', 'Bridge is ready');
                    } else {
                        this.emit('status', 'connected', 'WhatsApp connected');
                        // Don't auto-detect group, wait for manual selection
                        console.log('[WhatsApp] Connected! Use /wa listgroups to see available groups');
                        console.log('[WhatsApp] Then use /wa selectgroup <number> to select a group');
                        this.emit('status', 'waiting_group', 'Waiting for group selection');
                    }
                }
            });

            // Handle incoming messages
            this.sock.ev.on('messages.upsert', async ({ messages, type }) => {
                if (type !== 'notify') return;

                for (const msg of messages) {
                    try {
                        // Debug: Log all messages
                        if (config.debug) {
                            console.log('[WhatsApp] Received message from:', msg.key.remoteJid, 'fromMe:', msg.key.fromMe);
                        }

                        // Ignore if not from group
                        if (!msg.key.remoteJid?.endsWith('@g.us')) {
                            if (config.debug) {
                                console.log('[WhatsApp] Ignoring non-group message');
                            }
                            continue;
                        }

                        // Ignore if from self
                        if (msg.key.fromMe) {
                            if (config.debug) {
                                console.log('[WhatsApp] Ignoring self message');
                            }
                            continue;
                        }

                        // Check if from configured group
                        if (this.groupJid && msg.key.remoteJid !== this.groupJid) {
                            if (config.debug) {
                                console.log('[WhatsApp] Ignoring message from different group');
                            }
                            continue;
                        }

                        // Get sender name
                        const sender = msg.pushName || msg.key.participant?.split('@')[0] || 'Unknown';

                    // Parse message content
                    let text = '';
                    const message = msg.message;

                    if (!message) {
                        if (config.debug) {
                            console.log('[WhatsApp] Message is empty, skipping');
                        }
                        continue;
                    }

                    // Debug: Log message type for troubleshooting
                    const messageKeys = Object.keys(message);
                    console.log('[WhatsApp] Message type received:', messageKeys.join(', '));
                    if (config.debug) {
                        console.log('[WhatsApp] Full message structure:', JSON.stringify(message, null, 2));
                    }

                    // Handle different message types
                    if (message.conversation) {
                        text = message.conversation;
                    } else if (message.extendedTextMessage) {
                        text = message.extendedTextMessage.text || '';
                        
                        // Handle mentions - replace JID with phone number
                        if (message.extendedTextMessage.contextInfo?.mentionedJid) {
                            const mentions = message.extendedTextMessage.contextInfo.mentionedJid;
                            for (const jid of mentions) {
                                const phone = jid.split('@')[0];
                                // Replace @phone with @phone (keep as is for now)
                                // In future, can enhance to get actual names
                                text = text.replace(new RegExp(`@${phone}`, 'g'), `@${phone}`);
                            }
                        }
                    } else if (message.imageMessage) {
                        const caption = message.imageMessage.caption || '';
                        text = caption ? `[Image] ${caption}` : '[Image]';
                    } else if (message.videoMessage) {
                        const caption = message.videoMessage.caption || '';
                        text = caption ? `[Video] ${caption}` : '[Video]';
                    } else if (message.audioMessage) {
                        const ptt = message.audioMessage.ptt; // Push to talk = voice note
                        text = ptt ? '[Voice Note]' : '[Audio]';
                    } else if (message.documentMessage) {
                        const filename = message.documentMessage.fileName || 'document';
                        text = `[Document: ${filename}]`;
                    } else if (message.stickerMessage) {
                        text = '[Sticker]';
                    } else if (message.locationMessage) {
                        text = '[Location]';
                    } else if (message.liveLocationMessage) {
                        text = '[Live Location]';
                    } else if (message.contactMessage) {
                        const contactName = message.contactMessage.displayName || 'Unknown';
                        text = `[Contact: ${contactName}]`;
                    } else if (message.contactsArrayMessage) {
                        text = '[Multiple Contacts]';
                    } else if (message.viewOnceMessage) {
                        // View once message (v1)
                        const viewOnce = message.viewOnceMessage.message;
                        if (viewOnce?.imageMessage) {
                            const caption = viewOnce.imageMessage.caption || '';
                            text = caption ? `[View Once Image] ${caption}` : '[View Once Image]';
                        } else if (viewOnce?.videoMessage) {
                            const caption = viewOnce.videoMessage.caption || '';
                            text = caption ? `[View Once Video] ${caption}` : '[View Once Video]';
                        } else {
                            text = '[View Once Message]';
                        }
                    } else if (message.viewOnceMessageV2) {
                        // View once message (v2)
                        const viewOnceV2 = message.viewOnceMessageV2.message;
                        if (viewOnceV2?.imageMessage) {
                            const caption = viewOnceV2.imageMessage.caption || '';
                            text = caption ? `[View Once Image] ${caption}` : '[View Once Image]';
                        } else if (viewOnceV2?.videoMessage) {
                            const caption = viewOnceV2.videoMessage.caption || '';
                            text = caption ? `[View Once Video] ${caption}` : '[View Once Video]';
                        } else {
                            text = '[View Once Message]';
                        }
                    } else if (message.viewOnceMessageV2Extension) {
                        // View once message (v2 extension)
                        text = '[View Once Message]';
                    } else if (message.pollCreationMessage) {
                        const pollName = message.pollCreationMessage.name || 'Poll';
                        text = `[Poll: ${pollName}]`;
                    } else if (message.reactionMessage) {
                        const emoji = message.reactionMessage.text || '👍';
                        text = `[Reaction: ${emoji}]`;
                    } else {
                        // Unknown message type - log for debugging
                        const messageTypes = Object.keys(message);
                        console.log('[WhatsApp] Unknown message type:', messageTypes.join(', '));
                        
                        // Try to show something useful
                        if (messageTypes.length > 0) {
                            text = `[Unsupported Message Type: ${messageTypes[0]}]`;
                        } else {
                            // Skip completely unknown messages
                            continue;
                        }
                    }

                    if (!text) continue;

                    console.log(`[WA -> MC] ${sender}: ${text}`);
                    this.emit('message', sender, text);
                    } catch (msgError) {
                        console.error('[WhatsApp] Message processing error:', msgError.message);
                        // Continue to next message instead of crashing
                        continue;
                    }
                }
            });

        } catch (error) {
            console.error('[WhatsApp] Initialization error:', error);
            this.emit('error', error.message);
            throw error;
        }
    }

    async autoDetectGroup() {
        try {
            console.log('[WhatsApp] Auto-detecting group...');
            
            // Get all chats
            const chats = await this.sock.groupFetchAllParticipating();
            const groups = Object.values(chats);

            if (groups.length === 0) {
                console.log('[WhatsApp] No groups found. Please join a group first.');
                return;
            }

            // Use the first group (or implement selection logic)
            this.groupJid = groups[0].id;
            console.log(`[WhatsApp] Auto-detected group: ${groups[0].subject} (${this.groupJid})`);
            console.log('[WhatsApp] Tip: Set group-id in config.yml to use a specific group');

        } catch (error) {
            console.error('[WhatsApp] Auto-detect error:', error);
        }
    }

    async listGroups() {
        try {
            if (!this.sock) {
                return { success: false, error: 'WhatsApp not connected' };
            }

            const chats = await this.sock.groupFetchAllParticipating();
            const groups = Object.values(chats);

            if (groups.length === 0) {
                return { success: false, error: 'No groups found' };
            }

            const groupList = groups.map((group, index) => ({
                number: index + 1,
                name: group.subject,
                id: group.id,
                participants: group.participants?.length || 0
            }));

            return { success: true, groups: groupList };

        } catch (error) {
            console.error('[WhatsApp] List groups error:', error);
            return { success: false, error: error.message };
        }
    }

    async selectGroup(groupNumber) {
        try {
            if (!this.sock) {
                return { success: false, error: 'WhatsApp not connected' };
            }

            const chats = await this.sock.groupFetchAllParticipating();
            const groups = Object.values(chats);

            if (groups.length === 0) {
                return { success: false, error: 'No groups found' };
            }

            const index = groupNumber - 1;
            if (index < 0 || index >= groups.length) {
                return { success: false, error: `Invalid group number. Please choose 1-${groups.length}` };
            }

            const selectedGroup = groups[index];
            this.groupJid = selectedGroup.id;
            this.groupName = selectedGroup.subject;
            this.groupParticipants = selectedGroup.participants?.length || 0;
            
            // Save group selection to file
            this.saveGroupSelection();

            console.log(`[WhatsApp] Selected group: ${selectedGroup.subject} (${this.groupJid})`);
            this.emit('status', 'ready', 'Bridge is ready');

            // Send notification to WhatsApp group
            try {
                await this.sock.sendMessage(this.groupJid, { 
                    text: '✅ *WaServerChat Connected*\n\nMinecraft server is now connected to this group!\nChat sync is active. 🎮' 
                });
            } catch (err) {
                console.error('[WhatsApp] Failed to send group notification:', err);
            }

            return { 
                success: true, 
                group: {
                    name: selectedGroup.subject,
                    id: this.groupJid,
                    participants: selectedGroup.participants?.length || 0
                }
            };

        } catch (error) {
            console.error('[WhatsApp] Select group error:', error);
            return { success: false, error: error.message };
        }
    }

    async sendMessage(text) {
        if (!this.sock) {
            console.error('[WhatsApp] Socket not initialized');
            return false;
        }

        if (!this.groupJid) {
            console.error('[WhatsApp] Group not configured');
            return false;
        }

        try {
            await this.sock.sendMessage(this.groupJid, { text });
            
            if (config.debug) {
                console.log(`[MC -> WA] ${text}`);
            }
            
            return true;
        } catch (error) {
            console.error('[WhatsApp] Send error:', error);
            this.emit('error', `Failed to send message: ${error.message}`);
            return false;
        }
    }

    async logout() {
        try {
            // Send notification to group before logout
            if (this.groupJid && this.sock) {
                try {
                    await this.sock.sendMessage(this.groupJid, { 
                        text: '⚠️ *WaServerChat Disconnected*\n\nMinecraft server has been disconnected from this group.\nChat sync is now inactive.' 
                    });
                } catch (err) {
                    console.error('[WhatsApp] Failed to send logout notification:', err);
                }
            }

            // Try to logout if connected
            if (this.sock) {
                try {
                    await this.sock.logout();
                } catch (err) {
                    console.log('[WhatsApp] Logout error (connection already closed):', err.message);
                }
            }
            
            this.sock = null;
            this.groupJid = null;
            this.groupName = null;
            this.groupParticipants = 0;
            
            // Delete session folder to force fresh login
            try {
                if (fs.existsSync(config.sessionDir)) {
                    console.log('[WhatsApp] Deleting session folder...');
                    fs.rmSync(config.sessionDir, { recursive: true, force: true });
                    console.log('[WhatsApp] Session folder deleted');
                }
            } catch (err) {
                console.error('[WhatsApp] Failed to delete session folder:', err);
            }
            
            console.log('[WhatsApp] Logged out successfully');
            this.emit('status', 'logged_out', 'Logged out successfully');
            
            return { success: true, message: 'Logged out successfully. Session cleared.' };

        } catch (error) {
            console.error('[WhatsApp] Logout error:', error);
            
            // Force cleanup even if error
            this.sock = null;
            this.groupJid = null;
            this.groupName = null;
            this.groupParticipants = 0;
            
            // Try to delete session anyway
            try {
                if (fs.existsSync(config.sessionDir)) {
                    fs.rmSync(config.sessionDir, { recursive: true, force: true });
                }
            } catch (err) {
                // Ignore error
            }
            
            return { success: true, message: 'Logged out (forced cleanup). Session cleared.' };
        }
    }

    async requestQR() {
        try {
            // Check if actually connected (not just sock exists)
            if (this.sock && this.sock.user) {
                return { 
                    success: false, 
                    error: 'Already connected. Use /wa logout first to scan new QR code',
                    connected: true
                };
            }

            // If sock exists but not connected, clean up first
            if (this.sock) {
                console.log('[WhatsApp] Cleaning up old connection...');
                try {
                    await this.sock.logout();
                } catch (err) {
                    // Ignore logout errors
                }
                this.sock = null;
                this.groupJid = null;
                this.groupName = null;
                this.groupParticipants = 0;
            }

            // Delete old session to force new QR
            try {
                if (fs.existsSync(config.sessionDir)) {
                    console.log('[WhatsApp] Clearing old session...');
                    fs.rmSync(config.sessionDir, { recursive: true, force: true });
                }
            } catch (err) {
                console.error('[WhatsApp] Failed to clear session:', err);
            }

            // Reset reconnect attempts and QR flag
            this.reconnectAttempts = 0;
            this.qrShown = false;

            // Initialize to get new QR
            console.log('[WhatsApp] Requesting new QR code...');
            await this.initialize();
            
            return { 
                success: true, 
                message: 'QR code will appear in console. Please scan with WhatsApp.' 
            };

        } catch (error) {
            console.error('[WhatsApp] Request QR error:', error);
            return { success: false, error: error.message };
        }
    }

    async getConnectionStatus() {
        if (!this.sock) {
            return { 
                connected: false, 
                status: 'disconnected',
                phone: null,
                groupSelected: false,
                groupName: null,
                groupId: null,
                groupParticipants: 0
            };
        }

        if (this.sock.user) {
            const phone = this.sock.user.id.split(':')[0];
            
            // Use cached group info if available
            let groupName = this.groupName;
            let groupParticipants = this.groupParticipants;
            
            // Try to refresh group info if we have groupJid but no cached name
            if (this.groupJid && !groupName) {
                try {
                    console.log('[WhatsApp] Fetching group info for:', this.groupJid);
                    const chats = await this.sock.groupFetchAllParticipating();
                    const group = Object.values(chats).find(g => g.id === this.groupJid);
                    if (group) {
                        groupName = group.subject;
                        groupParticipants = group.participants?.length || 0;
                        // Update cache
                        this.groupName = groupName;
                        this.groupParticipants = groupParticipants;
                        console.log('[WhatsApp] Updated group info:', groupName, groupParticipants);
                    } else {
                        console.log('[WhatsApp] Group not found in chats');
                    }
                } catch (error) {
                    console.error('[WhatsApp] Failed to fetch group info:', error.message);
                }
            }
            
            return { 
                connected: true, 
                status: 'connected',
                phone: phone,
                groupSelected: !!this.groupJid,
                groupName: groupName,
                groupId: this.groupJid,
                groupParticipants: groupParticipants
            };
        }

        return { 
            connected: false, 
            status: 'connecting',
            phone: null,
            groupSelected: false,
            groupName: null,
            groupId: null,
            groupParticipants: 0
        };
    }

    async sendServerNotification(type, players = []) {
        if (!this.sock || !this.groupJid) {
            console.log('[WhatsApp] Cannot send notification: not ready');
            return false;
        }

        try {
            let message = '';
            
            if (type === 'start') {
                message = '🟢 *Server Started*\n\nMinecraft server is now online!\nPlayers can join now. 🎮';
            } else if (type === 'stop') {
                message = '🔴 *Server Stopped*\n\nMinecraft server is shutting down.';
                
                if (players.length > 0) {
                    message += '\n\n👋 *Players left:*\n';
                    players.forEach(player => {
                        message += `• ${player}\n`;
                    });
                }
                
                message += '\nServer is now offline.';
            }

            await this.sock.sendMessage(this.groupJid, { text: message });
            console.log(`[WhatsApp] Sent ${type} notification`);
            return true;
        } catch (error) {
            console.error('[WhatsApp] Send notification error:', error);
            return false;
        }
    }

    async sendAdvancement(player, advancement) {
        if (!this.sock || !this.groupJid) {
            return false;
        }

        try {
            const message = `🏆 *${player}* has made the advancement *${advancement}*`;
            await this.sock.sendMessage(this.groupJid, { text: message });
            
            if (config.debug) {
                console.log(`[WhatsApp] Sent advancement: ${player} - ${advancement}`);
            }
            
            return true;
        } catch (error) {
            console.error('[WhatsApp] Send advancement error:', error);
            return false;
        }
    }

    async disconnect() {
        if (this.sock) {
            await this.sock.logout();
            this.sock = null;
            console.log('[WhatsApp] Disconnected');
        }
    }

    async reconnect() {
        try {
            console.log('[WhatsApp] Manual reconnect requested...');
            
            // Clean up existing connection
            if (this.sock) {
                try {
                    await this.sock.logout();
                } catch (err) {
                    // Ignore errors
                }
                this.sock = null;
            }

            // Reset reconnect counter
            this.reconnectAttempts = 0;
            this.qrShown = false;

            // Reinitialize
            await this.initialize();
            
            return { success: true, message: 'Reconnecting to WhatsApp...' };
        } catch (error) {
            console.error('[WhatsApp] Reconnect error:', error);
            return { success: false, error: error.message };
        }
    }
}

export default WhatsAppClient;
