import React, { useRef } from 'react';
import { Outlet } from 'react-router-dom';
import { BottomNav } from '@/components/BottomNav';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { useHuddleModalStore } from '@/store/huddleModalStore';

export const MainLayout: React.FC = () => {
    const { isOpen, closeModal } = useHuddleModalStore();

    // Pull-to-refresh: swipe down from top reloads the page
    const touchStartY = useRef(0);
    const handleTouchStart = (e: React.TouchEvent) => {
        touchStartY.current = e.touches[0].clientY;
    };
    const handleTouchEnd = (e: React.TouchEvent) => {
        const dy = e.changedTouches[0].clientY - touchStartY.current;
        const isAtTop = (e.currentTarget as HTMLElement).scrollTop === 0;
        if (isAtTop && dy > 80) {
            window.location.reload();
        }
    };

    return (
        <div className="min-h-screen theme-bg pb-[calc(env(safe-area-inset-bottom,0)+5rem)]">
            <div
                className="max-w-2xl mx-auto min-h-screen theme-surface theme-shadow relative animate-in fade-in duration-300 overflow-y-auto"
                onTouchStart={handleTouchStart}
                onTouchEnd={handleTouchEnd}
            >
                <Outlet />
            </div>
            <BottomNav />
            <CreateHuddleModal isOpen={isOpen} onClose={closeModal} />
        </div>
    );
};
