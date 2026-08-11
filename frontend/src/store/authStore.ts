import { create } from 'zustand';
import { persist, createJSONStorage } from 'zustand/middleware';
import { AuthState, AuthResponse } from '@/types';

interface AuthStoreWithHydration extends AuthState {
    _hasHydrated: boolean;
    setHasHydrated: (state: boolean) => void;
}

export const useAuthStore = create<AuthStoreWithHydration>()(
    persist(
        (set) => ({
            userId: null,
            alias: null,
            token: null,
            isAuthenticated: false,
            profileComplete: false,
            emailVerified: true,
            pendingEmail: null,
            _hasHydrated: false,
            isNewUser: false,
            fcmToken: null,

            setHasHydrated: (state: boolean) => {
                set({ _hasHydrated: state });
            },

            setFcmToken: (token: string | null) => {
                set({ fcmToken: token });
            },

            login: (response: AuthResponse, isSignup: boolean = false, email?: string) => {
                set({
                    userId: response.userId,
                    alias: response.alias,
                    token: response.accessToken,
                    isAuthenticated: true,
                    profileComplete: response.profileComplete,
                    emailVerified: response.emailVerified ?? true,
                    pendingEmail: email ?? null,
                    isNewUser: isSignup,
                });
            },

            logout: () => {
                set({
                    userId: null,
                    alias: null,
                    token: null,
                    isAuthenticated: false,
                    profileComplete: false,
                    emailVerified: true,
                    pendingEmail: null,
                    isNewUser: false,
                    fcmToken: null,
                });
            },

            setProfileComplete: (complete: boolean) => {
                set({ profileComplete: complete });
            },

            setEmailVerified: (verified: boolean) => {
                set({ emailVerified: verified });
            },
        }),
        {
            name: 'gullygram-auth',
            storage: createJSONStorage(() => localStorage),
            onRehydrateStorage: () => (state) => {
                state?.setHasHydrated(true);
            },
        }
    )
);
