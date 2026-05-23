import React, { useState } from 'react';
import { useNavigate, Link, useSearchParams } from 'react-router-dom';
import { ArrowLeft, Mail, Lock, AtSign, User } from 'lucide-react';
import { useMutation } from '@tanstack/react-query';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';
import { api } from '@/services/api';
import { GoogleSignInButton } from '@/components/GoogleSignInButton';
import type { SignupRequest } from '@/types';

export const Signup: React.FC = () => {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const { login } = useAuthStore();

    // Persist the referral code in localStorage so it survives the onboarding flow.
    const refCode = searchParams.get('ref');
    if (refCode) localStorage.setItem('pendingInviteRef', refCode);

    const [formData, setFormData] = useState<SignupRequest>({
        email: '',
        password: '',
        alias: '',
        realName: '',
    });
    const [errors, setErrors] = useState<Record<string, string>>({});

    const signupMutation = useMutation({
        mutationFn: authService.signup,
        onSuccess: (data) => {
            // Fire-and-forget attribution — failure is silent so it never blocks signup.
            const code = localStorage.getItem('pendingInviteRef');
            if (code) {
                api.post('/invite/attribute', { code })
                    .catch(() => {/* silent */})
                    .finally(() => localStorage.removeItem('pendingInviteRef'));
            }
            // Navigation is handled by the /signup route guard (PostAuthRedirect).
            login(data, true, formData.email);
        },
        onError: (error: any) => {
            if (error.errors) {
                setErrors(error.errors);
            } else {
                setErrors({ general: error.message });
            }
        },
    });

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setErrors({});

        // Basic validation
        if (!formData.email || !formData.password || !formData.alias || !formData.realName?.trim()) {
            setErrors({ general: 'Please fill in all required fields' });
            return;
        }

        signupMutation.mutate(formData);
    };

    const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setFormData({
            ...formData,
            [e.target.name]: e.target.value,
        });
    };

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            <div className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow" style={{ border: '1px solid var(--border-subtle)' }}>
                {/* Back Button */}
                <button
                    onClick={() => navigate('/')}
                    className="flex items-center theme-text-sec hover:opacity-70 mb-6"
                >
                    <ArrowLeft className="w-5 h-5" />
                </button>

                {/* Header */}
                <h1 className="text-2xl font-bold theme-text mb-8">Create Account</h1>

                {/* Error Message */}
                {errors.general && (
                    <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                        {errors.general}
                    </div>
                )}

                <GoogleSignInButton onError={(msg) => setErrors({ general: msg })} />

                <div className="flex items-center gap-3 my-5">
                    <div className="flex-1 h-px" style={{ background: 'var(--border-subtle)' }} />
                    <span className="text-xs theme-text-mut">or sign up with email</span>
                    <div className="flex-1 h-px" style={{ background: 'var(--border-subtle)' }} />
                </div>

                {/* Form */}
                <form onSubmit={handleSubmit} className="space-y-5">
                    <Input
                        label="Email"
                        type="email"
                        name="email"
                        placeholder="Enter your email"
                        icon={<Mail size={20} />}
                        value={formData.email}
                        onChange={handleChange}
                        error={errors.email}
                        required
                    />

                    <Input
                        label="Password"
                        type="password"
                        name="password"
                        placeholder="Create a password"
                        icon={<Lock size={20} />}
                        value={formData.password}
                        onChange={handleChange}
                        error={errors.password}
                        showPasswordToggle
                        required
                    />

                    <Input
                        label="Alias/Username"
                        type="text"
                        name="alias"
                        placeholder="Enter unique alias"
                        icon={<AtSign size={20} />}
                        value={formData.alias}
                        onChange={handleChange}
                        error={errors.alias}
                        required
                    />

                    <Input
                        label="Real Name"
                        type="text"
                        name="realName"
                        placeholder="Your full name"
                        icon={<User size={20} />}
                        value={formData.realName}
                        onChange={handleChange}
                        error={errors.realName}
                        required
                    />

                    {/* Account Type Toggle */}
                    <div className="rounded-xl p-4" style={{ background: 'var(--badge-bg)', border: '1px solid var(--badge-border)' }}>
                        <label className="flex items-center justify-between cursor-pointer mb-2">
                            <span className="font-medium theme-text">Register as Company?</span>
                            <div className="relative inline-block w-12 h-6 align-middle select-none transition duration-200 ease-in">
                                <input
                                    type="checkbox"
                                    name="isCompany"
                                    id="accountTypeToggle"
                                    checked={formData.accountType === 'COMPANY'}
                                    onChange={(e) => setFormData({
                                        ...formData,
                                        accountType: e.target.checked ? 'COMPANY' : 'INDIVIDUAL',
                                        marketingCategory: e.target.checked ? 'TECH' : undefined
                                    })}
                                    className="toggle-checkbox absolute block w-6 h-6 rounded-full bg-white border-4 appearance-none cursor-pointer"
                                    style={{ right: formData.accountType === 'COMPANY' ? '0' : '50%' }}
                                />
                                <label
                                    htmlFor="accountTypeToggle"
                                    className={`toggle-label block overflow-hidden h-6 rounded-full cursor-pointer ${formData.accountType === 'COMPANY' ? 'bg-primary-purple' : 'bg-gray-300'}`}
                                ></label>
                            </div>
                        </label>
                        {formData.accountType === 'COMPANY' && (
                            <p className="text-xs theme-text-sec">Companies can create Marketing posts (1 per day).</p>
                        )}
                    </div>

                    {/* Marketing Category (Only for Company) */}
                    {formData.accountType === 'COMPANY' && (
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2">Marketing Category</label>
                            <select
                                name="marketingCategory"
                                value={formData.marketingCategory}
                                onChange={(e) => setFormData({ ...formData, marketingCategory: e.target.value })}
                                className="w-full px-4 py-3 rounded-lg theme-input"
                                style={{ border: '1px solid var(--border-subtle)' }}
                            >
                                <option value="TECH">Technology</option>
                                <option value="FASHION">Fashion</option>
                                <option value="FOOD">Food & Beverage</option>
                                <option value="ENTERTAINMENT">Entertainment</option>
                                <option value="SPORTS">Sports</option>
                                <option value="NEWS">News</option>
                            </select>
                        </div>
                    )}

                    <Button
                        type="submit"
                        variant="primary"
                        size="lg"
                        className="w-full"
                        loading={signupMutation.isPending}
                    >
                        Continue
                    </Button>
                </form>

                {/* Login Link */}
                <p className="mt-6 text-center text-sm theme-text-sec">
                    Already have account?{' '}
                    <Link to="/login" className="font-semibold hover:underline" style={{ color: 'var(--accent)' }}>
                        Login
                    </Link>
                </p>
            </div>
        </div>
    );
};
