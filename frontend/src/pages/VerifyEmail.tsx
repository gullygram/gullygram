import React, { useEffect, useState } from 'react';
import { Link, useSearchParams, useNavigate } from 'react-router-dom';
import { CheckCircle2, XCircle, Loader2 } from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';

type Status = 'verifying' | 'success' | 'error';

export const VerifyEmail: React.FC = () => {
    const [params] = useSearchParams();
    const navigate = useNavigate();
    const { isAuthenticated, setEmailVerified } = useAuthStore();
    const [status, setStatus] = useState<Status>('verifying');
    const [message, setMessage] = useState('Verifying your email…');

    const token = params.get('token');

    useEffect(() => {
        let cancelled = false;

        const run = async () => {
            if (!token) {
                setStatus('error');
                setMessage('This verification link is missing a token. Please use the link from your email.');
                return;
            }
            try {
                const result = await authService.verifyEmail(token);
                if (cancelled) return;
                setStatus('success');
                setMessage(result.message || 'Your email is verified.');
                if (isAuthenticated) setEmailVerified(true);
            } catch (err: any) {
                if (cancelled) return;
                setStatus('error');
                setMessage(err?.message || 'This verification link is invalid or has expired.');
            }
        };

        run();
        return () => { cancelled = true; };
    }, [token, isAuthenticated, setEmailVerified]);

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            <div
                className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow text-center"
                style={{ border: '1px solid var(--border-subtle)' }}
            >
                <div className="flex items-center justify-center gap-2 mb-6">
                    <div
                        className="w-8 h-8 rounded-lg flex items-center justify-center"
                        style={{ background: 'linear-gradient(135deg, var(--accent), #60A5FA)' }}
                    >
                        <span className="text-white font-bold text-sm">G</span>
                    </div>
                    <span className="text-xs font-semibold theme-text-mut uppercase tracking-widest">GullyGram</span>
                </div>

                {status === 'verifying' && (
                    <>
                        <div
                            className="mx-auto mb-6 flex items-center justify-center w-14 h-14 rounded-full"
                            style={{
                                background: 'color-mix(in srgb, var(--accent) 12%, transparent)',
                                boxShadow: '0 0 24px color-mix(in srgb, var(--accent) 30%, transparent)',
                            }}
                        >
                            <Loader2 className="w-7 h-7 animate-spin" style={{ color: 'var(--accent)' }} />
                        </div>
                        <h1 className="text-2xl font-bold theme-text mb-2">Verifying your email</h1>
                        <p className="theme-text-sec text-sm">{message}</p>
                    </>
                )}

                {status === 'success' && (
                    <>
                        <div
                            className="mx-auto mb-6 flex items-center justify-center w-14 h-14 rounded-full"
                            style={{
                                background: 'color-mix(in srgb, #34D399 18%, transparent)',
                                boxShadow: '0 0 28px color-mix(in srgb, #34D399 40%, transparent)',
                            }}
                        >
                            <CheckCircle2 className="w-7 h-7 text-green-400" />
                        </div>
                        <h1 className="text-2xl font-bold theme-text mb-2">Email verified</h1>
                        <p className="theme-text-sec text-sm mb-6">{message}</p>
                        <Button
                            type="button"
                            variant="primary"
                            size="lg"
                            className="w-full"
                            onClick={() => navigate(isAuthenticated ? '/feed' : '/login')}
                        >
                            {isAuthenticated ? 'Continue to GullyGram' : 'Go to login'}
                        </Button>
                    </>
                )}

                {status === 'error' && (
                    <>
                        <div
                            className="mx-auto mb-6 flex items-center justify-center w-14 h-14 rounded-full"
                            style={{
                                background: 'color-mix(in srgb, #F87171 18%, transparent)',
                                boxShadow: '0 0 28px color-mix(in srgb, #F87171 35%, transparent)',
                            }}
                        >
                            <XCircle className="w-7 h-7 text-red-400" />
                        </div>
                        <h1 className="text-2xl font-bold theme-text mb-2">Verification failed</h1>
                        <p className="theme-text-sec text-sm mb-6">{message}</p>
                        <Link
                            to="/check-email"
                            className="block text-center text-sm font-semibold hover:underline"
                            style={{ color: 'var(--accent)' }}
                        >
                            Request a new verification link
                        </Link>
                        <Link
                            to="/login"
                            className="mt-3 block text-center text-xs theme-text-mut hover:underline"
                        >
                            Back to login
                        </Link>
                    </>
                )}
            </div>
        </div>
    );
};
