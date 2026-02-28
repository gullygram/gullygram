import { useState, useCallback, useRef } from 'react';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { useAuthStore } from '../store/authStore';

// Define the shape of our callback handlers
type MessageHandler = (message: any) => void;

interface SubscriptionRegistry {
    [destination: string]: {
        handler: MessageHandler;
        subscription?: StompSubscription;
    };
}

export const useWebSocket = () => {
    const { token, userId } = useAuthStore();
    const [isConnected, setIsConnected] = useState(false);

    // Use a ref to keep the STOMP Client instance persistent across re-renders
    const clientRef = useRef<Client | null>(null);

    // Keep track of active subscriptions so we can re-subscribe if the connection drops
    const subscriptionsRef = useRef<SubscriptionRegistry>({});

    const connect = useCallback(() => {
        if (!token || !userId) return;
        if (clientRef.current?.active) return; // Prevent duplicate connections

        const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';
        // Convert REST API URL to WebSocket URL (Strip /api and add /ws)
        const wsUrl = API_URL.replace('/api', '') + '/ws';

        const client = new Client();

        // Provide headers for the JwtChannelInterceptor on the backend to authenticate
        client.connectHeaders = {
            Authorization: `Bearer ${token}`
        };

        // SockJS fallback for compatibility
        client.webSocketFactory = () => new SockJS(wsUrl);

        // Heartbeat settings to keep the connection alive
        client.heartbeatIncoming = 10000;
        client.heartbeatOutgoing = 10000;

        // Reconnect strategy (Exponential Backoff by default in Client)
        client.reconnectDelay = 5000;

        client.onConnect = () => {
            console.log('[WebSocket] Connected securely');
            setIsConnected(true);

            // Re-establish any subscriptions that were requested before the connection finished
            Object.entries(subscriptionsRef.current).forEach(([destination, data]) => {
                if (!data.subscription) {
                    const sub = client.subscribe(destination, (msg: IMessage) => {
                        if (msg.body) {
                            data.handler(JSON.parse(msg.body));
                        }
                    });
                    subscriptionsRef.current[destination].subscription = sub;
                }
            });
        };

        client.onDisconnect = () => {
            console.log('[WebSocket] Disconnected');
            setIsConnected(false);
        };

        client.onStompError = (frame) => {
            console.error('[WebSocket] STOMP Error:', frame.headers['message']);
            console.error('[WebSocket] Details:', frame.body);
        };

        client.onWebSocketError = (event) => {
            console.error('[WebSocket] Native Error:', event);
        };

        client.activate();
        clientRef.current = client;

    }, [token, userId]);

    const disconnect = useCallback(() => {
        if (clientRef.current?.active) {
            clientRef.current.deactivate();
            clientRef.current = null;
            setIsConnected(false);

            // Clear all active subscription references
            Object.keys(subscriptionsRef.current).forEach(key => {
                subscriptionsRef.current[key].subscription = undefined;
            });
        }
    }, []);

    /**
     * Safe Subscription Method:
     * Will instantly subscribe if connected, or queue the subscription for when the connection succeeds.
     */
    const subscribe = useCallback((destination: string, handler: MessageHandler) => {

        // Register the intent to subscribe
        subscriptionsRef.current[destination] = { handler };

        // If already connected, physically subscribe immediately
        if (clientRef.current?.active) {
            const sub = clientRef.current.subscribe(destination, (msg: IMessage) => {
                if (msg.body) {
                    handler(JSON.parse(msg.body));
                }
            });
            subscriptionsRef.current[destination].subscription = sub;
        }

        // Return an unsubscribe cleanup function
        return () => {
            const currentSub = subscriptionsRef.current[destination];
            if (currentSub?.subscription) {
                currentSub.subscription.unsubscribe();
            }
            delete subscriptionsRef.current[destination];
        };
    }, []);

    /**
     * Safe Send Method:
     * Only attempts to send if the STOMP client is fully active.
     */
    const sendMessage = useCallback((destination: string, body: any) => {
        if (clientRef.current?.active) {
            clientRef.current.publish({
                destination,
                body: JSON.stringify(body)
            });
            return true;
        }
        console.warn('[WebSocket] Cannot send message - disconnected');
        return false;
    }, []);

    return {
        isConnected,
        connect,
        disconnect,
        subscribe,
        sendMessage
    };
};
