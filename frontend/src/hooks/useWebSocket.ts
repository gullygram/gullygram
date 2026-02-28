import { useState, useCallback, useEffect } from 'react';
import { Client, IMessage, StompSubscription } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import { useAuthStore } from '../store/authStore';

type MessageHandler = (message: any) => void;

interface SubscriptionRegistry {
    [destination: string]: {
        handler: MessageHandler;
        subscription?: StompSubscription;
    };
}

// ── Module-level singleton ──────────────────────────────────────────────────
// All calls to useWebSocket() share ONE STOMP client so that WebSocketListener
// (which calls connect/subscribe) and Chat (which calls sendMessage) operate on
// the same underlying connection instead of each creating an isolated ref.
const sharedClientRef: { current: Client | null } = { current: null };
const sharedSubscriptionsRef: { current: SubscriptionRegistry } = { current: {} };
const connectedListeners = new Set<(v: boolean) => void>();
let sharedIsConnected = false;

function broadcastConnected(v: boolean) {
    sharedIsConnected = v;
    connectedListeners.forEach(fn => fn(v));
}
// ───────────────────────────────────────────────────────────────────────────

export const useWebSocket = () => {
    const { token, userId } = useAuthStore();
    // Initialise from the shared flag so instances created after connect() return true
    const [isConnected, setIsConnected] = useState(sharedIsConnected);

    // Keep this instance in sync with the global connection state
    useEffect(() => {
        const listener = (v: boolean) => setIsConnected(v);
        connectedListeners.add(listener);
        return () => { connectedListeners.delete(listener); };
    }, []);

    const connect = useCallback(() => {
        if (!token || !userId) return;
        if (sharedClientRef.current?.active) return; // already connected

        const API_URL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api';
        const wsUrl = API_URL.replace('/api', '') + '/ws';

        const client = new Client();
        client.connectHeaders = { Authorization: `Bearer ${token}` };
        client.webSocketFactory = () => new SockJS(wsUrl);
        client.heartbeatIncoming = 10000;
        client.heartbeatOutgoing = 10000;
        client.reconnectDelay = 5000;

        client.onConnect = () => {
            console.log('[WebSocket] Connected securely');
            broadcastConnected(true);

            // Re-establish any subscriptions that were registered before connect
            Object.entries(sharedSubscriptionsRef.current).forEach(([destination, data]) => {
                if (!data.subscription) {
                    const sub = client.subscribe(destination, (msg: IMessage) => {
                        if (msg.body) data.handler(JSON.parse(msg.body));
                    });
                    sharedSubscriptionsRef.current[destination].subscription = sub;
                }
            });
        };

        client.onDisconnect = () => {
            console.log('[WebSocket] Disconnected');
            broadcastConnected(false);
            // Clear stale subscription handles so they re-subscribe on reconnect
            Object.keys(sharedSubscriptionsRef.current).forEach(key => {
                sharedSubscriptionsRef.current[key].subscription = undefined;
            });
        };

        client.onStompError = (frame) => {
            console.error('[WebSocket] STOMP Error:', frame.headers['message']);
            console.error('[WebSocket] Details:', frame.body);
        };

        client.onWebSocketError = (event) => {
            console.error('[WebSocket] Native Error:', event);
        };

        client.activate();
        sharedClientRef.current = client;
    }, [token, userId]);

    const disconnect = useCallback(() => {
        if (sharedClientRef.current?.active) {
            sharedClientRef.current.deactivate();
            sharedClientRef.current = null;
            broadcastConnected(false);
            Object.keys(sharedSubscriptionsRef.current).forEach(key => {
                sharedSubscriptionsRef.current[key].subscription = undefined;
            });
        }
    }, []);

    const subscribe = useCallback((destination: string, handler: MessageHandler) => {
        sharedSubscriptionsRef.current[destination] = { handler };

        if (sharedClientRef.current?.active) {
            const sub = sharedClientRef.current.subscribe(destination, (msg: IMessage) => {
                if (msg.body) handler(JSON.parse(msg.body));
            });
            sharedSubscriptionsRef.current[destination].subscription = sub;
        }

        return () => {
            const currentSub = sharedSubscriptionsRef.current[destination];
            if (currentSub?.subscription) currentSub.subscription.unsubscribe();
            delete sharedSubscriptionsRef.current[destination];
        };
    }, []);

    const sendMessage = useCallback((destination: string, body: any) => {
        if (sharedClientRef.current?.active) {
            sharedClientRef.current.publish({
                destination,
                body: JSON.stringify(body)
            });
            return true;
        }
        console.warn('[WebSocket] Cannot send message - not connected');
        return false;
    }, []);

    return { isConnected, connect, disconnect, subscribe, sendMessage };
};
