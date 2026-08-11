import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, Mail, RefreshCw } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';

export const CheckEmail: React.FC = () => {
    const navigate = useNavigate();
    const { pendingEmail, logout } = useAuthStore();
    const [resent, setResent] = useState(false);
    const [error, setError] = useState('');

    const resendMutation = useMutation({
        mutationFn: () => authService.resendVerification(pendingEmail || ''),
        onSuccess: () => {
            setResent(true);
            setError('');
        },
        onError: (err: any) => {
            setError(err.message || 'Could not resend the verification email. Please try again.');
        },
    });

    const handleResend = () => {
        if (!pendingEmail) {
            setError('We don\'t have an email on file. Please log in again.');
            return;
        }
        resendMutation.mutate();
    };

    const handleSignOut = () => {
        logout();
        navigate('/login');
    };

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            <div
                className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow"
                style={{ border: '1px solid var(--border-subtle)' }}
            >
                <button
                    onClick={() => navigate('/login')}
                    className="flex items-center mb-6 transition-colors theme-text-sec hover:opacity-70"
                >
                    <ArrowLeft className="w-5 h-5" />
                </button>

                <div className="flex items-center gap-2 mb-2">
                    <div
                        className="w-8 h-8 rounded-lg flex items-center justify-center"
                        style={{ background: 'linear-gradient(135deg, var(--accent), #60A5FA)' }}
                    >
                        <span className="text-white font-bold text-sm">G</span>
                    </div>
                    <span className="text-xs font-semibold theme-text-mut uppercase tracking-widest">GullyGram</span>
                </div>

                <div
                    className="mt-6 mb-6 flex items-center justify-center w-14 h-14 rounded-full"
                    style={{
                        background: 'linear-gradient(135deg, color-mix(in srgb, var(--accent) 20%, transparent), color-mix(in srgb, #60A5FA 20%, transparent))',
                        boxShadow: '0 0 24px color-mix(in srgb, var(--accent) 35%, transparent)',
                    }}
                >
                    <Mail className="w-7 h-7" style={{ color: 'var(--accent)' }} />
                </div>

                <h1 className="text-2xl font-bold theme-text mb-2">Verify your email</h1>
                <p className="theme-text-sec text-sm mb-6">
                    {pendingEmail ? (
                        <>
                            We've sent a verification link to{' '}
                            <span className="font-semibold theme-text">{pendingEmail}</span>.
                            Click it to activate your account.
                        </>
                    ) : (
                        'We\'ve sent you a verification link. Open it from your inbox to activate your account.'
                    )}
                </p>

                {resent && !error && (
                    <div
                        className="mb-4 p-3 rounded-lg text-sm"
                        style={{
                            background: 'color-mix(in srgb, var(--accent) 12%, transparent)',
                            border: '1px solid color-mix(in srgb, var(--accent) 40%, transparent)',
                            color: 'var(--accent)',
                        }}
                    >
                        New verification link sent. Check your inbox.
                    </div>
                )}

                {error && (
                    <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                        {error}
                    </div>
                )}

                <Button
                    type="button"
                    variant="primary"
                    size="lg"
                    className="w-full"
                    loading={resendMutation.isPending}
                    onClick={handleResend}
                >
                    <span className="inline-flex items-center gap-2">
                        <RefreshCw className="w-4 h-4" />
                        Resend verification email
                    </span>
                </Button>

                <p className="mt-6 text-center text-xs theme-text-mut">
                    Wrong email?{' '}
                    <button
                        onClick={handleSignOut}
                        className="font-semibold hover:underline"
                        style={{ color: 'var(--accent)' }}
                    >
                        Sign out and try again
                    </button>
                </p>

                <p className="mt-3 text-center text-xs theme-text-mut">
                    Already verified?{' '}
                    <Link
                        to="/login"
                        className="font-semibold hover:underline"
                        style={{ color: 'var(--accent)' }}
                    >
                        Continue to login
                    </Link>
                </p>
            </div>
        </div>
    );
};
