import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Mail } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { authService } from '@/services/authService';

export const ForgotPassword: React.FC = () => {
    const navigate = useNavigate();
    const [email, setEmail] = useState('');
    const [sent, setSent] = useState(false);
    const [error, setError] = useState('');

    const mutation = useMutation({
        mutationFn: () => authService.requestPasswordReset({ email: email.trim() }),
        onSuccess: () => setSent(true),
        onError: (err: any) => {
            setError(err.message || 'Something went wrong. Please try again.');
        },
    });

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!email.trim()) { setError('Email is required'); return; }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            setError('Enter a valid email address'); return;
        }
        mutation.mutate();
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

                {sent ? (
                    <>
                        <div className="mt-4 mb-6 flex items-center justify-center w-12 h-12 rounded-full bg-green-500/10">
                            <Mail className="w-6 h-6 text-green-400" />
                        </div>
                        <h1 className="text-2xl font-bold theme-text mb-2">Check your inbox</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            If an account exists for <span className="font-medium theme-text">{email}</span>, we've sent a password reset link. It expires in 15 minutes.
                        </p>
                        <Link
                            to="/login"
                            className="block text-center text-sm font-semibold hover:underline"
                            style={{ color: 'var(--accent)' }}
                        >
                            Back to login
                        </Link>
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Forgot password?</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            Enter your email and we'll send you a reset link.
                        </p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleSubmit} className="space-y-5">
                            <Input
                                label="Email"
                                type="email"
                                name="email"
                                placeholder="Enter your email"
                                icon={<Mail size={20} />}
                                value={email}
                                onChange={(e) => setEmail(e.target.value)}
                                required
                            />

                            <Button
                                type="submit"
                                variant="primary"
                                size="lg"
                                className="w-full"
                                loading={mutation.isPending}
                            >
                                Send reset link
                            </Button>
                        </form>

                        <p className="mt-6 text-center text-sm theme-text-sec">
                            Remember your password?{' '}
                            <Link to="/login" className="font-semibold hover:underline" style={{ color: 'var(--accent)' }}>
                                Back to login
                            </Link>
                        </p>
                    </>
                )}
            </div>
        </div>
    );
};
