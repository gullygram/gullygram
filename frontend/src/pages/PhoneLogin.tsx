import React, { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { ArrowLeft, Phone, KeyRound } from 'lucide-react';
import { ConfirmationResult } from 'firebase/auth';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { sendPhoneOtp, confirmPhoneOtp } from '@/services/firebaseAuth';
import { authService } from '@/services/authService';
import { useAuthStore } from '@/store/authStore';

type Step = 'phone' | 'otp';

export const PhoneLogin: React.FC = () => {
    const navigate = useNavigate();
    const { login } = useAuthStore();

    const [step, setStep] = useState<Step>('phone');
    const [phone, setPhone] = useState('');
    const [otp, setOtp] = useState('');
    const [confirmation, setConfirmation] = useState<ConfirmationResult | null>(null);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    const handleSendOtp = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!phone.trim()) { setError('Phone number is required'); return; }

        setLoading(true);
        try {
            const result = await sendPhoneOtp(phone.trim());
            setConfirmation(result);
            setStep('otp');
        } catch (err: any) {
            setError(err.message || 'Failed to send OTP. Check the phone number and try again.');
        } finally {
            setLoading(false);
        }
    };

    const handleVerifyOtp = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        if (!otp.trim()) { setError('Please enter the OTP'); return; }
        if (!confirmation) return;

        setLoading(true);
        try {
            const idToken = await confirmPhoneOtp(confirmation, otp.trim());
            const authData = await authService.loginWithFirebaseToken(idToken);
            login(authData as any);
            const redirect = localStorage.getItem('postAuthRedirect');
            if (redirect) {
                localStorage.removeItem('postAuthRedirect');
                navigate(redirect);
            } else {
                navigate('/profile');
            }
        } catch (err: any) {
            setError(err.message || 'Invalid OTP. Please try again.');
        } finally {
            setLoading(false);
        }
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
                    onClick={() => step === 'otp' ? setStep('phone') : navigate('/login')}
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

                {step === 'phone' ? (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Login with phone</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            We'll send a one-time code to your number via SMS.
                        </p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleSendOtp} className="space-y-5">
                            <Input
                                label="Phone number"
                                type="tel"
                                name="phone"
                                placeholder="+91 98765 43210"
                                icon={<Phone size={20} />}
                                value={phone}
                                onChange={(e) => setPhone(e.target.value)}
                                required
                            />

                            <Button
                                type="submit"
                                variant="primary"
                                size="lg"
                                className="w-full"
                                loading={loading}
                            >
                                Send OTP
                            </Button>
                        </form>

                        <p className="mt-6 text-center text-sm theme-text-sec">
                            Prefer email?{' '}
                            <Link to="/login" className="font-semibold hover:underline" style={{ color: 'var(--accent)' }}>
                                Login with email
                            </Link>
                        </p>
                    </>
                ) : (
                    <>
                        <h1 className="text-2xl font-bold theme-text mb-1">Enter the code</h1>
                        <p className="theme-text-sec text-sm mb-8">
                            We sent a code to <span className="font-medium theme-text">{phone}</span>.
                        </p>

                        {error && (
                            <div className="mb-4 p-3 bg-red-500/10 border border-red-500/30 rounded-lg text-red-400 text-sm">
                                {error}
                            </div>
                        )}

                        <form onSubmit={handleVerifyOtp} className="space-y-5">
                            <Input
                                label="One-time code"
                                type="text"
                                name="otp"
                                placeholder="123456"
                                icon={<KeyRound size={20} />}
                                value={otp}
                                onChange={(e) => setOtp(e.target.value)}
                                maxLength={6}
                                required
                            />

                            <Button
                                type="submit"
                                variant="primary"
                                size="lg"
                                className="w-full"
                                loading={loading}
                            >
                                Verify & Login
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
            </div>
        </div>
    );
};
