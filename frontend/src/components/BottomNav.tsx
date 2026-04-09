import React, { useEffect, useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { Home, Search, PlusSquare, Bell, MessageSquare, User } from 'lucide-react';
import clsx from 'clsx';
import notificationService from '../services/notificationService';
import { useAuthStore } from '@/store/authStore';
import { useHuddleModalStore } from '@/store/huddleModalStore';
import { useMessageStore } from '@/store/messageStore';

interface NavItem {
    path: string;
    icon: React.ElementType;
    label: string;
    badge?: number;
}

export const BottomNav: React.FC = () => {
    const navigate = useNavigate();
    const location = useLocation();
    const [unreadCount, setUnreadCount] = useState(0);

    const { isAuthenticated } = useAuthStore();
    const openHuddleModal = useHuddleModalStore((state) => state.openModal);
    const { totalUnreadCount } = useMessageStore();

    useEffect(() => {
        if (!isAuthenticated) return;

        loadUnreadCount();

        const interval = setInterval(() => {
            loadUnreadCount();
        }, 15000);

        return () => clearInterval(interval);
    }, [isAuthenticated]);

    useEffect(() => {
        const handleRead = () => {
            setUnreadCount(prev => Math.max(0, prev - 1));
        };
        const handleAllRead = () => {
            setUnreadCount(0);
        };
        window.addEventListener('notification_read', handleRead);
        window.addEventListener('notification_all_read', handleAllRead);
        
        // Refresh count whenever user navigates (covers case of landing on notifications)
        loadUnreadCount();

        return () => {
            window.removeEventListener('notification_read', handleRead);
            window.removeEventListener('notification_all_read', handleAllRead);
        };
    }, []);

    const loadUnreadCount = async () => {
        try {
            const count = await notificationService.getUnreadCount();
            setUnreadCount(count);
        } catch (error) {
            console.error('Error loading unread count:', error);
        }
    };

    const navItems: NavItem[] = [
        { path: '/feed', icon: Home, label: 'Home' },
        { path: '/search', icon: Search, label: 'Explore' },
        { path: '/create-post', icon: PlusSquare, label: 'Create' },
        { path: '/notifications', icon: Bell, label: 'Alerts', badge: unreadCount },
        { path: '/messages', icon: MessageSquare, label: 'Messages', badge: totalUnreadCount },
        { path: '/profile', icon: User, label: 'Profile' },
    ];

    return (
        <div
            className="fixed bottom-0 left-0 right-0 backdrop-blur-md border-t safe-area-bottom z-50 theme-nav"
            style={{ borderColor: 'var(--nav-border)' }}
        >
            <div className="max-w-2xl mx-auto flex items-center justify-around py-2">
                {navItems.map((item) => {
                    const Icon = item.icon;
                    const isActive = item.path === '/feed'
                        ? location.pathname === '/feed' || location.pathname === '/huddles'
                        : location.pathname === item.path;

                    return (
                        <button
                            key={item.path}
                            onClick={() => {
                                if (item.path === '/create-post') {
                                    openHuddleModal();
                                } else {
                                    navigate(item.path);
                                }
                            }}
                            className={clsx(
                                'flex flex-col items-center gap-1 px-4 py-2 rounded-lg transition-all relative',
                            )}
                            style={{
                                color: isActive ? 'var(--nav-active)' : 'var(--nav-inactive)',
                            }}
                        >
                            <div className="relative">
                                <Icon
                                    className={clsx(
                                        'w-6 h-6 transition-all',
                                        isActive && 'scale-110'
                                    )}
                                />
                                {item.badge !== undefined && item.badge > 0 && (
                                    <span className="absolute -top-2 -right-2 bg-red-500 text-white text-xs font-bold rounded-full min-w-[18px] h-[18px] flex items-center justify-center px-1">
                                        {item.badge > 99 ? '99+' : item.badge}
                                    </span>
                                )}
                            </div>
                            <span
                                className={clsx('text-[10px] font-semibold', isActive && 'font-bold')}
                            >
                                {item.label}
                            </span>
                            {/* Active indicator dot */}
                            {isActive && (
                                <div
                                    className="absolute -bottom-0.5 w-1 h-1 rounded-full"
                                    style={{ backgroundColor: 'var(--nav-active)' }}
                                />
                            )}
                        </button>
                    );
                })}
            </div>
        </div>
    );
};
