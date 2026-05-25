import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Phone, KeyRound, AtSign, User } from 'lucide-react';
import { ConfirmationResult } from 'firebase/auth';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { sendPhoneOtp, confirmPhoneOtp } from '@/services/firebaseAuth';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';

type Step = 'phone' | 'otp' | 'alias';

export const PhoneSignup: React.FC = () => {
    const navigate = useNavigate();
    const { login } = useAuthStore();

    const [step, setStep] = useState<Step>('phone');
    const [phone, setPhone] = useState('');
    const [otp, setOtp] = useState('');
    const [alias, setAlias] = useState('');
    const [realName, setRealName] = useState('');
    const [confirmation, setConfirmation] = useState<ConfirmationResult | null>(null);
    const [idToken, setIdToken] = useState('');
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

    const applyServerErrors = (err: any, fallback: string) => {
        const next: Record<string, string> = {};
        if (err?.errors && typeof err.errors === 'object') {
            Object.assign(next, err.errors);
        }
        setFieldErrors(next);
        setError(err?.message && err.message !== 'Validation failed' ? err.message : (Object.keys(next).length ? 'Please fix the errors below.' : fallback));
    };

    const handleSendOtp = async (e: React.FormEvent) => {
        e.preventDefault();
        setError(''); setFieldErrors({});
        if (!phone.trim()) { setFieldErrors({ phone: 'Phone number is required' }); setError('Please fix the errors below.'); return; }
        if (!/^\+?[1-9]\d{9,14}$/.test(phone.trim())) {
            setFieldErrors({ phone: 'Enter a valid phone number (e.g. +919876543210)' });
            setError('Please fix the errors below.');
            return;
        }

        setLoading(true);
        try {
            const result = await sendPhoneOtp(phone.trim());
            setConfirmation(result);
            setStep('otp');
        } catch (err: any) {
            applyServerErrors(err, 'Failed to send OTP. Check the phone number and try again.');
        } finally {
            setLoading(false);
        }
    };

    const handleVerifyOtp = async (e: React.FormEvent) => {
        e.preventDefault();
        setError(''); setFieldErrors({});
        if (!otp.trim()) { setFieldErrors({ otp: 'Please enter the OTP' }); setError('Please fix the errors below.'); return; }
        if (!/^\d{4,8}$/.test(otp.trim())) {
            setFieldErrors({ otp: 'OTP should be 4–8 digits' });
            setError('Please fix the errors below.');
            return;
        }
        if (!confirmation) return;

        setLoading(true);
        try {
            const token = await confirmPhoneOtp(confirmation, otp.trim());
            setIdToken(token);
            setStep('alias');
        } catch (err: any) {
            applyServerErrors(err, 'Invalid OTP. Please try again.');
        } finally {
            setLoading(false);
        }
    };

    const handleCreateAccount = async (e: React.FormEvent) => {
        e.preventDefault();
        setError(''); setFieldErrors({});
        const fe: Record<string, string> = {};
        if (!alias.trim()) fe.alias = 'Username is required';
        else if (alias.trim().length < 3 || alias.trim().length > 50) fe.alias = 'Username must be 3–50 characters';
        else if (!/^[a-zA-Z0-9_]+$/.test(alias.trim())) fe.alias = 'Username can only contain letters, numbers, and underscores';
        if (!realName.trim()) fe.realName = 'Real name is required';
        else if (realName.trim().length < 2) fe.realName = 'Real name must be at least 2 characters';
        if (Object.keys(fe).length) {
            setFieldErrors(fe);
            setError('Please fix the errors below.');
            return;
        }

        setLoading(true);
        try {
            const authData = await authService.signupWithFirebaseToken(
                idToken,
                alias.trim(),
                realName.trim()
            );
            // The /signup/phone route guard (PostAuthRedirect) handles navigation —
            // it honors any stashed deep link, so a share-link recipient lands back
            // on the huddle rather than onboarding.
            login(authData as any, true);
        } catch (err: any) {
            applyServerErrors(err, 'Could not create your account. Please try again.');
        } finally {
            setLoading(false);
        }
    };

    const handleBack = () => {
        if (step === 'otp') setStep('phone');
        else if (step === 'alias') setStep('otp');
        else navigate('/signup');
    };

    return (
        <div className="min-h-screen theme-bg flex items-center justify-center p-4 sm:p-6">
            {/* Invisible reCAPTCHA container — must exist in the DOM */}
            <div id="recaptcha-container" />

            <div
                className="max-w-md w-full rounded-2xl p-6 sm:p-8 animate-slide-up theme-surface theme-shadow"
                style={{ border: '1px solid var(--border-subtle)' }}
            >
                <button
                    onClick={handleBack}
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

                {(error || Object.keys(fieldErrors).length > 0) && (
                    <div
                        role="alert"
                        className="mb-4 mt-2 p-3 bg-red-500/10 border border-red-500/40 rounded-lg text-red-400 text-sm animate-shake"
                    >
                        <p className="font-semibold mb-1">
                            {error || 'Please fix the errors below.'}
                        </p>
                        {Object.keys(fieldErrors).length > 0 && (
                            <ul className="list-disc list-inside space-y-0.5 text-xs">
                                {Object.entries(fieldErrors).map(([k, v]) => (
                                    <li key={k}>{v}</li>
                                ))}
                            </ul>
                        )}
                    </div>
                )}

                {step === 'phone' && (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Sign up with phone</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            No email, no password — just your number. We'll send a one-time code.
                        </p>

                        <form onSubmit={handleSendOtp} className="space-y-5">
                            <Input
                                label="Phone number"
                                type="tel"
                                name="phone"
                                placeholder="+91 98765 43210"
                                icon={<Phone size={20} />}
                                value={phone}
                                onChange={(e) => { setPhone(e.target.value); if (fieldErrors.phone) setFieldErrors({}); }}
                                error={fieldErrors.phone}
                                required
                            />
                            <Button type="submit" variant="primary" size="lg" className="w-full" loading={loading}>
                                Send OTP
                            </Button>
                        </form>

                        <p className="mt-6 text-center text-sm theme-text-sec">
                            Prefer email?{' '}
                            <Link to="/signup" className="font-semibold hover:underline" style={{ color: 'var(--accent)' }}>
                                Sign up with email
                            </Link>
                        </p>
                    </>
                )}

                {step === 'otp' && (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Enter the code</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            We sent a code to <span className="font-medium theme-text">{phone}</span>.
                        </p>

                        <form onSubmit={handleVerifyOtp} className="space-y-5">
                            <Input
                                label="One-time code"
                                type="text"
                                name="otp"
                                placeholder="123456"
                                icon={<KeyRound size={20} />}
                                value={otp}
                                onChange={(e) => { setOtp(e.target.value); if (fieldErrors.otp) setFieldErrors({}); }}
                                error={fieldErrors.otp}
                                maxLength={6}
                                required
                            />
                            <Button type="submit" variant="primary" size="lg" className="w-full" loading={loading}>
                                Verify
                            </Button>
                        </form>

                        <p className="mt-4 text-center text-sm theme-text-sec">
                            Wrong number?{' '}
                            <button
                                type="button"
                                className="font-semibold hover:underline"
                                style={{ color: 'var(--accent)' }}
                                onClick={() => { setStep('phone'); setOtp(''); setError(''); }}
                            >
                                Change it
                            </button>
                        </p>
                    </>
                )}

                {step === 'alias' && (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Pick your name</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            This is how others in your circles will see you.
                        </p>

                        <form onSubmit={handleCreateAccount} className="space-y-5">
                            <Input
                                label="Alias/Username"
                                type="text"
                                name="alias"
                                placeholder="Enter unique alias"
                                icon={<AtSign size={20} />}
                                value={alias}
                                onChange={(e) => { setAlias(e.target.value); if (fieldErrors.alias) setFieldErrors((p) => { const n = { ...p }; delete n.alias; return n; }); }}
                                error={fieldErrors.alias}
                                required
                            />
                            <Input
                                label="Real Name"
                                type="text"
                                name="realName"
                                placeholder="Your full name"
                                icon={<User size={20} />}
                                value={realName}
                                onChange={(e) => { setRealName(e.target.value); if (fieldErrors.realName) setFieldErrors((p) => { const n = { ...p }; delete n.realName; return n; }); }}
                                error={fieldErrors.realName}
                                required
                            />
                            <Button type="submit" variant="primary" size="lg" className="w-full" loading={loading}>
                                Create account
                            </Button>
                        </form>
                    </>
                )}
            </div>
        </div>
    );
};
