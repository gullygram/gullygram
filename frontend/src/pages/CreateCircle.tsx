import React, { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Users, FileText, Globe, Lock, IndianRupee, Sparkles, Gift, CreditCard, MessageCircle, Landmark } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { CreateCircleRequest } from '@/types/circle';
import { useToastStore } from '@/store/toastStore';
import { useThemeStore } from '@/store/themeStore';

export const CreateCircle: React.FC = () => {
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';

    const [isPaid, setIsPaid] = useState(false);
    const [formData, setFormData] = useState<CreateCircleRequest>({
        name: '',
        description: '',
        isPublic: true,
        pricePerMonth: 0,
        lat: 0,
        lon: 0,
        trialSessionsAllowed: 1,
        coachWhatsappNumber: '',
        coachBankAccountHolder: '',
        coachBankAccountNumber: '',
        coachBankIfsc: '',
        communityInviteUrl: '',
    });

    const createMutation = useMutation({
        mutationFn: circleService.createCircle,
        onSuccess: (circle) => {
            addToast({ type: 'success', message: 'Circle created successfully!' });
            navigate(`/circles/${circle.id}`);
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.message || 'Failed to create circle' });
        },
    });

    React.useEffect(() => {
        if (navigator.geolocation) {
            navigator.geolocation.getCurrentPosition(
                (position) => {
                    setFormData((prev) => ({
                        ...prev,
                        lat: position.coords.latitude,
                        lon: position.coords.longitude,
                    }));
                },
                () => {
                    setFormData((prev) => ({ ...prev, lat: 12.9716, lon: 77.5946 }));
                }
            );
        } else {
            setFormData((prev) => ({ ...prev, lat: 12.9716, lon: 77.5946 }));
        }
    }, []);

    const handleChange = (e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => {
        const { name, value } = e.target;
        setFormData((prev) => ({
            ...prev,
            [name]: name === 'pricePerMonth' ? parseFloat(value) || 0 : value,
        }));
    };

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();

        if (!isPaid) {
            createMutation.mutate({
                name: formData.name,
                description: formData.description,
                isPublic: formData.isPublic,
                pricePerMonth: 0,
                lat: formData.lat,
                lon: formData.lon,
                communityInviteUrl: formData.communityInviteUrl || undefined,
            });
            return;
        }

        if (!formData.pricePerMonth || formData.pricePerMonth <= 0) {
            addToast({ type: 'error', message: 'Set a monthly price for a paid circle' });
            return;
        }
        if (!formData.coachWhatsappNumber?.trim()) {
            addToast({ type: 'error', message: 'Add your WhatsApp number so trial members can reach you' });
            return;
        }
        if (!formData.coachBankAccountNumber?.trim() || !formData.coachBankIfsc?.trim()) {
            addToast({ type: 'error', message: 'Add bank payout details (account number + IFSC)' });
            return;
        }
        createMutation.mutate(formData);
    };

    const inputStyle: React.CSSProperties = {
        backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'var(--bg-hover)',
        color: 'var(--text-primary)',
        border: '1px solid var(--border-subtle)',
        outline: 'none',
        width: '100%',
        padding: '12px 16px',
        borderRadius: '10px',
        fontSize: '14px',
        transition: 'border-color 0.15s',
    };

    const labelStyle: React.CSSProperties = {
        display: 'flex',
        alignItems: 'center',
        gap: '8px',
        fontSize: '13px',
        fontWeight: 600,
        color: 'var(--text-primary)',
        marginBottom: '8px',
    };

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>

            {/* ── Hero Header ── */}
            <div style={{
                background: isDark
                    ? 'linear-gradient(to bottom right, #1a0f04, #100a1e, var(--bg-base))'
                    : 'linear-gradient(to bottom right, #EFF4FF, #F0F9FF, var(--bg-base))',
                borderBottom: '1px solid var(--border-subtle)',
                padding: '24px 16px 20px',
            }}>
                <div className="max-w-2xl mx-auto">
                    <button
                        onClick={() => navigate('/dashboard')}
                        className="flex items-center gap-2 mb-4 text-sm font-medium transition-opacity hover:opacity-70"
                        style={{ color: 'var(--text-muted)' }}
                    >
                        <ArrowLeft size={18} />
                        Back
                    </button>
                    <h1 className="text-2xl font-black tracking-tight mb-1" style={{ color: 'var(--text-primary)' }}>
                        Create a Circle
                    </h1>
                    <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
                        Start a persistent coordination group
                    </p>
                </div>
            </div>

            {/* ── Form ── */}
            <div className="max-w-2xl mx-auto px-4 py-6">
                <div
                    className="rounded-2xl p-6"
                    style={{
                        backgroundColor: 'var(--bg-surface)',
                        border: '1px solid var(--border-subtle)',
                    }}
                >
                    <form onSubmit={handleSubmit} className="space-y-6">

                        {/* Circle Name */}
                        <div>
                            <label style={labelStyle}>
                                <Users size={15} style={{ color: 'var(--accent)' }} />
                                Circle Name *
                            </label>
                            <input
                                type="text"
                                name="name"
                                value={formData.name}
                                onChange={handleChange}
                                placeholder="e.g., Whitefield Badminton Club"
                                required
                                maxLength={100}
                                style={inputStyle}
                                onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                            />
                        </div>

                        {/* Description */}
                        <div>
                            <label style={labelStyle}>
                                <FileText size={15} style={{ color: 'var(--accent)' }} />
                                Description *
                            </label>
                            <textarea
                                name="description"
                                value={formData.description}
                                onChange={handleChange}
                                placeholder="What's this circle about? Who should join?"
                                required
                                rows={4}
                                maxLength={500}
                                style={{ ...inputStyle, resize: 'none' }}
                                onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                            />
                            <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                {formData.description.length}/500
                            </p>
                        </div>

                        {/* Visibility */}
                        <div>
                            <label style={labelStyle}>
                                <Globe size={15} style={{ color: 'var(--accent)' }} />
                                Visibility
                            </label>
                            <div className="grid grid-cols-2 gap-3">
                                {/* Public */}
                                <button
                                    type="button"
                                    onClick={() => setFormData({ ...formData, isPublic: true })}
                                    className="flex items-center gap-3 p-4 rounded-xl transition-all active:scale-[0.98]"
                                    style={{
                                        border: formData.isPublic
                                            ? '2px solid var(--accent)'
                                            : '1px solid var(--border-subtle)',
                                        backgroundColor: formData.isPublic
                                            ? 'var(--badge-bg)'
                                            : isDark ? 'rgba(255,255,255,0.03)' : 'var(--bg-hover)',
                                    }}
                                >
                                    <Globe
                                        size={20}
                                        style={{ color: formData.isPublic ? 'var(--accent)' : 'var(--text-muted)', flexShrink: 0 }}
                                    />
                                    <div className="text-left">
                                        <div
                                            className="text-sm font-bold"
                                            style={{ color: formData.isPublic ? 'var(--accent)' : 'var(--text-primary)' }}
                                        >
                                            Public
                                        </div>
                                        <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                            Anyone can discover
                                        </div>
                                    </div>
                                </button>

                                {/* Private */}
                                <button
                                    type="button"
                                    onClick={() => setFormData({ ...formData, isPublic: false })}
                                    className="flex items-center gap-3 p-4 rounded-xl transition-all active:scale-[0.98]"
                                    style={{
                                        border: !formData.isPublic
                                            ? '2px solid var(--accent)'
                                            : '1px solid var(--border-subtle)',
                                        backgroundColor: !formData.isPublic
                                            ? 'var(--badge-bg)'
                                            : isDark ? 'rgba(255,255,255,0.03)' : 'var(--bg-hover)',
                                    }}
                                >
                                    <Lock
                                        size={20}
                                        style={{ color: !formData.isPublic ? 'var(--accent)' : 'var(--text-muted)', flexShrink: 0 }}
                                    />
                                    <div className="text-left">
                                        <div
                                            className="text-sm font-bold"
                                            style={{ color: !formData.isPublic ? 'var(--accent)' : 'var(--text-primary)' }}
                                        >
                                            Private
                                        </div>
                                        <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                            Invite-only
                                        </div>
                                    </div>
                                </button>
                            </div>
                        </div>

                        {/* Circle Type — Free / Paid */}
                        <div>
                            <label style={labelStyle}>
                                <IndianRupee size={15} style={{ color: 'var(--accent)' }} />
                                Circle Type
                            </label>
                            <div className="grid grid-cols-2 gap-3">
                                {/* Free */}
                                <button
                                    type="button"
                                    onClick={() => { setIsPaid(false); setFormData({ ...formData, pricePerMonth: 0 }); }}
                                    className="flex items-center gap-3 p-4 rounded-xl transition-all active:scale-[0.98]"
                                    style={{
                                        border: !isPaid ? '2px solid var(--accent)' : '1px solid var(--border-subtle)',
                                        backgroundColor: !isPaid
                                            ? 'var(--badge-bg)'
                                            : isDark ? 'rgba(255,255,255,0.03)' : 'var(--bg-hover)',
                                    }}
                                >
                                    <Gift size={20} style={{ color: !isPaid ? 'var(--accent)' : 'var(--text-muted)', flexShrink: 0 }} />
                                    <div className="text-left">
                                        <div className="text-sm font-bold" style={{ color: !isPaid ? 'var(--accent)' : 'var(--text-primary)' }}>
                                            Free
                                        </div>
                                        <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                            No payment, open join
                                        </div>
                                    </div>
                                </button>

                                {/* Paid */}
                                <button
                                    type="button"
                                    onClick={() => setIsPaid(true)}
                                    className="flex items-center gap-3 p-4 rounded-xl transition-all active:scale-[0.98]"
                                    style={{
                                        border: isPaid ? '2px solid var(--accent)' : '1px solid var(--border-subtle)',
                                        backgroundColor: isPaid
                                            ? 'var(--badge-bg)'
                                            : isDark ? 'rgba(255,255,255,0.03)' : 'var(--bg-hover)',
                                    }}
                                >
                                    <CreditCard size={20} style={{ color: isPaid ? 'var(--accent)' : 'var(--text-muted)', flexShrink: 0 }} />
                                    <div className="text-left">
                                        <div className="text-sm font-bold" style={{ color: isPaid ? 'var(--accent)' : 'var(--text-primary)' }}>
                                            Paid
                                        </div>
                                        <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                            Trial, then ₹/month
                                        </div>
                                    </div>
                                </button>
                            </div>
                        </div>

                        {/* Paid-circle config */}
                        {isPaid && (
                            <div
                                className="space-y-5 rounded-xl p-4"
                                style={{
                                    backgroundColor: 'var(--badge-bg)',
                                    border: '1px solid var(--border-subtle)',
                                }}
                            >
                                {/* Monthly price */}
                                <div>
                                    <label style={labelStyle}>
                                        <IndianRupee size={15} style={{ color: 'var(--accent)' }} />
                                        Monthly Price *
                                    </label>
                                    <div className="flex items-center gap-2">
                                        <span className="text-base font-medium" style={{ color: 'var(--text-secondary)' }}>₹</span>
                                        <input
                                            type="number"
                                            name="pricePerMonth"
                                            value={formData.pricePerMonth || ''}
                                            onChange={handleChange}
                                            min="1"
                                            placeholder="500"
                                            style={{ ...inputStyle, width: '120px' }}
                                            onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                            onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                        />
                                        <span className="text-sm" style={{ color: 'var(--text-secondary)' }}>/month</span>
                                    </div>
                                </div>

                                {/* Trial sessions */}
                                <div>
                                    <label style={labelStyle}>
                                        <Gift size={15} style={{ color: 'var(--accent)' }} />
                                        Free Trial Sessions
                                    </label>
                                    <select
                                        name="trialSessionsAllowed"
                                        value={formData.trialSessionsAllowed}
                                        onChange={(e) => setFormData({ ...formData, trialSessionsAllowed: parseInt(e.target.value, 10) })}
                                        style={{ ...inputStyle, cursor: 'pointer' }}
                                    >
                                        <option value={0}>No trial — pay to join</option>
                                        <option value={1}>1 free session</option>
                                        <option value={2}>2 free sessions</option>
                                        <option value={3}>3 free sessions</option>
                                    </select>
                                    <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                        New members try this many sessions before paying
                                    </p>
                                </div>

                                {/* Coach WhatsApp */}
                                <div>
                                    <label style={labelStyle}>
                                        <MessageCircle size={15} style={{ color: 'var(--accent)' }} />
                                        Your WhatsApp Number *
                                    </label>
                                    <input
                                        type="tel"
                                        name="coachWhatsappNumber"
                                        value={formData.coachWhatsappNumber}
                                        onChange={handleChange}
                                        placeholder="+91 9XXXXXXXXX"
                                        style={inputStyle}
                                        onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                        onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                    />
                                    <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                        Trial members DM you here with questions
                                    </p>
                                </div>

                                {/* Community invite URL */}
                                <div>
                                    <label style={labelStyle}>
                                        <Users size={15} style={{ color: 'var(--accent)' }} />
                                        WhatsApp Community Link
                                    </label>
                                    <input
                                        type="url"
                                        name="communityInviteUrl"
                                        value={formData.communityInviteUrl}
                                        onChange={handleChange}
                                        placeholder="https://chat.whatsapp.com/..."
                                        style={inputStyle}
                                        onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                        onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                    />
                                    <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                        Unlocks for members only after they pay
                                    </p>
                                </div>

                                {/* Bank payout */}
                                <div>
                                    <label style={labelStyle}>
                                        <Landmark size={15} style={{ color: 'var(--accent)' }} />
                                        Payout Bank Details *
                                    </label>
                                    <div className="space-y-2">
                                        <input
                                            type="text"
                                            name="coachBankAccountHolder"
                                            value={formData.coachBankAccountHolder}
                                            onChange={handleChange}
                                            placeholder="Account holder name"
                                            style={inputStyle}
                                            onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                            onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                        />
                                        <input
                                            type="text"
                                            name="coachBankAccountNumber"
                                            value={formData.coachBankAccountNumber}
                                            onChange={handleChange}
                                            placeholder="Account number"
                                            style={inputStyle}
                                            onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                            onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                        />
                                        <input
                                            type="text"
                                            name="coachBankIfsc"
                                            value={formData.coachBankIfsc}
                                            onChange={handleChange}
                                            placeholder="IFSC code"
                                            style={inputStyle}
                                            onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                            onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                        />
                                    </div>
                                    <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                        We pay out 70% of collected fees here each month
                                    </p>
                                </div>
                            </div>
                        )}

                        {/* Submit */}
                        <button
                            type="submit"
                            disabled={createMutation.isPending}
                            className="w-full py-4 rounded-xl font-bold text-base transition-all active:scale-[0.98] disabled:opacity-50 flex items-center justify-center gap-2"
                            style={{
                                backgroundColor: 'var(--accent)',
                                color: 'white',
                                boxShadow: isDark
                                    ? '0 4px 18px rgba(139,92,246,0.35)'
                                    : '0 4px 18px rgba(59,130,246,0.3)',
                            }}
                        >
                            {createMutation.isPending ? (
                                <>
                                    <div className="w-5 h-5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                                    Creating...
                                </>
                            ) : (
                                <>
                                    <Sparkles size={20} />
                                    Create Circle
                                </>
                            )}
                        </button>
                    </form>
                </div>
            </div>
        </div>
    );
};
