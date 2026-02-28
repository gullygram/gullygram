import React, { useEffect } from 'react';
import { useAuthStore } from '../store/authStore';
import { useWebSocket } from '../hooks/useWebSocket';
import { useMessageStore } from '../store/messageStore';

export const WebSocketListener: React.FC = () => {
    const { isAuthenticated } = useAuthStore();
    const { connect, disconnect, subscribe, isConnected } = useWebSocket();
    const { receiveNewMessage } = useMessageStore();

    useEffect(() => {
        if (isAuthenticated) {
            connect();
        } else {
            disconnect();
        }

        // Cleanup on unmount or when auth status changes
        return () => {
            disconnect();
        };
    }, [isAuthenticated, connect, disconnect]);

    // Setup global subscriptions once connected
    useEffect(() => {
        let unsubscribeMessages: (() => void) | undefined;

        if (isAuthenticated && isConnected) {
            // Subscribe to the personal STOMP queue for incoming messages
            // The backend ChatController routes messages to "/user/{userId}/queue/messages"
            unsubscribeMessages = subscribe('/user/queue/messages', (message) => {
                receiveNewMessage(message);
            });
        }

        return () => {
            if (unsubscribeMessages) unsubscribeMessages();
        };
    }, [isAuthenticated, isConnected, subscribe, receiveNewMessage]);

    // This component renders nothing; it just handles global WebSocket side-effects
    return null;
};
