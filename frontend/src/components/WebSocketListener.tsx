import React, { useEffect } from 'react';
import { useAuthStore } from '../store/authStore';
import { useWebSocket } from '../hooks/useWebSocket';
import { useMessageStore } from '../store/messageStore';

export const WebSocketListener: React.FC = () => {
    const { isAuthenticated, userId } = useAuthStore();
    const { connect, disconnect, subscribe, isConnected } = useWebSocket();
    const { receiveNewMessage } = useMessageStore();

    useEffect(() => {
        if (isAuthenticated) {
            connect();
        } else {
            disconnect();
        }

        return () => {
            disconnect();
        };
    }, [isAuthenticated, connect, disconnect]);

    // Setup global subscriptions once connected
    useEffect(() => {
        let unsubscribeMessages: (() => void) | undefined;

        if (isAuthenticated && isConnected) {
            unsubscribeMessages = subscribe('/user/queue/messages', (message) => {
                // Compute isMine client-side so both sender and recipient get
                // the correct bubble direction regardless of what the backend sends
                receiveNewMessage({
                    ...message,
                    isMine: message.senderId === userId,
                });
            });
        }

        return () => {
            if (unsubscribeMessages) unsubscribeMessages();
        };
    }, [isAuthenticated, isConnected, subscribe, receiveNewMessage, userId]);

    return null;
};
