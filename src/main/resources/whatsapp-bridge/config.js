/**
 * Configuration for WhatsApp Bridge
 */

export default {
    // Socket server port
    socketPort: parseInt(process.env.SOCKET_PORT || '25566'),
    
    // WhatsApp group ID (auto-detect if empty)
    groupId: process.env.GROUP_ID || '',
    
    // Debug mode
    debug: process.env.DEBUG === 'true',
    
    // Session directory
    sessionDir: './session',
    
    // Group selection file
    groupSelectionFile: './session/selected-group.json',
    
    // Reconnect settings
    maxReconnectAttempts: 5,
    reconnectDelay: 5000, // 5 seconds
};
