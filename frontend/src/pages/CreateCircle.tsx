import React, { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Users, FileText, Globe, Lock, IndianRupee, Sparkles } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { CreateCircleRequest } from '@/types/circle';
import { useToastStore } from '@/store/toastStore';
import { useThemeStore } from '@/store/themeStore';

export const CreateCircle: React.FC = () => {
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';

    const [formData, setFormData] = useState<CreateCircleRequest>({
        name: '',
        description: '',
        isPublic: true,
        pricePerMonth: 0,
        lat: 0,
        lon: 0,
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

                        {/* Monthly Subscription */}
                        <div>
                            <label style={labelStyle}>
                                <IndianRupee size={15} style={{ color: 'var(--accent)' }} />
                                Monthly Subscription
                                <span className="text-xs font-normal" style={{ color: 'var(--text-muted)' }}>(optional)</span>
                            </label>
                            <div className="flex items-center gap-2">
                                <span className="text-base font-medium" style={{ color: 'var(--text-secondary)' }}>₹</span>
                                <input
                                    type="number"
                                    name="pricePerMonth"
                                    value={formData.pricePerMonth}
                                    onChange={handleChange}
                                    min="0"
                                    placeholder="0"
                                    style={{ ...inputStyle, width: '120px' }}
                                    onFocus={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
                                    onBlur={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
                                />
                                <span className="text-sm" style={{ color: 'var(--text-secondary)' }}>/month</span>
                            </div>
                            <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                Set to 0 for a free circle
                            </p>
                        </div>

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
