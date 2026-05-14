import React, { useState } from 'react';
import { useNavigate, useSearchParams, Link } from 'react-router-dom';
import { ArrowLeft, Lock, CheckCircle } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { authService } from '@/services/authService';

export const ResetPassword: React.FC = () => {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const token = searchParams.get('token');

    const [newPassword, setNewPassword] = useState('');
    const [confirmPassword, setConfirmPassword] = useState('');
    const [done, setDone] = useState(false);
    const [error, setError] = useState('');

    const mutation = useMutation({
        mutationFn: () => authService.resetPassword({ token: token!, newPassword }),
        onSuccess: () => setDone(true),
        onError: (err: any) => {
            setError(err.message || 'Something went wrong. Please try again.');
        },
    });

    if (!token) {
        return (
            <div className="min-h-screen theme-bg flex items-center justify-center p-4">
                <div
                    className="max-w-md w-full rounded-2xl p-8 theme-surface theme-shadow text-center"
                    style={{ border: '1px solid var(--border-subtle)' }}
                >
                    <p className="theme-text mb-4 font-semibold">Invalid reset link</p>
                    <p className="theme-text-sec text-sm mb-6">
                        This link is missing its reset token. Please request a new one.
                    </p>
                    <Link
                        to="/forgot-password"
                        className="text-sm font-semibold hover:underline"
                        style={{ color: 'var(--accent)' }}
                    >
                        Request new link
                    </Link>
                </div>
            </div>
        );
    }

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (newPassword.length < 6) {
            setError('Password must be at least 6 characters');
            return;
        }
        if (newPassword !== confirmPassword) {
            setError('Passwords do not match');
            return;
        }
        mutation.mutate();
    };

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            <div
                className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow"
                style={{ border: '1px solid var(--border-subtle)' }}
            >
                {!done && (
                    <button
                        onClick={() => navigate('/login')}
                        className="flex items-center mb-6 transition-colors theme-text-sec hover:opacity-70"
                    >
                        <ArrowLeft className="w-5 h-5" />
                    </button>
                )}

                <div className="flex items-center gap-2 mb-2">
                    <div
                        className="w-8 h-8 rounded-lg flex items-center justify-center"
                        style={{ background: 'linear-gradient(135deg, var(--accent), #60A5FA)' }}
                    >
                        <span className="text-white font-bold text-sm">G</span>
                    </div>
                    <span className="text-xs font-semibold theme-text-mut uppercase tracking-widest">GullyGram</span>
                </div>

                {done ? (
                    <>
                        <div className="mt-4 mb-6 flex items-center justify-center w-12 h-12 rounded-full bg-green-500/10">
                            <CheckCircle className="w-6 h-6 text-green-400" />
                        </div>
                        <h1 className="text-2xl font-bold theme-text mb-2">Password reset!</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            Your password has been updated. You can now log in with your new password.
                        </p>
                        <Link
                            to="/login"
                            className="block w-full text-center py-3 px-4 rounded-xl font-semibold text-white"
                            style={{ background: 'var(--accent)' }}
                        >
                            Go to login
                        </Link>
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Set new password</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            Choose a strong password you haven't used before.
                        </p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleSubmit} className="space-y-5">
                            <Input
                                label="New password"
                                type="password"
                                name="newPassword"
                                placeholder="At least 6 characters"
                                icon={<Lock size={20} />}
                                value={newPassword}
                                onChange={(e) => setNewPassword(e.target.value)}
                                showPasswordToggle
                                required
                            />

                            <Input
                                label="Confirm password"
                                type="password"
                                name="confirmPassword"
                                placeholder="Repeat your new password"
                                icon={<Lock size={20} />}
                                value={confirmPassword}
                                onChange={(e) => setConfirmPassword(e.target.value)}
                                showPasswordToggle
                                required
                            />

                            <Button
                                type="submit"
                                variant="primary"
                                size="lg"
                                className="w-full"
                                loading={mutation.isPending}
                            >
                                Reset password
                            </Button>
                        </form>
                    </>
                )}
            </div>
        </div>
    );
};
