import { create } from 'zustand';

interface HuddleModalState {
    isOpen: boolean;
    openModal: () => void;
    closeModal: () => void;
}

export const useHuddleModalStore = create<HuddleModalState>((set) => ({
    isOpen: false,
    openModal: () => set({ isOpen: true }),
    closeModal: () => set({ isOpen: false }),
}));
