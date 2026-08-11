import React from 'react';
import { Outlet } from 'react-router-dom';
import { BottomNav } from '@/components/BottomNav';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { VerifyEmailBanner } from '@/components/VerifyEmailBanner';
import { useHuddleModalStore } from '@/store/huddleModalStore';

export const MainLayout: React.FC = () => {
    const { isOpen, closeModal } = useHuddleModalStore();
    return (
        <div className="min-h-screen bg-gray-50 pb-20"> {/* pb-20 ensures content is not hidden behind the fixed BottomNav */}
            <div className="max-w-2xl mx-auto min-h-screen bg-white shadow-xl relative animate-in fade-in duration-300">
                <VerifyEmailBanner />
                <Outlet />
            </div>
            <BottomNav />
            <CreateHuddleModal isOpen={isOpen} onClose={closeModal} />
        </div>
    );
};
