import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Mail, Lock } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';
import { GoogleSignInButton } from '@/components/GoogleSignInButton';
import type { LoginRequest } from '@/types';

export const Login: React.FC = () => {
    const navigate = useNavigate();
    const { login } = useAuthStore();

    const [formData, setFormData] = useState<LoginRequest>({ email: '', password: '' });
    const [error, setError] = useState('');

    const validate = (): boolean => {
        if (!formData.email) { setError('Email is required'); return false; }
        if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(formData.email)) {
            setError('Enter a valid email address'); return false;
        }
        if (!formData.password) { setError('Password is required'); return false; }
        return true;
    };

    const loginMutation = useMutation({
        mutationFn: authService.login,
        onSuccess: (data) => {
            // A correct password logs the user straight in — no OTP step.
            // Navigation is handled by the /login route guard (PostAuthRedirect).
            login(data as any);
        },
        onError: (error: any) => {
            if (error.status === 401) {
                setError('Incorrect email or password. Please try again.');
            } else {
                setError(error.message || 'Something went wrong. Please try again.');
            }
        },
    });

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!validate()) return;
        loginMutation.mutate(formData);
    };

    const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setFormData({ ...formData, [e.target.name]: e.target.value });
    };

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            <div
                className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow"
                style={{ border: '1px solid var(--border-subtle)' }}
            >
                <button
                    onClick={() => navigate('/')}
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

                <h1 className="text-2xl font-bold theme-text mb-1">Welcome back</h1>
                <p className="theme-text-sec text-sm mb-8">Login to your operator account</p>

                {error && (
                    <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                        {error}
                    </div>
                )}

                <GoogleSignInButton onError={setError} label="Log in with Google" />

                <div className="flex items-center gap-3 my-5">
                    <div className="flex-1 h-px" style={{ background: 'var(--border-subtle)' }} />
                    <span className="text-xs theme-text-mut">or</span>
                    <div className="flex-1 h-px" style={{ background: 'var(--border-subtle)' }} />
                </div>

                <form onSubmit={handleSubmit} className="space-y-5">
                    <Input
                        label="Email"
                        type="email"
                        name="email"
                        placeholder="Enter your email"
                        icon={<Mail size={20} />}
                        value={formData.email}
                        onChange={handleChange}
                        required
                    />

                    <div>
                        <Input
                            label="Password"
                            type="password"
                            name="password"
                            placeholder="Enter your password"
                            icon={<Lock size={20} />}
                            value={formData.password}
                            onChange={handleChange}
                            showPasswordToggle
                            required
                        />
                        <div className="text-right mt-1">
                            <Link
                                to="/forgot-password"
                                className="text-xs theme-text-sec hover:underline"
                                style={{ color: 'var(--accent)' }}
                            >
                                Forgot password?
                            </Link>
                        </div>
                    </div>

                    <Button
                        type="submit"
                        variant="primary"
                        size="lg"
                        className="w-full"
                        loading={loginMutation.isPending}
                    >
                        Continue
                    </Button>
                </form>

                <p className="mt-6 text-center text-sm theme-text-sec">
                    Don't have an account?{' '}
                    <Link to="/signup" className="font-semibold hover:underline" style={{ color: 'var(--accent)' }}>
                        Sign Up
                    </Link>
                </p>
            </div>
        </div>
    );
};
