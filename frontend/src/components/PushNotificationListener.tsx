import React, { useEffect } from 'react';
import { PushNotifications } from '@capacitor/push-notifications';
import { Capacitor } from '@capacitor/core';
import { useAuthStore } from '@/store/authStore';
import notificationService from '@/services/notificationService';
import { useToastStore } from '@/store/toastStore';

export const PushNotificationListener: React.FC = () => {
    const { isAuthenticated, setFcmToken } = useAuthStore();
    const { addToast } = useToastStore();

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

                    addToast({
                        type: 'message',
                        title: notification.title || 'Notification',
                        message: notification.body || '',
                        duration: 5000,
                        actionPath: notification.data?.entityType === 'MESSAGE' ? '/messages' : '/notifications'
                    });
                });

                // 6. Handle notification action (user clicked notification)
                await PushNotifications.addListener('pushNotificationActionPerformed', (action) => {
                    console.info('Push notification action performed:', action);
                    // Native Capacitor bridge handles navigation if we configured it correctly,
                    // but we can also manually navigate here via router if needed.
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
