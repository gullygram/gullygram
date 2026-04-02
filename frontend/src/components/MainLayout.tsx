import React from 'react';
import { Outlet } from 'react-router-dom';
import { BottomNav } from '@/components/BottomNav';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { useHuddleModalStore } from '@/store/huddleModalStore';

export const MainLayout: React.FC = () => {
    const { isOpen, closeModal } = useHuddleModalStore();
    return (
        <div className="min-h-screen theme-bg pb-[calc(env(safe-area-inset-bottom,0)+5rem)]"> {/* Ensure content isn't under fixed bottom nav */}
            <div className="max-w-2xl mx-auto min-h-screen theme-surface theme-shadow relative animate-in fade-in duration-300 pt-safe">
                <Outlet />
            </div>
            <BottomNav />
            <CreateHuddleModal isOpen={isOpen} onClose={closeModal} />
        </div>
    );
};
