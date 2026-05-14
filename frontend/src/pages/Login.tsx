import React, { useState, useEffect } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Mail, Lock, KeyRound } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';
import type { LoginRequest, LoginOtpVerifyRequest } from '@/types';

type Step = 'credentials' | 'otp';

export const Login: React.FC = () => {
    const navigate = useNavigate();
    const { login, isAuthenticated } = useAuthStore();

    useEffect(() => {
        if (isAuthenticated) {
            navigate('/profile');
        }
    }, [isAuthenticated, navigate]);

    const [step, setStep] = useState<Step>('credentials');
    const [pendingUserId, setPendingUserId] = useState<string>('');
    const [formData, setFormData] = useState<LoginRequest>({ email: '', password: '' });
    const [otpCode, setOtpCode] = useState('');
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
            if (data.otpRequired) {
                setPendingUserId(data.userId);
                setStep('otp');
                setError('');
            } else if (data.accessToken) {
                login(data as any);
                navigate('/profile');
            }
        },
        onError: (error: any) => {
            if (error.status === 401) {
                setError('Incorrect email or password. Please try again.');
            } else {
                setError(error.message || 'Something went wrong. Please try again.');
            }
        },
    });

    const verifyOtpMutation = useMutation({
        mutationFn: (req: LoginOtpVerifyRequest) => authService.verifyLoginOtp(req),
        onSuccess: (data) => {
            login(data as any);
            navigate('/profile');
        },
        onError: (error: any) => {
            setError(error.message || 'Invalid or expired OTP. Please try again.');
        },
    });

    const handleCredentialsSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!validate()) return;
        loginMutation.mutate(formData);
    };

    const handleOtpSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!otpCode.trim()) { setError('Please enter the OTP'); return; }
        verifyOtpMutation.mutate({ userId: pendingUserId, otpCode: otpCode.trim() });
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
                    onClick={() => step === 'otp' ? setStep('credentials') : navigate('/')}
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

                {step === 'credentials' ? (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Welcome back</h1>
                        <p className="theme-text-sec text-sm mb-8">Login to your operator account</p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleCredentialsSubmit} className="space-y-5">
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
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Verify it's you</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            We sent a 6-digit code to your email{formData.email ? ` (${formData.email})` : ''}. Enter it below.
                        </p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleOtpSubmit} className="space-y-5">
                            <Input
                                label="One-time code"
                                type="text"
                                name="otpCode"
                                placeholder="123456"
                                icon={<KeyRound size={20} />}
                                value={otpCode}
                                onChange={(e) => setOtpCode(e.target.value)}
                                maxLength={6}
                                required
                            />

                            <Button
                                type="submit"
                                variant="primary"
                                size="lg"
                                className="w-full"
                                loading={verifyOtpMutation.isPending}
                            >
                                Verify & Login
                            </Button>
                        </form>

                        <p className="mt-4 text-center text-sm theme-text-sec">
                            Didn't get the code?{' '}
                            <button
                                type="button"
                                className="font-semibold hover:underline"
                                style={{ color: 'var(--accent)' }}
                                onClick={() => {
                                    setStep('credentials');
                                    setOtpCode('');
                                    setError('');
                                }}
                            >
                                Go back and try again
                            </button>
                        </p>
                    </>
                )}
            </div>
        </div>
    );
};
