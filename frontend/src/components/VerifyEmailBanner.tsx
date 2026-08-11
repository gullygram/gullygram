import React, { useState } from 'react';
import { Mail, X } from 'lucide-react';
import { useAuthStore } from '@/store/authStore';
import { authService } from '@/services/authService';

const DISMISS_KEY = 'verifyEmailBannerDismissed';

export const VerifyEmailBanner: React.FC = () => {
    const { isAuthenticated, emailVerified, pendingEmail } = useAuthStore();
    const [dismissed, setDismissed] = useState(() => localStorage.getItem(DISMISS_KEY) === 'true');
    const [status, setStatus] = useState<'idle' | 'sending' | 'sent' | 'error'>('idle');

    if (!isAuthenticated || emailVerified || !pendingEmail || dismissed) return null;

    const handleResend = async () => {
        if (status === 'sending') return;
        setStatus('sending');
        try {
            await authService.resendVerification(pendingEmail);
            setStatus('sent');
        } catch {
            setStatus('error');
        }
    };

    const handleDismiss = () => {
        localStorage.setItem(DISMISS_KEY, 'true');
        setDismissed(true);
    };

    return (
        <div
            className="flex items-center gap-2 px-4 py-2 text-sm"
            style={{ background: 'var(--accent)', color: '#fff' }}
        >
            <Mail size={16} className="shrink-0" />
            <span className="flex-1 min-w-0">
                {status === 'sent'
                    ? 'Verification email sent — check your inbox.'
                    : status === 'error'
                    ? 'Could not send. Tap Resend to retry.'
                    : 'Verify your email to secure your account.'}
            </span>
            {status !== 'sent' && (
                <button
                    type="button"
                    onClick={handleResend}
                    className="font-semibold underline shrink-0 disabled:opacity-60"
                    disabled={status === 'sending'}
                >
                    {status === 'sending' ? 'Sending…' : 'Resend'}
                </button>
            )}
            <button type="button" onClick={handleDismiss} aria-label="Dismiss" className="shrink-0">
                <X size={16} />
            </button>
        </div>
    );
};
