import React, { useEffect, useRef } from 'react';
import { useAuthStore } from '@/store/authStore';
import notificationService from '@/services/notificationService';
import { useToastStore } from '@/store/toastStore';
import { useLocation } from 'react-router-dom';

export const NotificationListener: React.FC = () => {
    const { isAuthenticated } = useAuthStore();
    const { addToast } = useToastStore();
    const location = useLocation();

    // Store IDs of notifications we've already toasted to avoid duplicates
    // We use a Ref so it persists across renders without triggering re-renders
    const seenNotificationIds = useRef<Set<string>>(new Set());
    const isFirstPoll = useRef(true);

    useEffect(() => {
        if (!isAuthenticated) return;

        const pollNotifications = async () => {
            try {
                // Fetch latest 5 notifications
                const page = await notificationService.getNotifications(0, 5);

                page.content.forEach((notif) => {
                    // Skip if we've seen this notification
                    if (seenNotificationIds.current.has(notif.id)) return;

                    // Mark as seen
                    seenNotificationIds.current.add(notif.id);

                    // Skip toasts on first load (so we don't spam user on refresh)
                    if (isFirstPoll.current) return;

                    // Chat surface archived 2026-05-18 — swallow NEW_MESSAGE toasts.
                    if (notif.type === 'NEW_MESSAGE') return;
                });

                isFirstPoll.current = false;

            } catch (error) {
                // Silent fail
                console.error("Failed to poll notifications", error);
            }
        };

        // Start polling per 5s
        const intervalId = setInterval(pollNotifications, 5000);

        // Initial run
        pollNotifications();

        return () => clearInterval(intervalId);
    }, [isAuthenticated, addToast, location.pathname]);

    return null; // Invisible component
};
