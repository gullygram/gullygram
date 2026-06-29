import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Plus, Search, TrendingUp, Globe, Lock, Users, Crown, Flame, CalendarDays, Building2 } from 'lucide-react';
import { circleService } from '@/services/circleService';
import { profileService } from '@/services/profileService';
import { useThemeStore } from '@/store/themeStore';
import type { Circle } from '@/types/circle';

export const DashboardHub: React.FC = () => {
    const navigate = useNavigate();
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';
    const [activeTab, setActiveTab] = useState<'circles' | 'huddles'>('circles');

    const { data: circles, isLoading: circlesLoading } = useQuery({
        queryKey: ['myCircles'],
        queryFn: () => circleService.getMyCircles(),
    });

    const { data: profileData } = useQuery({
        queryKey: ['profile'],
        queryFn: profileService.getProfile,
    });
    const streakCount = profileData?.streakCount ?? 0;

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
                <div className="max-w-2xl mx-auto flex items-start justify-between gap-3">
                    <div>
                        <h1 className="text-2xl font-black tracking-tight mb-1" style={{ color: 'var(--text-primary)' }}>
                            My Hub
                        </h1>
                        <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
                            Your coordination center
                        </p>
                    </div>
                    {streakCount > 0 && (
                        <div
                            onClick={() => navigate('/profile')}
                            className="flex items-center gap-1.5 px-3 py-1.5 rounded-full cursor-pointer shrink-0"
                            style={{
                                backgroundColor: 'rgba(249,115,22,0.1)',
                                border: '1px solid rgba(249,115,22,0.3)',
                                color: '#F97316',
                            }}
                            title={`${streakCount} day streak`}
                        >
                            <Flame size={14} fill="currentColor" />
                            <span className="text-sm font-bold">{streakCount}</span>
                            <span className="text-[10px] font-semibold uppercase tracking-wide">day streak</span>
                        </div>
                    )}
                </div>
            </div>

            {/* ── Tabs ── */}
            <div className="sticky top-0 z-10" style={{
                backgroundColor: 'var(--bg-surface)',
                borderBottom: '1px solid var(--border-subtle)',
            }}>
                <div className="max-w-2xl mx-auto flex">
                    {(['circles', 'huddles'] as const).map((tab) => (
                        <button
                            key={tab}
                            onClick={() => setActiveTab(tab)}
                            className="flex-1 py-4 text-center font-semibold transition-colors"
                            style={{
                                color: activeTab === tab ? 'var(--accent)' : 'var(--text-muted)',
                                borderBottom: activeTab === tab
                                    ? '2px solid var(--accent)'
                                    : '2px solid transparent',
                                backgroundColor: 'transparent',
                            }}
                        >
                            {tab === 'circles' ? 'My Circles' : 'Upcoming Huddles'}
                        </button>
                    ))}
                </div>
            </div>

            {/* ── Content ── */}
            <div className="max-w-2xl mx-auto p-4 space-y-3">

                {activeTab === 'circles' && (
                    <>
                        {/* Action Buttons */}
                        <button
                            onClick={() => navigate('/circles/create')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                backgroundColor: 'var(--accent)',
                                color: 'white',
                                boxShadow: isDark
                                    ? '0 4px 14px rgba(139,92,246,0.3)'
                                    : '0 4px 14px rgba(59,130,246,0.25)',
                            }}
                        >
                            <Plus size={20} />
                            Create New Circle
                        </button>

                        <button
                            onClick={() => navigate('/society/new')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                background: 'linear-gradient(135deg,#63c2ff,#2da8ff)',
                                color: '#04111f',
                            }}
                        >
                            <Building2 size={20} />
                            Add your society
                        </button>

                        <button
                            onClick={() => navigate('/coach/today')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                backgroundColor: 'var(--bg-card)',
                                color: 'var(--text-primary)',
                                border: '1px solid var(--border-accent)',
                            }}
                        >
                            <CalendarDays size={20} style={{ color: 'var(--accent)' }} />
                            Today's Classes
                        </button>

                        <button
                            onClick={() => navigate('/academy')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                backgroundColor: 'var(--bg-card)',
                                color: 'var(--text-primary)',
                                border: '1px solid var(--border-accent)',
                            }}
                        >
                            <Crown size={20} style={{ color: 'var(--accent)' }} />
                            For Coaches
                        </button>

                        <button
                            onClick={() => navigate('/my-kids')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                backgroundColor: 'var(--bg-card)',
                                color: 'var(--text-primary)',
                                border: '1px solid var(--border-accent)',
                            }}
                        >
                            <Users size={20} style={{ color: 'var(--accent)' }} />
                            For Parents · My Kids
                        </button>

                        <button
                            onClick={() => navigate('/circles/discover')}
                            className="w-full flex items-center justify-center gap-2 py-4 rounded-xl font-bold transition-all active:scale-[0.98]"
                            style={{
                                backgroundColor: 'var(--badge-bg)',
                                color: 'var(--accent)',
                                border: '1px solid var(--badge-border)',
                            }}
                        >
                            <Search size={20} />
                            Discover Circles Nearby
                        </button>

                        {/* Circles List */}
                        {circlesLoading ? (
                            <div className="space-y-3 pt-2">
                                {[1, 2, 3].map((i) => (
                                    <div
                                        key={i}
                                        className="animate-pulse h-28 rounded-xl"
                                        style={{ backgroundColor: 'var(--bg-surface)' }}
                                    />
                                ))}
                            </div>
                        ) : circles && circles.length > 0 ? (
                            <div className="space-y-3 pt-2">
                                {circles.map((circle) => (
                                    <CircleCard key={circle.id} circle={circle} isDark={isDark} />
                                ))}
                            </div>
                        ) : (
                            <div
                                className="text-center py-16 rounded-xl mt-2"
                                style={{ border: '1px dashed var(--border-subtle)' }}
                            >
                                <p className="text-lg font-semibold mb-1" style={{ color: 'var(--text-primary)' }}>
                                    No circles yet
                                </p>
                                <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
                                    Create or join a circle to get started
                                </p>
                            </div>
                        )}
                    </>
                )}

                {activeTab === 'huddles' && (
                    <div className="text-center py-16 rounded-xl mt-2" style={{ border: '1px dashed var(--border-subtle)' }}>
                        <TrendingUp
                            size={48}
                            className="mx-auto mb-4 opacity-40"
                            style={{ color: 'var(--accent)' }}
                        />
                        <p className="text-lg font-semibold mb-1" style={{ color: 'var(--text-primary)' }}>
                            Upcoming Huddles
                        </p>
                        <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
                            Your upcoming huddles will appear here
                        </p>
                    </div>
                )}
            </div>
        </div>
    );
};

