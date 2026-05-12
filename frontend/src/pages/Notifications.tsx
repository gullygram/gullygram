import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import notificationService, { NotificationResponse } from '../services/notificationService';
import { Bell, Clock, UserPlus, Heart, MessageCircle, Zap } from 'lucide-react';

const Notifications: React.FC = () => {
    const [notifications, setNotifications] = useState<NotificationResponse[]>([]);
    const [loading, setLoading] = useState(true);
    const [page, setPage] = useState(0);
    const [hasMore, setHasMore] = useState(true);
    const navigate = useNavigate();

    useEffect(() => {
        loadNotifications();
    }, [page]);

    // Auto-clear badge when page is opened
    useEffect(() => {
        const markAllSeen = async () => {
            try {
                await notificationService.markAllAsRead();
                window.dispatchEvent(new Event('notification_all_read'));
            } catch (e) {
                console.error('Error auto-marking notifications as read', e);
            }
        };
        markAllSeen();
    }, []);

    const loadNotifications = async () => {
        try {
            setLoading(true);
            const data = await notificationService.getNotifications(page, 20);
            if (page === 0) {
                setNotifications(data.content);
            } else {
                setNotifications(prev => [...prev, ...data.content]);
            }
            setHasMore(data.number < data.totalPages - 1);
        } catch (error) {
            console.error('Error loading notifications:', error);
        } finally {
            setLoading(false);
        }
    };

    const handleNotificationClick = async (notification: NotificationResponse) => {
        // Mark as read
        if (!notification.isRead) {
            // Optimistically update local state
            setNotifications(prev =>
                prev.map(n => n.id === notification.id ? { ...n, isRead: true } : n)
            );
            window.dispatchEvent(new Event('notification_read'));

            try {
                await notificationService.markAsRead(notification.id);
            } catch (error) {
                console.error('Error marking as read:', error);
                // Rollback if needed (optional, usually silent is better for UX)
            }
        }

        // Navigate based on notification type
        switch (notification.type) {
            case 'POST_LIKE':
            case 'POST_COMMENT':
                if (notification.entityId) {
                    navigate(`/post/${notification.entityId}`);
                }
                break;
            case 'FRIEND_REQUEST':
            case 'FRIEND_ACCEPT':
                // Open the actor's profile, not /people (unregistered route → bounces to dashboard)
                if (notification.actor?.userId) {
                    navigate(`/user/${notification.actor.userId}`);
                }
                break;
            case 'NEW_MESSAGE':
                // Route through Messages list so it detects existing conversation
                if (notification.actor?.userId) {
                    navigate(`/messages?userId=${notification.actor.userId}`);
                } else {
                    navigate('/messages');
                }
                break;
            case 'HUDDLE_NEARBY':
            case 'HUDDLE_CREATED':
            case 'HUDDLE_UPDATE':
                if (notification.entityId) {
                    navigate(`/huddles/${notification.entityId}`);
                }
                break;
            case 'HUDDLE_ENDED':
                if (notification.entityId) {
                    navigate(`/huddles/${notification.entityId}/report`);
                }
                break;
            default:
                break;
        }
    };

    const handleMarkAllAsRead = async () => {
        try {
            await notificationService.markAllAsRead();
            setNotifications(prev => prev.map(n => ({ ...n, isRead: true })));
            window.dispatchEvent(new Event('notification_all_read'));
        } catch (error) {
            console.error('Error marking all as read:', error);
        }
    };

    const getNotificationIcon = (type: string) => {
        switch (type) {
            case 'FRIEND_REQUEST':
            case 'FRIEND_ACCEPT':
                return <UserPlus className="w-6 h-6 text-blue-500" />;
            case 'POST_LIKE':
                return <Heart className="w-6 h-6 text-red-500 fill-red-500" />;
            case 'POST_COMMENT':
                return <MessageCircle className="w-6 h-6 text-green-500" />;
            case 'NEW_MESSAGE':
                return <Bell className="w-6 h-6 text-purple-500" />;
            case 'HUDDLE_NEARBY':
            case 'HUDDLE_CREATED':
            case 'HUDDLE_UPDATE':
                return <Zap className="w-6 h-6 text-yellow-500 fill-yellow-500" />;
            case 'HUDDLE_ENDED':
                return <Zap className="w-6 h-6 text-orange-500 fill-orange-500" />;
            default:
                return <Bell className="w-6 h-6 text-gray-500" />;
        }
    };

    const getTimeAgo = (timestamp: string) => {
        const now = new Date();
        const time = new Date(timestamp);
        const seconds = Math.floor((now.getTime() - time.getTime()) / 1000);

        if (seconds < 60) return 'just now';
        const minutes = Math.floor(seconds / 60);
        if (minutes < 60) return `${minutes}m ago`;
        const hours = Math.floor(minutes / 60);
        if (hours < 24) return `${hours}h ago`;
        const days = Math.floor(hours / 24);
        if (days < 7) return `${days}d ago`;
        const weeks = Math.floor(days / 7);
        return `${weeks}w ago`;
    };

    return (
        <div className="min-h-screen theme-bg pb-24 relative overflow-x-hidden selection:bg-purple-500/30">
            {/* Main Content Area */}
            <main className="px-4 max-w-xl mx-auto pb-10" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.5rem)' }}>
                {/* Header */}
                <div className="flex items-center justify-between mb-8">
                    <h1 className="text-2xl font-black tracking-tight theme-text">🔔 Notifications</h1>
                    {notifications.some(n => !n.isRead) && (
                        <button
                            className="text-sm font-bold text-accent px-3 py-1.5 rounded-lg theme-bg-hover transition-colors"
                            onClick={handleMarkAllAsRead}
                        >
                            Mark all read
                        </button>
                    )}
                </div>
                {loading && page === 0 ? (
                    <div className="py-20 flex flex-col items-center justify-center opacity-70">
                        <div className="w-8 h-8 rounded-full border-2 border-accent border-t-transparent animate-spin mb-4" />
                        <p className="text-sm font-medium theme-text-secondary">Loading notifications...</p>
                    </div>
                ) : notifications.length === 0 ? (
                    <div className="py-24 flex flex-col items-center justify-center text-center px-4">
                        <div className="w-20 h-20 rounded-full theme-surface shadow-[0_4px_20px_rgba(0,0,0,0.1)] flex items-center justify-center mb-6">
                            <Bell className="w-10 h-10 text-gray-400 opacity-60 flex-shrink-0" fill="currentColor" />
                        </div>
                        <h2 className="text-2xl font-bold theme-text mb-2 tracking-tight">No notifications yet</h2>
                        <p className="theme-text-secondary max-w-xs text-sm leading-relaxed">
                            You'll be notified when someone likes your posts, sends a friend request, or messages you.
                        </p>
                    </div>
                ) : (
                    <div className="space-y-3">
                        {notifications.map(notification => (
                            <div
                                key={notification.id}
                                className={`theme-surface rounded-2xl p-4 flex gap-4 cursor-pointer transition-all border ${!notification.isRead ? 'border-accent shadow-[0_0_10px_rgba(168,85,247,0.15)] bg-purple-500/5' : 'border-subtle hover:border-accent hover:border-opacity-50'}`}
                                onClick={() => handleNotificationClick(notification)}
                            >
                                <div className="shrink-0 mt-1">
                                    {getNotificationIcon(notification.type)}
                                </div>
                                <div className="flex-1 min-w-0">
                                    <p className={`text-[15px] ${!notification.isRead ? 'font-bold theme-text' : 'font-medium theme-text-secondary'} leading-snug mb-2`}>
                                        {notification.message}
                                    </p>
                                    <div className="flex items-center gap-1.5 text-xs text-gray-500 font-medium tracking-wide">
                                        <Clock size={12} />
                                        {getTimeAgo(notification.createdAt)}
                                    </div>
                                </div>
                                {!notification.isRead && (
                                    <div className="shrink-0 flex items-center justify-center pl-2">
                                        <div className="w-2.5 h-2.5 bg-accent rounded-full shadow-[0_0_6px_var(--accent)]" />
                                    </div>
                                )}
                            </div>
                        ))}

                        {hasMore && (
                            <button
                                className="w-full mt-6 py-4 rounded-xl font-bold text-sm tracking-wide theme-surface theme-text border border-subtle transition-all active:scale-[0.98] hover:border-accent flex items-center justify-center gap-3 shadow-sm"
                                onClick={() => setPage(prev => prev + 1)}
                                disabled={loading}
                            >
                                {loading ? (
                                    <>
                                        <div className="w-4 h-4 rounded-full border-2 border-inherit border-t-transparent animate-spin" />
                                        Loading...
                                    </>
                                ) : 'Load Older'}
                            </button>
                        )}
                    </div>
                )}
            </main>
        </div>
    );
};

export default Notifications;
