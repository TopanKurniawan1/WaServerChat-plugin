/**
 * Socket Server for Java <-> Node.js communication
 */

import net from 'net';
import { EventEmitter } from 'events';

class SocketServer extends EventEmitter {
    constructor(port) {
        super();
        this.port = port;
        this.server = null;
        this.client = null;
    }

    start() {
        return new Promise((resolve, reject) => {
            this.server = net.createServer((socket) => {
                console.log('[Socket] Client connected');
                this.client = socket;

                // Handle incoming data
                socket.on('data', (data) => {
                    try {
                        const lines = data.toString().split('\n');
                        
                        for (const line of lines) {
                            if (!line.trim()) continue;
                            
                            const json = JSON.parse(line);
                            
                            if (json.type === 'minecraft_message') {
                                this.emit('minecraft_message', json.message);
                            } else if (json.type === 'list_groups') {
                                this.emit('list_groups');
                            } else if (json.type === 'select_group') {
                                this.emit('select_group', json.groupNumber);
                            } else if (json.type === 'logout') {
                                this.emit('logout');
                            } else if (json.type === 'request_qr') {
                                this.emit('request_qr');
                            } else if (json.type === 'get_status') {
                                this.emit('get_status');
                            } else if (json.type === 'reconnect') {
                                this.emit('reconnect');
                            } else if (json.type === 'server_notification') {
                                this.emit('server_notification', json.notificationType, json.players || []);
                            } else if (json.type === 'advancement') {
                                this.emit('advancement', json.player, json.advancement);
                            }
                        }
                    } catch (error) {
                        console.error('[Socket] Parse error:', error);
                    }
                });

                // Handle disconnect
                socket.on('end', () => {
                    console.log('[Socket] Client disconnected');
                    this.client = null;
                });

                socket.on('error', (error) => {
                    console.error('[Socket] Error:', error);
                    this.client = null;
                });
            });

            this.server.on('error', (error) => {
                console.error('[Socket] Server error:', error);
                reject(error);
            });

            this.server.listen(this.port, '127.0.0.1', () => {
                console.log(`[Socket] Listening on 127.0.0.1:${this.port}`);
                resolve();
            });
        });
    }

    sendToMinecraft(type, data) {
        if (!this.client) {
            return false;
        }

        try {
            const json = JSON.stringify({
                type: type,
                ...data
            });

            this.client.write(json + '\n');
            return true;
        } catch (error) {
            console.error('[Socket] Send error:', error);
            return false;
        }
    }

    stop() {
        if (this.client) {
            this.client.end();
            this.client = null;
        }

        if (this.server) {
            this.server.close();
            this.server = null;
            console.log('[Socket] Server stopped');
        }
    }
}

export default SocketServer;