// ── Circle Card ──────────────────────────────────────────────────────────────
const CircleCard: React.FC<{ circle: Circle; isDark: boolean }> = ({ circle, isDark }) => {
    const navigate = useNavigate();

    const roleBadge = circle.userRole === 'OWNER'
        ? { label: '👑 Owner', color: '#FBBF24', bg: 'rgba(251,191,36,0.1)', border: 'rgba(251,191,36,0.2)' }
        : circle.userRole === 'ADMIN'
            ? { label: '🛡 Admin', color: '#60A5FA', bg: 'rgba(96,165,250,0.1)', border: 'rgba(96,165,250,0.2)' }
            : circle.isMember
                ? { label: '✓ Member', color: '#10B981', bg: 'rgba(16,185,129,0.1)', border: 'rgba(16,185,129,0.2)' }
                : null;

    return (
        <div
            onClick={() => navigate(`/circles/${circle.id}`)}
            className="rounded-xl p-4 cursor-pointer transition-all active:scale-[0.99]"
            style={{
                backgroundColor: isDark ? 'rgba(26, 26, 46, 0.5)' : 'var(--bg-card)',
                border: '1px solid var(--border-subtle)',
            }}
            onMouseEnter={(e) => (e.currentTarget.style.borderColor = 'var(--accent)')}
            onMouseLeave={(e) => (e.currentTarget.style.borderColor = 'var(--border-subtle)')}
        >
            <div className="flex items-start gap-3">
                {/* Circle avatar */}
                <div
                    className="w-11 h-11 rounded-xl flex items-center justify-center text-xl shrink-0"
                    style={{ backgroundColor: 'var(--badge-bg)' }}
                >
                    🔵
                </div>

                <div className="flex-1 min-w-0">
                    {/* Name + visibility */}
                    <div className="flex items-center gap-2 mb-0.5 flex-wrap">
                        <h3
                            className="text-base font-bold truncate"
                            style={{ color: 'var(--text-primary)' }}
                        >
                            {circle.name}
                        </h3>
                        <span
                            className="flex items-center gap-0.5 text-[10px] font-semibold px-2 py-0.5 rounded-full shrink-0"
                            style={{
                                color: circle.isPublic ? '#10B981' : '#F97316',
                                backgroundColor: circle.isPublic ? 'rgba(16,185,129,0.1)' : 'rgba(249,115,22,0.1)',
                                border: `1px solid ${circle.isPublic ? 'rgba(16,185,129,0.2)' : 'rgba(249,115,22,0.2)'}`,
                            }}
                        >
                            {circle.isPublic ? <Globe size={9} /> : <Lock size={9} />}
                            &nbsp;{circle.isPublic ? 'Public' : 'Private'}
                        </span>
                    </div>

                    {/* Description */}
                    <p
                        className="text-sm line-clamp-2 mb-2"
                        style={{ color: 'var(--text-muted)' }}
                    >
                        {circle.description}
                    </p>

                    {/* Footer meta */}
                    <div className="flex items-center gap-3 flex-wrap">
                        <span
                            className="flex items-center gap-1 text-xs"
                            style={{ color: 'var(--text-secondary)' }}
                        >
                            <Users size={11} />
                            {circle.memberCount ?? '—'} members
                        </span>

                        {circle.pricePerMonth > 0 && (
                            <span
                                className="text-xs font-semibold"
                                style={{ color: 'var(--accent)' }}
                            >
                                ₹{circle.pricePerMonth}/mo
                            </span>
                        )}

                        {roleBadge && (
                            <span
                                className="text-[10px] font-bold px-2 py-0.5 rounded-full"
                                style={{
                                    color: roleBadge.color,
                                    backgroundColor: roleBadge.bg,
                                    border: `1px solid ${roleBadge.border}`,
                                }}
                            >
                                {roleBadge.label}
                            </span>
                        )}
                    </div>
                </div>

                {/* Chevron */}
                <Crown
                    size={14}
                    className="shrink-0 mt-1 opacity-20"
                    style={{ color: 'var(--text-muted)' }}
                />
            </div>
        </div>
    );
};
