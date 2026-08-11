import React, { useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { signInWithGoogle } from '@/services/firebaseAuth';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';

interface GoogleSignInButtonProps {
    onError?: (msg: string) => void;
    label?: string;
}

const GoogleLogo: React.FC = () => (
    <svg width="18" height="18" viewBox="0 0 18 18" aria-hidden="true">
        <path fill="#4285F4" d="M17.64 9.2c0-.64-.06-1.25-.16-1.84H9v3.48h4.84a4.14 4.14 0 0 1-1.8 2.72v2.26h2.91c1.7-1.57 2.69-3.88 2.69-6.62z" />
        <path fill="#34A853" d="M9 18c2.43 0 4.47-.8 5.96-2.18l-2.91-2.26c-.81.54-1.84.86-3.05.86-2.34 0-4.33-1.58-5.04-3.71H.96v2.33A9 9 0 0 0 9 18z" />
        <path fill="#FBBC05" d="M3.96 10.71A5.41 5.41 0 0 1 3.68 9c0-.6.1-1.18.28-1.71V4.96H.96A9 9 0 0 0 0 9c0 1.45.35 2.83.96 4.04l3-2.33z" />
        <path fill="#EA4335" d="M9 3.58c1.32 0 2.5.45 3.44 1.35l2.58-2.59C13.46.89 11.43 0 9 0A9 9 0 0 0 .96 4.96l3 2.33C4.67 5.16 6.66 3.58 9 3.58z" />
    </svg>
);

/**
 * "Continue with Google" — one-tap login/signup. The backend creates the account
 * if the Google email is new, or logs in if it exists. Hidden inside the native
 * Capacitor app (signInWithPopup is unreliable in a webview — native is a follow-up).
 */
export const GoogleSignInButton: React.FC<GoogleSignInButtonProps> = ({
    onError,
    label = 'Continue with Google',
}) => {
    const { login } = useAuthStore();
    const [loading, setLoading] = useState(false);

    if (Capacitor.isNativePlatform()) return null;

    const handleClick = async () => {
        if (loading) return;
        setLoading(true);
        try {
            const idToken = await signInWithGoogle();
            const authData = await authService.loginWithGoogle(idToken);
            // Navigation handled by the route guard (PostAuthRedirect).
            login(authData as any, authData.newUser ?? false);
        } catch (err: any) {
            const code: string = err?.code || '';
            if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
                /* user dismissed the popup — not an error */
            } else if (code === 'auth/popup-blocked') {
                onError?.('Popup blocked — allow popups for this site, or continue with email.');
            } else {
                onError?.(err?.message || 'Google sign-in failed. Please continue with email.');
            }
        } finally {
            setLoading(false);
        }
    };

    return (
        <button
            type="button"
            onClick={handleClick}
            disabled={loading}
            className="w-full flex items-center justify-center gap-3 py-3 rounded-lg font-semibold transition-colors disabled:opacity-60"
            style={{ background: '#fff', color: '#1f1f1f', border: '1px solid var(--border-subtle)' }}
        >
            <GoogleLogo />
            {loading ? 'Signing in…' : label}
        </button>
    );
};
