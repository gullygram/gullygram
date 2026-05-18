import React, { useEffect } from 'react';
import { PushNotifications } from '@capacitor/push-notifications';
import { Capacitor } from '@capacitor/core';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';
import notificationService from '@/services/notificationService';
import { useToastStore } from '@/store/toastStore';

export const PushNotificationListener: React.FC = () => {
    const { isAuthenticated, setFcmToken } = useAuthStore();
    const { addToast } = useToastStore();
    const navigate = useNavigate();

    useEffect(() => {
        // Only run on native platforms and when authenticated
        if (!Capacitor.isNativePlatform() || !isAuthenticated) {
            return;
        }

        const setupPush = async () => {
            try {
                // 1. Request permissions
                let permStatus = await PushNotifications.checkPermissions();

                if (permStatus.receive === 'prompt') {
                    permStatus = await PushNotifications.requestPermissions();
                }

                if (permStatus.receive !== 'granted') {
                    console.warn('Push notification permission denied');
                    return;
                }

                // 2. Register with Apple / Google to get token
                await PushNotifications.register();

                // 3. Handle registration success (get token)
                await PushNotifications.addListener('registration', async (token) => {
                    console.info('FCM Token generated:', token.value);
                    setFcmToken(token.value);
                    try {
                        await notificationService.registerFcmToken(token.value, Capacitor.getPlatform());
                    } catch (e) {
                        console.error('Failed to register FCM token with backend', e);
                    }
                });

                // 4. Handle registration error
                await PushNotifications.addListener('registrationError', (error) => {
                    console.error('Push registration error:', error.error);
                });

                // 5. Handle notification received (foreground)
                await PushNotifications.addListener('pushNotificationReceived', (notification) => {
                    console.info('Push notification received in foreground:', notification);

                    // Chat surface archived 2026-05-18 — swallow NEW_MESSAGE pushes so we don't
                    // toast users to a removed /messages route. Backend still emits them.
                    const isMessageNotif = notification.data?.type === 'NEW_MESSAGE' || notification.data?.entityType === 'MESSAGE';
                    if (isMessageNotif) return;

                    addToast({
                        type: 'message',
                        title: notification.title || 'Notification',
                        message: notification.body || '',
                        duration: 5000,
                        actionPath: '/notifications'
                    });
                });

                // 6. Handle notification action (user tapped notification from tray)
                await PushNotifications.addListener('pushNotificationActionPerformed', (action) => {
                    console.info('Push notification action performed:', action);
                    const data = action.notification.data || {};
                    const type: string = data.type || '';
                    const actorId: string = data.actorId || data.senderId || '';
                    const entityId: string = data.entityId || '';

                    switch (type) {
                        case 'FRIEND_REQUEST':
                        case 'FRIEND_ACCEPT':
                            navigate(actorId ? `/user/${actorId}` : '/notifications');
                            break;
                        case 'NEW_MESSAGE':
                            // Chat archived 2026-05-18 — no route to navigate to. Drop the tap-through.
                            navigate('/notifications');
                            break;
                        case 'POST_LIKE':
                        case 'POST_COMMENT':
                            navigate(entityId ? `/post/${entityId}` : '/notifications');
                            break;
                        case 'HUDDLE_NEARBY':
                        case 'HUDDLE_CREATED':
                        case 'HUDDLE_UPDATE':
                        case 'HUDDLE_JOIN':
                        case 'HUDDLE_REMINDER': {
                            const hid = data.huddleId || entityId;
                            navigate(hid ? `/huddles/${hid}` : '/notifications');
                            break;
                        }
                        case 'HUDDLE_REMINDER_OWNER': {
                            // T-2h owner nudge — open the huddle with ?remind=1 so
                            // HuddleDetail surfaces the WhatsApp-share modal.
                            const hid = data.huddleId || entityId;
                            navigate(hid ? `/huddles/${hid}?remind=1` : '/notifications');
                            break;
                        }
                        case 'HUDDLE_ENDED': {
                            const hid = data.huddleId || entityId;
                            navigate(hid ? `/huddles/${hid}/report` : '/notifications');
                            break;
                        }
                        case 'CIRCLE_MOMENT':
                            navigate(data.circleId ? `/circles/${data.circleId}` : '/notifications');
                            break;
                        default:
                            navigate('/notifications');
                            break;
                    }
                });

            } catch (e) {
                console.error('Error setting up push notifications', e);
            }
        };

        setupPush();

        // Cleanup: remove all listeners on unmount or sign out
        return () => {
            if (Capacitor.isNativePlatform()) {
                PushNotifications.removeAllListeners();
            }
        };
    }, [isAuthenticated, addToast]);

    return null; // Invisible component
};
