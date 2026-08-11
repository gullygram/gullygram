import React, { useState } from 'react';
import { useThemeStore } from '@/store/themeStore';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate, useLocation } from 'react-router-dom';
import {
    ArrowLeft, Users, TrendingUp, Calendar, Plus,
    CheckCircle, Loader2, AlertCircle, Star, Lock, Globe, Crown, Image as ImageIcon,
    Megaphone, Send, X, Shield, Share2, Camera, Settings, Wallet, MessageCircle, Sparkles, Repeat, Route as RouteIcon, MapPin
} from 'lucide-react';
import { Share } from '@capacitor/share';
import { Capacitor } from '@capacitor/core';
import { circleService } from '@/services/circleService';
import { SubscriptionStatus } from '@/types/circle';
import { useRazorpay } from '@/hooks/useRazorpay';
import { useAuthStore } from '@/store/authStore';
import { useToastStore } from '@/store/toastStore';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { RecurringScheduleModal } from '@/components/huddles/RecurringScheduleModal';
import { RoutesModal } from '@/components/circles/RoutesModal';
import { FacilitiesModal } from '@/components/circles/FacilitiesModal';
import { AddChildModal } from '@/components/circles/AddChildModal';
import { CircleLeaderboard } from '@/components/circles/CircleLeaderboard';
import { ChallengeCard } from '@/components/circles/ChallengeCard';
import { WhatsAppShareButton, buildShareEntityUrl } from '@/components/share/WhatsAppShareButton';
import { huddleService } from '@/services/huddleService';
import { api } from '@/services/api';

export const CircleDetails: React.FC = () => {
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();
    const location = useLocation();
    const queryClient = useQueryClient();
    const { userId: currentUserId, alias, isAuthenticated } = useAuthStore();
    const { addToast } = useToastStore();
    const { initiatePayment } = useRazorpay();
    const [isPaying, setIsPaying] = useState(false);
    const [showCreateHuddle, setShowCreateHuddle] = useState(false);
    const [showRecurring, setShowRecurring] = useState(false);
    const [showRoutes, setShowRoutes] = useState(false);
    const [showFacilities, setShowFacilities] = useState(false);
    // A freshly-created batch lands here with this flag set (see CreateBatchModal) so
    // the coach can start adding kids immediately, instead of the busy circle page.
    const [showAddChild, setShowAddChild] = useState(!!(location.state as { openAddChild?: boolean } | null)?.openAddChild);
    const [showBroadcastModal, setShowBroadcastModal] = useState(false);
    const [broadcastContent, setBroadcastContent] = useState('');
    const [activeTab, setActiveTab] = useState<'announcements' | 'moments' | 'members' | 'leaderboard'>('announcements');
    const [momentCaption, setMomentCaption] = useState('');
    const [isMomentUploading, setIsMomentUploading] = useState(false);
    const [showPriceModal, setShowPriceModal] = useState(false);
    const [newPrice, setNewPrice] = useState<string>('');
    const [showInviteUrlModal, setShowInviteUrlModal] = useState(false);
    const [inviteUrlDraft, setInviteUrlDraft] = useState<string>('');

    const { data: circle, isLoading, isError } = useQuery({
        queryKey: ['circle', id],
        queryFn: () => circleService.getCircleById(id!),
        enabled: !!id,
    });

    // Fetch host profile by createdBy UUID. /people/{id} is auth-gated, so skip
    // for anonymous viewers to avoid the interceptor's 401-redirect.
    const { data: hostProfile } = useQuery({
        queryKey: ['userProfile', circle?.createdBy],
        queryFn: async () => {
            const res = await api.get(`/people/${circle!.createdBy}`);
            return res.data?.data ?? res.data;
        },
        enabled: !!circle?.createdBy && isAuthenticated,
    });

    // Fetch circle members. Auth-gated endpoint; anonymous viewers see only the
    // memberCount on the card, not the alias list.
    const { data: members = [] } = useQuery({
        queryKey: ['circleMembers', id],
        queryFn: async () => {
            const res = await api.get(`/circles/${id}/members`);
            return res.data;
        },
        enabled: !!id && isAuthenticated,
    });

    // Fetch this circle's huddles (any status), newest first.
    const { data: circleHuddles = [] } = useQuery({
        queryKey: ['circleHuddles', id],
        queryFn: () => huddleService.getCircleHuddles(id!),
        enabled: !!id && isAuthenticated,
    });
    const upcomingHuddles = [...circleHuddles]
        .filter(h => h.status === 'OPEN' || h.status === 'FULL')
        .sort((a, b) => new Date(a.startTime).getTime() - new Date(b.startTime).getTime());
    const pastHuddles = [...circleHuddles]
        .filter(h => h.status === 'COMPLETED')
        .sort((a, b) => new Date(b.startTime).getTime() - new Date(a.startTime).getTime());
    const fmtHuddleDate = (iso: string) => {
        try {
            const d = new Date(iso);
            return d.toLocaleDateString('en-IN', { timeZone: 'Asia/Kolkata', day: 'numeric', month: 'short' }) +
                ' · ' + d.toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit', hour12: true });
        } catch { return ''; }
    };

    // Fetch broadcast history (auth-gated)
    const { data: broadcasts = [], isLoading: isLoadingBroadcasts } = useQuery({
        queryKey: ['circleBroadcasts', id],
        queryFn: () => circleService.getBroadcasts(id!),
        enabled: !!id && isAuthenticated,
    });

    // Fetch moments (auth-gated)
    const { data: moments = [], isLoading: isLoadingMoments } = useQuery({
        queryKey: ['circleMoments', id],
        queryFn: () => circleService.getMoments(id!),
        enabled: !!id && isAuthenticated,
    });

    // Invite stats — auth-gated (the endpoint requires login + membership)
    const { data: inviteStats } = useQuery({
        queryKey: ['inviteStats', id],
        queryFn: () => circleService.getInviteStats(id!),
        enabled: !!id && isAuthenticated,
    });

    const handleMomentUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
        const file = e.target.files?.[0];
        if (!file) return;
        setIsMomentUploading(true);
        try {
            const formData = new FormData();
            formData.append('file', file);
            formData.append('folder', 'circles');
            const res = await api.post('/media/upload', formData, {
                headers: { 'Content-Type': 'multipart/form-data' },
            });
            const imageUrl = res.data?.data?.url || res.data?.url;
            await circleService.addMoment(id!, imageUrl, momentCaption);
            setMomentCaption('');
            addToast({ type: 'success', message: 'Moment uploaded!' });
            queryClient.invalidateQueries({ queryKey: ['circleMoments', id] });
        } catch (err: any) {
            addToast({ type: 'error', message: err.response?.data?.message || 'Upload failed' });
        } finally {
            setIsMomentUploading(false);
        }
    };

    const joinMutation = useMutation({
        mutationFn: () => circleService.joinCircle(id!),
        onSuccess: () => {
            addToast({ type: 'success', message: "You've joined this circle!" });
            queryClient.invalidateQueries({ queryKey: ['myCircles'] });
            queryClient.invalidateQueries({ queryKey: ['circle', id] });
            queryClient.invalidateQueries({ queryKey: ['circleMembers', id] });
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Failed to join circle' });
        },
    });

    const broadcastMutation = useMutation({
        mutationFn: async (content: string) => {
            const res = await api.post(`/circles/${id}/broadcast`, { content });
            return res.data;
        },
        onSuccess: (data) => {
            addToast({ type: 'success', message: `Broadcast sent to ${data.messagesSent} members!` });
            setShowBroadcastModal(false);
            setBroadcastContent('');
            queryClient.invalidateQueries({ queryKey: ['circleBroadcasts', id] });
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Failed to send broadcast' });
        },
    });

    const priceMutation = useMutation({
        mutationFn: (price: number) => circleService.updatePrice(id!, price),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Circle price updated!' });
            setShowPriceModal(false);
            queryClient.invalidateQueries({ queryKey: ['circle', id] });
            queryClient.invalidateQueries({ queryKey: ['myCircles'] });
            queryClient.invalidateQueries({ queryKey: ['feed'] });
            queryClient.invalidateQueries({ queryKey: ['nearbyCircles'] });
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Failed to update price' });
        },
    });

    /**
     * OWNER promotes a MEMBER → ADMIN or demotes ADMIN → MEMBER. ADMIN unlocks
     * huddle-edit, recap-approval, broadcasts — the operational rights the
     * absentee owner can delegate without giving up the title.
     */
    const roleMutation = useMutation({
        mutationFn: ({ userId, role }: { userId: string; role: 'ADMIN' | 'MEMBER' }) =>
            circleService.updateMemberRole(id!, userId, role),
        onSuccess: (_data, vars) => {
            addToast({
                type: 'success',
                message: vars.role === 'ADMIN' ? 'Promoted to admin' : 'Demoted to member',
            });
            queryClient.invalidateQueries({ queryKey: ['circleMembers', id] });
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Role change failed' });
        },
    });

    const inviteUrlMutation = useMutation({
        mutationFn: (url: string | null) => circleService.setCommunityInviteUrl(id!, url),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Community invite link saved!' });
            setShowInviteUrlModal(false);
            queryClient.invalidateQueries({ queryKey: ['circle', id] });
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Failed to save link' });
        },
    });

    const handleShare = async () => {
        if (!circle) return;
        const shareData = {
            title: circle.name,
            text: `Join this circle on GullyGram: ${circle.name}\nhttps://gullygram.pages.dev/circles/${circle.id}`,
            dialogTitle: 'Share Circle',
        };

        try {
            if (Capacitor.isNativePlatform()) {
                await Share.share(shareData);
                return;
            }
            if (navigator.share) {
                await navigator.share(shareData);
            }
        } catch (err) {
            if (err instanceof Error && err.name === 'AbortError') return;
        }
    };

    if (isLoading) {
        return (
            <div className={`min-h-screen flex items-center justify-center ${isDark ? 'bg-dark-bg' : 'bg-[var(--bg-base)]'}`}>
                <Loader2 className="w-12 h-12 animate-spin" style={{ color: 'var(--accent)' }} />
            </div>
        );
    }

    if (isError || !circle) {
        return (
            <div className={`min-h-screen flex flex-col items-center justify-center gap-4 p-6 ${isDark ? 'bg-dark-bg' : 'bg-[var(--bg-base)]'}`}>
                <AlertCircle className="w-12 h-12 text-red-400" />
                <p style={{ color: 'var(--text-primary)' }} className="text-xl font-bold">Circle not found</p>
                <button
                    onClick={() => navigate(-1)}
                    className="mt-4 px-6 py-3 rounded-xl font-semibold transition-all"
                    style={{
                        backgroundColor: 'var(--badge-bg)',
                        color: 'var(--accent)',
                        border: '1px solid var(--badge-border)',
                    }}
                >
                    Go Back
                </button>
            </div>
        );
    }

    const isOwner = circle.userRole === 'OWNER' || circle.createdBy === currentUserId;
    const isAdmin = circle.userRole === 'ADMIN';
    const isOperator = isOwner || isAdmin;
    const isMember = circle.isMember === true;
    const hostAlias = hostProfile?.alias ?? hostProfile?.username ?? null;
    const hostName = hostProfile?.realName ?? hostProfile?.name ?? null;

    // ── Paid-circle subscription state ──
    const isPaidCircle = circle.paid === true || circle.pricePerMonth > 0;
    const subStatus = circle.subscriptionStatus;
    const isTrial = subStatus === SubscriptionStatus.TRIAL;
    const isTrialExpired = subStatus === SubscriptionStatus.TRIAL_EXPIRED;
    const isExpired = subStatus === SubscriptionStatus.EXPIRED;
    const isActiveSub = subStatus === SubscriptionStatus.ACTIVE;
    // A paid member must pay when their trial is done or their month lapsed.
    const needsPayment = isPaidCircle && isMember && !isOwner && (isTrialExpired || isExpired);
    const trialsLeft = Math.max(
        0,
        (circle.trialSessionsAllowed ?? 0) - (circle.trialSessionsUsed ?? 0),
    );

    const handlePayment = () => {
        if (!circle || !id) return;
        setIsPaying(true);
        initiatePayment({
            plan: `CIRCLE_${id}_MONTHLY`,
            amount: Math.round(circle.pricePerMonth * 100), // rupees → paise
            userName: alias ?? undefined,
            onSuccess: () => {
                setIsPaying(false);
                addToast({ type: 'success', message: `You're in! Welcome to ${circle.name} 🎉` });
                queryClient.invalidateQueries({ queryKey: ['circle', id] });
                queryClient.invalidateQueries({ queryKey: ['myCircles'] });
            },
            onFailure: () => setIsPaying(false),
        });
    };

    const coachWhatsappLink = circle.coachWhatsappNumber
        ? `https://wa.me/${circle.coachWhatsappNumber.replace(/[^0-9]/g, '')}` +
          `?text=${encodeURIComponent(`Hi! I'm trying out ${circle.name} on GullyGram. Quick question: `)}`
        : null;

    // Theme-aware card style
    const cardStyle = {
        backgroundColor: isDark ? 'rgba(26, 26, 46, 0.4)' : 'var(--bg-card)',
        border: `1px solid ${isDark ? 'rgba(168, 85, 247, 0.2)' : 'var(--border-subtle)'}`,
        backdropFilter: 'blur(10px)',
    };

    const getRoleBadge = (role: string) => {
        switch (role) {
            case 'OWNER': return { label: 'Owner', color: '#FBBF24', bg: 'rgba(251,191,36,0.1)', border: 'rgba(251,191,36,0.2)' };
            case 'ADMIN': return { label: 'Admin', color: '#60A5FA', bg: 'rgba(96,165,250,0.1)', border: 'rgba(96,165,250,0.2)' };
            default: return { label: 'Member', color: isDark ? '#9CA3AF' : '#6B7280', bg: isDark ? 'rgba(156,163,175,0.1)' : 'rgba(107,114,128,0.1)', border: isDark ? 'rgba(156,163,175,0.2)' : 'rgba(107,114,128,0.2)' };
        }
    };

    return (
        <div className="min-h-screen pb-28 font-sans" style={{ backgroundColor: 'var(--bg-base)' }}>
            {/* ── Hero Header ── */}
            <div className="relative overflow-hidden" style={{
                background: isDark
                    ? 'linear-gradient(to bottom right, #1a0f04, #100a1e, var(--bg-base))'
                    : 'linear-gradient(to bottom right, #FFF7ED, #EFF6FF, var(--bg-base))',
                borderBottom: `1px solid ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.1)'}`,
            }}>
                {/* Ambient glow */}
                <div className="absolute top-0 right-0 w-64 h-64 rounded-full blur-3xl pointer-events-none" style={{
                    backgroundColor: isDark ? 'rgba(249,115,22,0.1)' : 'rgba(249,115,22,0.06)',
                }} />

                <div className="relative z-10 p-4 pb-8 max-w-xl mx-auto pt-[calc(var(--safe-area-top,0px)+0.5rem)]">
                    <div className="flex items-center justify-between mb-6">
                        <button
                            onClick={() => navigate(-1)}
                            className="flex items-center gap-2 transition-colors"
                            style={{ color: 'var(--text-muted)' }}
                        >
                            <ArrowLeft size={20} />
                            <span className="text-sm font-medium">Back</span>
                        </button>
                        <div className="flex items-center gap-2 ml-auto">
                            {isOwner && (
                                <button
                                    onClick={() => {
                                        setNewPrice(circle.pricePerMonth?.toString() || '0');
                                        priceMutation.reset();
                                        setShowPriceModal(true);
                                    }}
                                    className="p-2 transition-colors flex items-center hover:opacity-80"
                                    style={{ color: 'var(--text-muted)' }}
                                >
                                    <Settings size={20} />
                                </button>
                            )}
                            <button
                                onClick={handleShare}
                                className="p-2 transition-colors flex items-center hover:opacity-80"
                                style={{ color: 'var(--text-muted)' }}
                            >
                                <Share2 size={20} />
                            </button>
                        </div>
                    </div>

                    {/* Circle type badge */}
                    <div className="flex items-center gap-2 mb-3">
                        <span className="flex items-center gap-1 text-xs font-bold uppercase tracking-widest px-3 py-1 rounded-full"
                            style={{
                                color: '#F97316',
                                backgroundColor: 'rgba(249,115,22,0.1)',
                                border: '1px solid rgba(249,115,22,0.2)',
                            }}>
                            {circle.isPublic ? <Globe size={10} /> : <Lock size={10} />}
                            {circle.isPublic ? 'Public Circle' : 'Private Circle'}
                        </span>
                        {circle.pricePerMonth > 0 && (
                            <span className="text-xs font-bold px-3 py-1 rounded-full"
                                style={{ color: '#FBBF24', backgroundColor: 'rgba(251,191,36,0.1)', border: '1px solid rgba(251,191,36,0.2)' }}>
                                ₹{circle.pricePerMonth}/mo
                            </span>
                        )}
                    </div>

                    {/* Title */}
                    <h1 className="text-3xl font-extrabold tracking-tight mb-2" style={{ color: 'var(--text-primary)' }}>
                        🔵 {circle.name}
                    </h1>
                    <p className="text-sm leading-relaxed" style={{ color: 'var(--text-muted)' }}>{circle.description}</p>
                </div>
            </div>

            {/* ── Main Content ── */}
            <div className="max-w-xl mx-auto px-4 py-6 space-y-5">

                {/* ── Stats Grid ── */}
                <div className="grid grid-cols-3 gap-3">
                    <StatCard icon={<Users size={18} />} label="Members" value={String(circle.memberCount ?? members.length ?? '–')} color="var(--accent)" isDark={isDark} />
                    <StatCard icon={<TrendingUp size={18} />} label="Reliability" value="–" color="#10B981" isDark={isDark} />
                    <StatCard icon={<Calendar size={18} />} label="Huddles" value={String(circleHuddles.length)} color="#8B5CF6" isDark={isDark} />
                </div>

                {/* ── Circle Challenge ── */}
                {isMember && <ChallengeCard circleId={id!} isOperator={isOperator} />}

                {/* ── Paid-circle subscription banner ── */}
                {isPaidCircle && isMember && !isOwner && (
                    <div
                        className="rounded-xl p-4 flex items-start gap-3"
                        style={{
                            backgroundColor: isActiveSub
                                ? 'rgba(16,185,129,0.08)'
                                : isTrial
                                    ? 'var(--badge-bg)'
                                    : 'rgba(249,115,22,0.08)',
                            border: `1px solid ${
                                isActiveSub
                                    ? 'rgba(16,185,129,0.25)'
                                    : isTrial
                                        ? 'var(--badge-border)'
                                        : 'rgba(249,115,22,0.25)'
                            }`,
                        }}
                    >
                        {isActiveSub ? (
                            <CheckCircle size={18} style={{ color: '#10B981', flexShrink: 0, marginTop: 2 }} />
                        ) : isTrial ? (
                            <Sparkles size={18} style={{ color: 'var(--accent)', flexShrink: 0, marginTop: 2 }} />
                        ) : (
                            <Lock size={18} style={{ color: '#F97316', flexShrink: 0, marginTop: 2 }} />
                        )}
                        <div className="flex-1">
                            <p className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                                {isActiveSub && 'Membership active'}
                                {isTrial && `Free trial — ${trialsLeft} session${trialsLeft !== 1 ? 's' : ''} left`}
                                {isTrialExpired && 'Trial complete'}
                                {isExpired && 'Membership expired'}
                            </p>
                            <p className="text-xs mt-0.5" style={{ color: 'var(--text-muted)' }}>
                                {isActiveSub && circle.subscriptionExpiresAt &&
                                    `Renews after ${new Date(circle.subscriptionExpiresAt + 'Z').toLocaleDateString('en-IN', { timeZone: 'Asia/Kolkata', day: 'numeric', month: 'short' })}`}
                                {isTrial && 'Attend sessions to use up your trial, then pay to continue.'}
                                {isTrialExpired && `Pay ₹${circle.pricePerMonth} to unlock the community and all sessions.`}
                                {isExpired && `Renew ₹${circle.pricePerMonth} to get back your spot.`}
                            </p>
                        </div>
                    </div>
                )}

                {/* ── Host Card ── */}
                <div className="rounded-xl p-5" style={cardStyle}>
                    <h3 className="text-xs font-bold uppercase tracking-widest mb-3 flex items-center gap-1" style={{ color: 'var(--text-muted)' }}>
                        <Crown size={12} style={{ color: '#FBBF24' }} /> Hosted by
                    </h3>
                    {hostProfile ? (
                        <div className="flex items-center gap-3">
                            <div className="w-11 h-11 rounded-full flex items-center justify-center font-extrabold text-lg shrink-0"
                                style={{ backgroundColor: isDark ? 'rgba(139,92,246,0.3)' : 'rgba(59,130,246,0.15)', color: 'var(--accent)' }}>
                                {(hostAlias ?? 'H').charAt(0).toUpperCase()}
                            </div>
                            <div>
                                <p className="font-bold text-sm" style={{ color: 'var(--text-primary)' }}>
                                    {hostName ?? 'Anonymous'} {isOwner && <span className="text-[10px] font-semibold ml-1" style={{ color: '#10B981' }}>(You)</span>}
                                </p>
                                {hostAlias && (
                                    <p className="text-xs" style={{ color: 'var(--text-muted)' }}>@{hostAlias}</p>
                                )}
                            </div>
                            {isOwner && (
                                <div className="ml-auto flex items-center gap-1 px-2 py-1 rounded-full"
                                    style={{ backgroundColor: 'rgba(251,191,36,0.1)', border: '1px solid rgba(251,191,36,0.2)' }}>
                                    <Star size={10} style={{ color: '#FBBF24' }} fill="currentColor" />
                                    <span className="text-[10px] font-semibold" style={{ color: '#FBBF24' }}>Owner</span>
                                </div>
                            )}
                        </div>
                    ) : (
                        <div className="flex items-center gap-3">
                            <div className="w-11 h-11 rounded-full animate-pulse" style={{ backgroundColor: 'var(--bg-surface)' }} />
                            <div className="space-y-1.5">
                                <div className="h-3 w-24 rounded animate-pulse" style={{ backgroundColor: 'var(--bg-surface)' }} />
                                <div className="h-2 w-16 rounded animate-pulse" style={{ backgroundColor: 'var(--bg-surface)' }} />
                            </div>
                        </div>
                    )}
                </div>

                {/* About Section */}
                {circle.description && (
                    <div className="rounded-xl p-5" style={cardStyle}>
                        <h3 className="text-xs font-bold uppercase tracking-widest mb-3" style={{ color: 'var(--text-muted)' }}>About</h3>
                        <p className="text-sm leading-relaxed" style={{ color: 'var(--text-secondary)' }}>{circle.description}</p>
                    </div>
                )}

                {/* Subscription */}
                {circle.pricePerMonth > 0 && (
                    <div className="rounded-xl p-5" style={{ ...cardStyle, borderColor: 'rgba(251,191,36,0.2)' }}>
                        <h3 className="text-xs font-bold uppercase tracking-widest mb-3" style={{ color: 'var(--text-muted)' }}>Subscription</h3>
                        <div className="flex items-center justify-between">
                            <div>
                                <p className="text-3xl font-extrabold" style={{ color: '#FBBF24' }}>₹{circle.pricePerMonth}</p>
                                <p className="text-xs" style={{ color: 'var(--text-muted)' }}>per month</p>
                            </div>
                            <div className="flex items-center gap-1" style={{ color: '#FBBF24' }}>
                                <Star size={14} fill="currentColor" />
                                <Star size={14} fill="currentColor" />
                                <Star size={14} fill="currentColor" />
                            </div>
                        </div>
                    </div>
                )}

                {/* Upcoming Huddles */}
                <div className="rounded-xl p-5" style={cardStyle}>
                    <div className="flex items-center justify-between mb-3">
                        <h3 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>Upcoming Huddles</h3>
                        {isOperator && (
                            <div className="flex items-center gap-2">
                                <button
                                    onClick={() => setShowRoutes(true)}
                                    className="flex items-center gap-1 text-[11px] font-bold px-3 py-1.5 rounded-full transition-all"
                                    style={{
                                        color: 'var(--accent)',
                                        backgroundColor: isDark ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <RouteIcon size={12} /> Routes
                                </button>
                                <button
                                    onClick={() => setShowFacilities(true)}
                                    className="flex items-center gap-1 text-[11px] font-bold px-3 py-1.5 rounded-full transition-all"
                                    style={{
                                        color: 'var(--accent)',
                                        backgroundColor: isDark ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <MapPin size={12} /> Facilities
                                </button>
                                <button
                                    onClick={() => setShowAddChild(true)}
                                    className="flex items-center gap-1 text-[11px] font-bold px-3 py-1.5 rounded-full transition-all"
                                    style={{
                                        color: 'var(--accent)',
                                        backgroundColor: isDark ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <Plus size={12} /> Add child
                                </button>
                                <button
                                    onClick={() => setShowRecurring(true)}
                                    className="flex items-center gap-1 text-[11px] font-bold px-3 py-1.5 rounded-full transition-all"
                                    style={{
                                        color: 'var(--accent)',
                                        backgroundColor: isDark ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <Repeat size={12} /> Auto-schedule
                                </button>
                                <button
                                    onClick={() => setShowCreateHuddle(true)}
                                    className="flex items-center gap-1 text-[11px] font-bold px-3 py-1.5 rounded-full transition-all"
                                    style={{
                                        color: 'var(--accent)',
                                        backgroundColor: isDark ? 'rgba(139,92,246,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <Plus size={12} /> Schedule
                                </button>
                            </div>
                        )}
                    </div>
                    {upcomingHuddles.length === 0 ? (
                        <div className="flex items-center justify-center py-6">
                            <p className="text-sm" style={{ color: 'var(--text-muted)' }}>No upcoming huddles scheduled.</p>
                        </div>
                    ) : (
                        <div className="space-y-2">
                            {upcomingHuddles.map(h => (
                                <button
                                    key={h.id}
                                    onClick={() => navigate(`/huddles/${h.id}`)}
                                    className="w-full flex items-center gap-3 p-3 rounded-lg text-left transition-all"
                                    style={{ backgroundColor: 'var(--bg-surface)', border: `1px solid ${isDark ? 'rgba(255,255,255,0.06)' : 'rgba(59,130,246,0.08)'}` }}
                                >
                                    <div className="w-9 h-9 rounded-lg flex items-center justify-center shrink-0 text-base" style={{ background: 'linear-gradient(135deg, #e85d00, #fc4c02)' }}>🏃</div>
                                    <div className="flex-1 min-w-0">
                                        <p className="text-sm font-bold truncate" style={{ color: 'var(--text-primary)' }}>{h.title}</p>
                                        <p className="text-[11px]" style={{ color: 'var(--text-muted)' }}>{fmtHuddleDate(h.startTime)} · {h.currentParticipants}/{h.maxParticipants} joined</p>
                                    </div>
                                    {h.status === 'FULL' && <span className="text-[10px] font-bold px-2 py-0.5 rounded-full" style={{ color: '#FBBF24', backgroundColor: 'rgba(251,191,36,0.1)' }}>FULL</span>}
                                </button>
                            ))}
                        </div>
                    )}
                </div>

                {/* Huddle History */}
                {pastHuddles.length > 0 && (
                    <div className="rounded-xl p-5" style={cardStyle}>
                        <div className="flex items-center justify-between mb-3">
                            <h3 className="text-lg font-bold" style={{ color: 'var(--text-primary)' }}>Huddle History</h3>
                            <span className="text-[11px] font-bold px-2.5 py-1 rounded-full" style={{ color: '#8B5CF6', backgroundColor: 'rgba(139,92,246,0.1)' }}>
                                {pastHuddles.length} completed
                            </span>
                        </div>
                        <div className="space-y-2">
                            {pastHuddles.map(h => (
                                <button
                                    key={h.id}
                                    onClick={() => navigate(`/huddles/${h.id}/report`)}
                                    className="w-full flex items-center gap-3 p-3 rounded-lg text-left transition-all"
                                    style={{ backgroundColor: 'var(--bg-surface)', border: `1px solid ${isDark ? 'rgba(255,255,255,0.06)' : 'rgba(59,130,246,0.08)'}` }}
                                >
                                    <div className="w-9 h-9 rounded-lg flex items-center justify-center shrink-0 text-base" style={{ backgroundColor: isDark ? 'rgba(139,92,246,0.15)' : 'rgba(139,92,246,0.1)' }}>📋</div>
                                    <div className="flex-1 min-w-0">
                                        <p className="text-sm font-bold truncate" style={{ color: 'var(--text-primary)' }}>{h.title}</p>
                                        <p className="text-[11px]" style={{ color: 'var(--text-muted)' }}>{fmtHuddleDate(h.startTime)} · {h.currentParticipants} joined</p>
                                    </div>
                                    <span className="text-[10px] font-bold" style={{ color: 'var(--accent)' }}>View report →</span>
                                </button>
                            ))}
                        </div>
                    </div>
                )}

                {/* Tabs (announcements / moments / leaderboard / members) all hit
                    auth-gated endpoints. Hide the whole block for anonymous viewers
                    so the public card stays clean. They'll see the tabs after signup. */}
                {isAuthenticated && <>
                {/* Flow Tabs */}
                <div className="flex gap-1 rounded-lg p-1 overflow-x-auto" style={{ backgroundColor: 'var(--bg-surface)', border: `1px solid ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.1)'}`, scrollbarWidth: 'none' }}>
                    {(['announcements', 'moments', 'leaderboard', 'members'] as const).map(tab => {
                        const isActive = activeTab === tab;
                        const tabColors: Record<string, string> = {
                            announcements: isDark ? '#22D3EE' : '#3B82F6',
                            moments: '#8B5CF6',
                            leaderboard: '#FBBF24',
                            members: '#10B981',
                        };
                        return (
                            <button
                                key={tab}
                                data-testid={`circle-tab-${tab}`}
                                className="flex-shrink-0 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all capitalize whitespace-nowrap"
                                style={isActive ? {
                                    backgroundColor: 'var(--bg-base)',
                                    color: tabColors[tab],
                                    boxShadow: '0 1px 3px rgba(0,0,0,0.1)',
                                    border: `1px solid ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.1)'}`,
                                } : {
                                    color: 'var(--text-muted)',
                                }}
                                onClick={() => setActiveTab(tab)}
                            >
                                {tab === 'members' ? `${tab} (${members.length})` : tab}
                            </button>
                        );
                    })}
                </div>

                {/* Tab Content */}
                {activeTab === 'announcements' && (
                    <div className="rounded-xl p-5 mb-5" style={cardStyle}>
                        <div className="flex items-center justify-between mb-4">
                            <h3 className="text-lg font-bold flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                                <AlertCircle size={18} style={{ color: isDark ? '#22D3EE' : '#3B82F6' }} />
                                Host Broadcasts
                            </h3>
                            {isOwner && (
                                <button
                                    onClick={() => setShowBroadcastModal(true)}
                                    className="text-[11px] font-bold px-3 py-1.5 rounded-full flex items-center gap-1 transition-all"
                                    style={{
                                        color: isDark ? '#22D3EE' : '#3B82F6',
                                        backgroundColor: isDark ? 'rgba(34,211,238,0.1)' : 'rgba(59,130,246,0.1)',
                                        border: `1px solid ${isDark ? 'rgba(34,211,238,0.2)' : 'rgba(59,130,246,0.2)'}`,
                                    }}
                                >
                                    <Megaphone size={12} /> New Broadcast
                                </button>
                            )}
                        </div>

                        {isLoadingBroadcasts ? (
                            <div className="flex justify-center py-8">
                                <Loader2 className="w-6 h-6 animate-spin theme-text-mut" />
                            </div>
                        ) : broadcasts.length > 0 ? (
                            <div className="space-y-4">
                                {broadcasts.map((broadcast: any) => (
                                    <div 
                                        key={broadcast.id} 
                                        className="p-4 rounded-xl relative overflow-hidden transition-all hover:scale-[1.01]"
                                        style={{ 
                                            backgroundColor: isDark ? 'rgba(255,255,255,0.03)' : 'var(--bg-input)',
                                            border: '1px solid var(--border-subtle)'
                                        }}
                                    >
                                        <div className="flex justify-between items-start mb-2">
                                            <span className="text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}>
                                                Transmission
                                            </span>
                                            <span className="text-[10px] theme-text-mut">
                                                {new Date(broadcast.createdAt + 'Z').toLocaleDateString('en-IN', { timeZone: 'Asia/Kolkata' })}
                                            </span>
                                        </div>
                                        <p className="text-sm leading-relaxed mb-3" style={{ color: 'var(--text-primary)' }}>
                                            {broadcast.content}
                                        </p>
                                        <div className="flex items-center justify-between gap-2">
                                            <div className="flex items-center gap-2">
                                                <div className="w-5 h-5 rounded-full flex items-center justify-center text-[10px] font-bold"
                                                    style={{ backgroundColor: 'var(--accent)', color: 'white' }}>
                                                    {broadcast.senderAlias?.[0]?.toUpperCase()}
                                                </div>
                                                <span className="text-[11px] font-semibold" style={{ color: 'var(--text-muted)' }}>
                                                    {broadcast.senderAlias}
                                                </span>
                                            </div>
                                            {/* Owner/admin only: forward broadcast to their WhatsApp group. */}
                                            {(circle?.userRole === 'OWNER' || circle?.userRole === 'ADMIN') && id && (
                                                <WhatsAppShareButton
                                                    text={`📢 ${circle?.name}\n\n${broadcast.content}`}
                                                    url={buildShareEntityUrl('circle', id)}
                                                    source="broadcast"
                                                    sharerId={currentUserId || undefined}
                                                    size="sm"
                                                    label="Share to WhatsApp"
                                                />
                                            )}
                                        </div>
                                    </div>
                                ))}
                            </div>
                        ) : (
                            <div className="text-center py-8 rounded-xl" style={{ border: `1px dashed ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.15)'}` }}>
                                <p className="font-mono text-sm mb-1" style={{ color: 'var(--text-muted)' }}>NO ACTIVE BROADCASTS</p>
                                <p className="text-xs" style={{ color: isDark ? '#374151' : '#9CA3AF' }}>The host hasn't transmitted any updates yet.</p>
                            </div>
                        )}
                    </div>
                )}

                {activeTab === 'moments' && (
                    <div className="rounded-xl p-5 mb-5" style={cardStyle}>
                        <div className="flex items-center justify-between mb-3">
                            <h3 className="text-lg font-bold flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                                <ImageIcon size={18} style={{ color: '#8B5CF6' }} />
                                Moments
                            </h3>
                            {isMember && (
                                <label
                                    className="text-[11px] font-bold px-3 py-1.5 rounded-full flex items-center gap-1 transition-all cursor-pointer hover:opacity-80"
                                    style={{
                                        color: '#8B5CF6',
                                        backgroundColor: 'rgba(139,92,246,0.1)',
                                        border: '1px solid rgba(139,92,246,0.2)',
                                    }}
                                >
                                    {isMomentUploading ? (
                                        <><Loader2 size={12} className="animate-spin" /> Uploading...</>
                                    ) : (
                                        <><Camera size={12} /> Add Photo</>
                                    )}
                                    <input
                                        type="file"
                                        accept="image/*"
                                        className="hidden"
                                        onChange={handleMomentUpload}
                                        disabled={isMomentUploading}
                                    />
                                </label>
                            )}
                        </div>

                        {isLoadingMoments ? (
                            <div className="flex justify-center py-8">
                                <Loader2 className="w-6 h-6 animate-spin" style={{ color: 'var(--text-muted)' }} />
                            </div>
                        ) : moments.length > 0 ? (
                            <div className="grid grid-cols-2 gap-3 mt-4">
                                {moments.map((moment: any) => (
                                    <div key={moment.id} className="rounded-xl overflow-hidden transition-all hover:scale-[1.02]" style={{
                                        backgroundColor: isDark ? 'rgba(10,10,18,0.5)' : 'rgba(239,246,255,0.5)',
                                        border: `1px solid ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.1)'}`,
                                    }}>
                                        <img
                                            src={moment.imageUrl}
                                            alt={moment.caption || 'Circle moment'}
                                            className="w-full h-32 object-cover"
                                        />
                                        <div className="p-2">
                                            {moment.caption && (
                                                <p className="text-xs mb-1 line-clamp-2" style={{ color: 'var(--text-primary)' }}>{moment.caption}</p>
                                            )}
                                            <div className="flex items-center gap-1">
                                                <div className="w-4 h-4 rounded-full flex items-center justify-center text-[8px] font-bold"
                                                    style={{ backgroundColor: 'var(--accent)', color: 'white' }}>
                                                    {moment.uploaderAlias?.[0]?.toUpperCase()}
                                                </div>
                                                <span className="text-[10px]" style={{ color: 'var(--text-muted)' }}>{moment.uploaderAlias}</span>
                                            </div>
                                        </div>
                                    </div>
                                ))}
                            </div>
                        ) : (
                            <div className="text-center py-8 rounded-xl" style={{ border: `1px dashed ${isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.15)'}` }}>
                                <Camera size={32} className="mx-auto mb-2" style={{ color: 'var(--text-muted)', opacity: 0.5 }} />
                                <p className="text-sm mb-1" style={{ color: 'var(--text-muted)' }}>No moments yet</p>
                                <p className="text-xs" style={{ color: isDark ? '#374151' : '#9CA3AF' }}>
                                    {isMember ? 'Be the first to share a vibe! Tap "Add Photo" above.' : 'Join this circle to share moments.'}
                                </p>
                            </div>
                        )}
                    </div>
                )}

                {activeTab === 'leaderboard' && id && (
                    <div className="rounded-xl p-5 mb-5" style={cardStyle}>
                        <CircleLeaderboard circleId={id} />
                    </div>
                )}

                {activeTab === 'members' && (
                    <div className="rounded-xl p-5" style={cardStyle}>
                        <h3 className="text-lg font-bold mb-4 flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                            <Users size={18} style={{ color: '#10B981' }} /> Members ({members.length})
                        </h3>
                        {members.length > 0 ? (
                            <div className="space-y-3">
                                {members.map((member: any) => {
                                    const badge = getRoleBadge(member.role);
                                    const displayName = member.alias || member.realName || 'Anonymous';
                                    const isCurrentUser = member.userId === currentUserId;

                                    return (
                                        <div key={member.userId} className="flex items-center gap-3 p-3 rounded-xl transition-all"
                                            style={{
                                                backgroundColor: isDark ? 'rgba(255,255,255,0.03)' : 'rgba(59,130,246,0.03)',
                                                border: isCurrentUser
                                                    ? `1px solid ${isDark ? 'rgba(139,92,246,0.3)' : 'rgba(59,130,246,0.2)'}`
                                                    : '1px solid transparent',
                                            }}>
                                            {/* Avatar */}
                                            <div className="w-10 h-10 rounded-full flex items-center justify-center font-bold text-sm shrink-0"
                                                style={{
                                                    backgroundColor: member.role === 'OWNER'
                                                        ? 'rgba(251,191,36,0.15)'
                                                        : isDark ? 'rgba(139,92,246,0.2)' : 'rgba(59,130,246,0.12)',
                                                    color: member.role === 'OWNER'
                                                        ? '#FBBF24'
                                                        : 'var(--accent)',
                                                }}>
                                                {displayName.charAt(0).toUpperCase()}
                                            </div>

                                            {/* Name */}
                                            <div className="flex-1 min-w-0">
                                                <p className="font-semibold text-sm truncate" style={{ color: 'var(--text-primary)' }}>
                                                    {displayName}
                                                    {isCurrentUser && <span className="text-[10px] ml-1" style={{ color: '#10B981' }}>(You)</span>}
                                                </p>
                                                {member.alias && (
                                                    <p className="text-xs truncate" style={{ color: 'var(--text-muted)' }}>@{member.alias}</p>
                                                )}
                                            </div>

                                            {/* Role badge */}
                                            <div className="flex items-center gap-1 px-2 py-0.5 rounded-full text-[10px] font-bold shrink-0"
                                                style={{ color: badge.color, backgroundColor: badge.bg, border: `1px solid ${badge.border}` }}>
                                                {member.role === 'OWNER' && <Crown size={9} />}
                                                {member.role === 'ADMIN' && <Shield size={9} />}
                                                {badge.label}
                                            </div>

                                            {/* OWNER-only role action: promote MEMBER → ADMIN or demote ADMIN → MEMBER */}
                                            {isOwner && !isCurrentUser && member.role !== 'OWNER' && (
                                                <button
                                                    onClick={() => roleMutation.mutate({
                                                        userId: member.userId,
                                                        role: member.role === 'ADMIN' ? 'MEMBER' : 'ADMIN',
                                                    })}
                                                    disabled={roleMutation.isPending}
                                                    title={member.role === 'ADMIN' ? 'Demote to member' : 'Promote to admin'}
                                                    className="flex-shrink-0 flex items-center gap-1 px-2.5 py-1 rounded-full text-[10px] font-bold transition-all"
                                                    style={member.role === 'ADMIN' ? {
                                                        backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.04)',
                                                        color: 'var(--text-muted)',
                                                        border: '1px solid var(--badge-border)',
                                                    } : {
                                                        background: 'linear-gradient(135deg, #6B46C1 0%, #3B82F6 100%)',
                                                        color: '#FFFFFF',
                                                        boxShadow: '0 0 12px rgba(168,85,247,0.45)',
                                                    }}
                                                >
                                                    <Shield size={10} />
                                                    {member.role === 'ADMIN' ? 'Demote' : 'Make Admin'}
                                                </button>
                                            )}
                                        </div>
                                    );
                                })}
                            </div>
                        ) : (
                            <p className="text-sm text-center py-6" style={{ color: 'var(--text-muted)' }}>No members yet.</p>
                        )}
                    </div>
                )}
                </>}
            </div>

            {/* ── Sticky Action Bar ── */}
            <div className="fixed bottom-16 left-0 right-0 z-30 px-4 pb-2">
                <div className="max-w-xl mx-auto">
                    <div className="rounded-2xl p-4 shadow-xl space-y-3" style={{
                        ...cardStyle,
                        boxShadow: isDark
                            ? '0 -4px 24px rgba(0,0,0,0.5)'
                            : '0 -4px 24px rgba(59,130,246,0.08)',
                    }}>

                        {/* Already a member (non-owner) — free circle or active paid sub */}
                        {isMember && !isOwner && (!isPaidCircle || isActiveSub) && (
                            <div className="flex items-center justify-center gap-2 text-sm font-semibold py-2" style={{ color: '#10B981' }}>
                                <CheckCircle size={18} />
                                You're a member of this circle
                            </div>
                        )}

                        {/* Paid circle: Pay / Renew CTA when trial is done or month lapsed */}
                        {needsPayment && (
                            <button
                                onClick={handlePayment}
                                disabled={isPaying}
                                className="w-full py-4 rounded-xl font-extrabold text-base uppercase tracking-widest transition-all flex items-center justify-center gap-2 disabled:opacity-50"
                                style={{
                                    backgroundColor: 'var(--accent)',
                                    color: '#FFFFFF',
                                    boxShadow: isDark
                                        ? '0 0 20px rgba(139,92,246,0.4)'
                                        : '0 0 20px rgba(59,130,246,0.3)',
                                }}
                            >
                                {isPaying ? (
                                    <><Loader2 size={18} className="animate-spin" /> Opening…</>
                                ) : (
                                    <><Wallet size={18} /> {isExpired ? 'Renew' : 'Pay'} ₹{circle.pricePerMonth}/mo</>
                                )}
                            </button>
                        )}

                        {/* Trial member: status line */}
                        {isTrial && (
                            <div className="flex items-center justify-center gap-2 text-sm font-semibold py-2" style={{ color: 'var(--accent)' }}>
                                <Sparkles size={18} />
                                Free trial — {trialsLeft} session{trialsLeft !== 1 ? 's' : ''} left
                            </div>
                        )}

                        {/* Paid circle: WhatsApp the coach (trial+ members) */}
                        {isPaidCircle && isMember && !isOwner && coachWhatsappLink && (
                            <a
                                href={coachWhatsappLink}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="flex items-center justify-center gap-2 w-full py-3 rounded-2xl text-sm font-semibold transition-all"
                                style={{
                                    backgroundColor: isDark ? 'rgba(37,211,102,0.15)' : 'rgba(37,211,102,0.1)',
                                    color: '#25D166',
                                    border: '1px solid rgba(37,211,102,0.3)',
                                }}
                            >
                                <MessageCircle size={16} />
                                Message the coach
                            </a>
                        )}

                        {/* OWNER or ADMIN: Create Huddle CTA — backend gates on the same. */}
                        {isOperator && (
                            <button
                                onClick={() => setShowCreateHuddle(true)}
                                className="w-full py-4 rounded-xl font-extrabold text-sm uppercase tracking-widest transition-all flex items-center justify-center gap-2"
                                style={{
                                    backgroundColor: 'var(--accent)',
                                    color: '#FFFFFF',
                                    boxShadow: isDark
                                        ? '0 0 20px rgba(139,92,246,0.4)'
                                        : '0 0 20px rgba(59,130,246,0.25)',
                                }}
                            >
                                <Plus size={18} />
                                Create Huddle in This Circle
                            </button>
                        )}

                        {/* Non-operator, non-member: Join CTA. Anonymous viewers
                            (share-link recipients) are routed to /signup; the page
                            URL is stashed so PostAuthRedirect returns them here. */}
                        {!isOperator && !isMember && (
                            <button
                                onClick={() => {
                                    if (!isAuthenticated) {
                                        localStorage.setItem('postAuthRedirect', window.location.pathname);
                                        navigate('/signup');
                                        return;
                                    }
                                    joinMutation.mutate();
                                }}
                                disabled={joinMutation.isPending || !circle.isPublic}
                                className="w-full py-4 rounded-xl font-extrabold text-base uppercase tracking-widest transition-all"
                                style={!circle.isPublic ? {
                                    backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(107,114,128,0.1)',
                                    color: 'var(--text-muted)',
                                    cursor: 'not-allowed',
                                } : {
                                    backgroundColor: isDark ? '#F97316' : '#3B82F6',
                                    color: '#FFFFFF',
                                    boxShadow: isDark
                                        ? '0 0 20px rgba(249,115,22,0.4)'
                                        : '0 0 20px rgba(59,130,246,0.3)',
                                }}
                            >
                                {joinMutation.isPending ? '⏳ Joining...' :
                                    !circle.isPublic ? '🔒 Private Circle' :
                                        isPaidCircle
                                            ? ((circle.trialSessionsAllowed ?? 0) > 0
                                                ? `✨ Try ${circle.trialSessionsAllowed} Session${circle.trialSessionsAllowed !== 1 ? 's' : ''} Free`
                                                : `💳 Join · ₹${circle.pricePerMonth}/mo`)
                                            : '🔵 Join Circle'}
                            </button>
                        )}

                        {!circle.isPublic && !isOwner && !isMember && (
                            <p className="text-center text-xs" style={{ color: 'var(--text-muted)' }}>This circle is invite-only</p>
                        )}

                        {/* WhatsApp community link — visible only after first RSVP */}
                        {circle.communityInviteUrl && isMember && (
                            <a
                                href={circle.communityInviteUrl}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="flex items-center justify-center gap-2 w-full py-3 rounded-2xl text-sm font-semibold transition-all"
                                style={{
                                    backgroundColor: isDark ? 'rgba(37,211,102,0.15)' : 'rgba(37,211,102,0.1)',
                                    color: '#25D166',
                                    border: '1px solid rgba(37,211,102,0.3)',
                                }}
                            >
                                <svg viewBox="0 0 24 24" className="w-4 h-4 fill-current" xmlns="http://www.w3.org/2000/svg">
                                    <path d="M17.472 14.382c-.297-.149-1.758-.867-2.03-.967-.273-.099-.471-.148-.67.15-.197.297-.767.966-.94 1.164-.173.199-.347.223-.644.075-.297-.15-1.255-.463-2.39-1.475-.883-.788-1.48-1.761-1.653-2.059-.173-.297-.018-.458.13-.606.134-.133.298-.347.446-.52.149-.174.198-.298.298-.497.099-.198.05-.371-.025-.52-.075-.149-.669-1.612-.916-2.207-.242-.579-.487-.5-.669-.51-.173-.008-.371-.01-.57-.01-.198 0-.52.074-.792.372-.272.297-1.04 1.016-1.04 2.479 0 1.462 1.065 2.875 1.213 3.074.149.198 2.096 3.2 5.077 4.487.709.306 1.262.489 1.694.625.712.227 1.36.195 1.871.118.571-.085 1.758-.719 2.006-1.413.248-.694.248-1.289.173-1.413-.074-.124-.272-.198-.57-.347m-5.421 7.403h-.004a9.87 9.87 0 01-5.031-1.378l-.361-.214-3.741.982.998-3.648-.235-.374a9.86 9.86 0 01-1.51-5.26c.001-5.45 4.436-9.884 9.888-9.884 2.64 0 5.122 1.03 6.988 2.898a9.825 9.825 0 012.893 6.994c-.003 5.45-4.437 9.884-9.885 9.884m8.413-18.297A11.815 11.815 0 0012.05 0C5.495 0 .16 5.335.157 11.892c0 2.096.547 4.142 1.588 5.945L.057 24l6.305-1.654a11.882 11.882 0 005.683 1.448h.005c6.554 0 11.89-5.335 11.893-11.893a11.821 11.821 0 00-3.48-8.413z"/>
                                </svg>
                                Join WhatsApp Community
                            </a>
                        )}

                        {/* OWNER/ADMIN: set the community invite URL */}
                        {isOperator && (
                            <button
                                onClick={() => {
                                    setInviteUrlDraft(circle.communityInviteUrl ?? '');
                                    setShowInviteUrlModal(true);
                                }}
                                className="flex items-center justify-center gap-2 w-full py-2 rounded-2xl text-xs font-medium transition-all"
                                style={{
                                    backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.04)',
                                    color: 'var(--text-muted)',
                                    border: '1px solid var(--badge-border)',
                                }}
                            >
                                <Settings className="w-3 h-3" />
                                {circle.communityInviteUrl ? 'Update WhatsApp link' : 'Add WhatsApp community link'}
                            </button>
                        )}
                    </div>
                </div>
            </div>

            {/* ── Invite stats card (members only) ── */}
            {isMember && inviteStats && (
                <div className="px-4 pb-4">
                    <div
                        className="rounded-2xl p-4 space-y-3"
                        style={{
                            backgroundColor: isDark ? 'rgba(139,92,246,0.08)' : 'rgba(139,92,246,0.06)',
                            border: '1px solid rgba(139,92,246,0.2)',
                        }}
                    >
                        <div className="flex items-center justify-between">
                            <span className="text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                                Your invite link
                            </span>
                            <span className="text-xs px-2 py-0.5 rounded-full font-medium"
                                style={{ backgroundColor: 'rgba(139,92,246,0.15)', color: 'var(--accent)' }}>
                                {inviteStats.successfulInstalls} install{inviteStats.successfulInstalls !== 1 ? 's' : ''}
                            </span>
                        </div>

                        <div
                            className="flex items-center gap-2 rounded-xl px-3 py-2 cursor-pointer"
                            style={{ backgroundColor: isDark ? 'rgba(255,255,255,0.06)' : 'rgba(0,0,0,0.04)' }}
                            onClick={() => {
                                navigator.clipboard.writeText(inviteStats.link);
                                addToast({ type: 'success', message: 'Invite link copied!' });
                            }}
                        >
                            <span className="text-xs flex-1 truncate font-mono" style={{ color: 'var(--text-muted)' }}>
                                gullygram.net/i/{inviteStats.code}
                            </span>
                            <Share2 className="w-3.5 h-3.5 flex-shrink-0" style={{ color: 'var(--accent)' }} />
                        </div>

                        {inviteStats.availableCredits > 0 && (
                            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                🎁 {inviteStats.availableCredits} free-entry credit{inviteStats.availableCredits !== 1 ? 's' : ''} available
                            </p>
                        )}

                        <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                            Share this link. New members get the WhatsApp invite only after they RSVP — every install counts toward your captain status.
                        </p>
                    </div>
                </div>
            )}

            {/* ── Community Invite URL Modal (OWNER/ADMIN) ── */}
            {showInviteUrlModal && (
                <div className="fixed inset-0 bg-black/80 backdrop-blur-sm flex items-center justify-center z-[100] px-4">
                    <div
                        className="w-full max-w-md rounded-3xl overflow-hidden shadow-2xl"
                        style={{ backgroundColor: isDark ? '#0e0a13' : 'var(--bg-surface)', color: 'var(--text-primary)' }}
                    >
                        <div className="p-6 space-y-4">
                            <div className="flex items-center justify-between">
                                <h3 className="text-lg font-bold">WhatsApp Community Link</h3>
                                <button onClick={() => setShowInviteUrlModal(false)}>
                                    <X className="w-5 h-5" style={{ color: 'var(--text-muted)' }} />
                                </button>
                            </div>
                            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                Members can only see this link after they RSVP to their first huddle — preventing WhatsApp bypassing the app install.
                            </p>
                            <input
                                type="url"
                                value={inviteUrlDraft}
                                onChange={e => setInviteUrlDraft(e.target.value)}
                                placeholder="https://chat.whatsapp.com/..."
                                className="w-full px-4 py-3 rounded-xl text-sm outline-none"
                                style={{
                                    backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(0,0,0,0.05)',
                                    color: 'var(--text-primary)',
                                    border: '1px solid var(--badge-border)',
                                }}
                            />
                            <div className="flex gap-3">
                                <button
                                    onClick={() => setShowInviteUrlModal(false)}
                                    className="flex-1 py-3 rounded-2xl text-sm font-medium"
                                    style={{ backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(0,0,0,0.06)', color: 'var(--text-muted)' }}
                                >
                                    Cancel
                                </button>
                                <button
                                    onClick={() => inviteUrlMutation.mutate(inviteUrlDraft.trim() || null)}
                                    disabled={inviteUrlMutation.isPending}
                                    className="flex-1 py-3 rounded-2xl text-sm font-semibold"
                                    style={{ backgroundColor: '#25D166', color: '#fff' }}
                                >
                                    {inviteUrlMutation.isPending ? 'Saving...' : 'Save'}
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}

            {/* ── Create Huddle Modal ── */}
            <CreateHuddleModal
                isOpen={showCreateHuddle}
                onClose={() => setShowCreateHuddle(false)}
                circleId={id}
                circleName={circle.name}
            />

            {showRecurring && id && (
                <RecurringScheduleModal
                    circleId={id}
                    circleName={circle.name}
                    lat={circle.lat}
                    lon={circle.lon}
                    onClose={() => setShowRecurring(false)}
                />
            )}

            {showRoutes && id && (
                <RoutesModal
                    circleId={id}
                    lat={circle.lat}
                    lon={circle.lon}
                    onClose={() => setShowRoutes(false)}
                />
            )}

            {showFacilities && id && (
                <FacilitiesModal circleId={id} isOperator={isOperator} onClose={() => setShowFacilities(false)} />
            )}

            {showAddChild && id && (
                <AddChildModal circleId={id} onClose={() => setShowAddChild(false)} />
            )}

            {/* ── Broadcast Modal ── */}
            {showBroadcastModal && (
                <div className="fixed inset-0 bg-black/80 backdrop-blur-sm flex items-center justify-center z-[100] px-4">
                    <div
                        className="w-full max-w-lg rounded-3xl overflow-hidden shadow-2xl animate-in zoom-in duration-200"
                        style={{
                            backgroundColor: isDark ? '#0e0a13' : 'var(--bg-surface)',
                            color: 'var(--text-primary)',
                            border: `1px solid ${isDark ? 'rgba(255,255,255,0.1)' : 'var(--border-subtle)'}`,
                        }}
                        onClick={(e) => e.stopPropagation()}
                    >
                        <div className="p-6">
                            <div className="flex items-center justify-between mb-6">
                                <div className="flex items-center gap-3">
                                    <div className="w-10 h-10 rounded-full flex items-center justify-center"
                                        style={{ backgroundColor: isDark ? 'rgba(34,211,238,0.2)' : 'rgba(59,130,246,0.15)', color: isDark ? '#22D3EE' : '#3B82F6' }}>
                                        <Megaphone size={20} />
                                    </div>
                                    <div>
                                        <h2 className="font-bold text-lg" style={{ color: 'var(--text-primary)' }}>Circle Broadcast</h2>
                                        <p className="text-xs" style={{ color: 'var(--text-muted)' }}>Reach all members privately</p>
                                    </div>
                                </div>
                                <button
                                    onClick={() => setShowBroadcastModal(false)}
                                    className="p-2 rounded-full transition-colors"
                                    style={{ color: 'var(--text-muted)' }}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <div className="space-y-4">
                                <div className="relative">
                                    <textarea
                                        value={broadcastContent}
                                        onChange={(e) => setBroadcastContent(e.target.value)}
                                        placeholder="Type your announcement here..."
                                        className="w-full h-48 rounded-2xl p-4 focus:outline-none transition-all resize-none"
                                        style={{
                                            backgroundColor: 'var(--bg-input)',
                                            border: `1px solid ${isDark ? 'rgba(255,255,255,0.1)' : 'var(--border-subtle)'}`,
                                            color: 'var(--text-primary)',
                                        }}
                                        maxLength={2000}
                                    />
                                    <div className="absolute bottom-3 right-3 text-[10px] font-medium px-2 py-0.5 rounded-md"
                                        style={{ color: 'var(--text-muted)', backgroundColor: isDark ? 'rgba(0,0,0,0.5)' : 'rgba(0,0,0,0.05)' }}>
                                        {broadcastContent.length}/2000
                                    </div>
                                </div>

                                <div className="rounded-xl p-4 flex gap-3" style={{
                                    backgroundColor: 'rgba(251,191,36,0.05)',
                                    border: '1px solid rgba(251,191,36,0.1)',
                                }}>
                                    <AlertCircle size={16} className="shrink-0 mt-0.5" style={{ color: '#FBBF24' }} />
                                    <p className="text-[11px] leading-relaxed" style={{ color: 'rgba(251,191,36,0.8)' }}>
                                        Members will receive this as a direct message from you. They can reply to you privately via their Messages tab.
                                    </p>
                                </div>
                            </div>

                            <div className="flex gap-3 mt-8">
                                <button
                                    onClick={() => setShowBroadcastModal(false)}
                                    className="flex-1 py-4 rounded-2xl font-bold text-sm transition-all"
                                    style={{
                                        backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(107,114,128,0.08)',
                                        color: 'var(--text-muted)',
                                    }}
                                >
                                    Cancel
                                </button>
                                <button
                                    onClick={() => broadcastMutation.mutate(broadcastContent)}
                                    disabled={!broadcastContent.trim() || broadcastMutation.isPending}
                                    className="flex-[2] py-4 rounded-2xl font-bold text-sm disabled:opacity-50 disabled:cursor-not-allowed transition-all flex items-center justify-center gap-2"
                                    style={{
                                        backgroundColor: isDark ? '#22D3EE' : '#3B82F6',
                                        color: '#FFFFFF',
                                        boxShadow: isDark ? '0 0 20px rgba(0,255,255,0.2)' : '0 0 20px rgba(59,130,246,0.2)',
                                    }}
                                >
                                    {broadcastMutation.isPending ? (
                                        <>
                                            <Loader2 size={16} className="animate-spin" />
                                            Broadcasting...
                                        </>
                                    ) : (
                                        <>
                                            <Send size={16} />
                                            Send to All
                                        </>
                                    )}
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}

            {/* ── Price Modal ── */}
            {showPriceModal && (
                <div className="fixed inset-0 bg-black/80 backdrop-blur-sm flex items-center justify-center z-[100] px-4">
                    <div
                        className="w-full max-w-sm rounded-3xl overflow-hidden shadow-2xl animate-in zoom-in duration-200"
                        style={{
                            backgroundColor: isDark ? '#0e0a13' : 'var(--bg-surface)',
                            color: 'var(--text-primary)',
                            border: `1px solid ${isDark ? 'rgba(255,255,255,0.1)' : 'var(--border-subtle)'}`,
                        }}
                        onClick={(e) => e.stopPropagation()}
                    >
                        <div className="p-6 text-center">
                            <div className="w-16 h-16 rounded-full flex items-center justify-center mx-auto mb-4"
                                style={{ backgroundColor: 'rgba(251,191,36,0.1)', color: '#FBBF24' }}>
                                <Wallet size={32} />
                            </div>
                            <h2 className="font-bold text-xl mb-2">Circle Pricing</h2>
                            <p className="text-sm text-muted-foreground mb-6">
                                Set a monthly membership fee for your circle. Set to 0 to make it free.
                            </p>

                            <div className="relative mb-8">
                                <span className="absolute left-4 top-1/2 -translate-y-1/2 text-lg font-bold" style={{ color: 'var(--text-muted)' }}>₹</span>
                                <input
                                    type="number"
                                    value={newPrice}
                                    onChange={(e) => setNewPrice(e.target.value)}
                                    placeholder="0"
                                    className="w-full py-4 pl-10 pr-4 rounded-2xl text-2xl font-extrabold focus:outline-none transition-all text-center"
                                    style={{
                                        backgroundColor: 'var(--bg-input)',
                                        border: `1px solid ${isDark ? 'rgba(255,255,255,0.1)' : 'var(--border-subtle)'}`,
                                        color: 'var(--text-primary)',
                                    }}
                                />
                            </div>

                            <div className="flex gap-3">
                                <button
                                    onClick={() => { setShowPriceModal(false); priceMutation.reset(); }}
                                    className="flex-1 py-4 rounded-2xl font-bold text-sm transition-all"
                                    style={{
                                        backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(107,114,128,0.08)',
                                        color: 'var(--text-muted)',
                                    }}
                                >
                                    Cancel
                                </button>
                                <button
                                    onClick={() => priceMutation.mutate(Number(newPrice))}
                                    disabled={priceMutation.isPending}
                                    className="flex-[2] py-4 rounded-2xl font-bold text-sm disabled:opacity-50 transition-all flex items-center justify-center gap-2"
                                    style={{
                                        backgroundColor: '#FBBF24',
                                        color: '#000000',
                                        boxShadow: '0 0 20px rgba(251,191,36,0.2)',
                                    }}
                                >
                                    {priceMutation.isPending ? (
                                        <>
                                            <Loader2 size={16} className="animate-spin" />
                                            Updating...
                                        </>
                                    ) : (
                                        'Save Price'
                                    )}
                                </button>
                            </div>
                        </div>
                    </div>
                </div>
            )}
        </div>
    );
};

// ── Stat Card ──
const StatCard: React.FC<{ icon: React.ReactNode; label: string; value: string; color: string; isDark: boolean }> = ({
    icon, label, value, color, isDark
}) => (
    <div className="rounded-xl p-4 text-center" style={{
        backgroundColor: isDark ? 'rgba(26, 26, 46, 0.4)' : 'var(--bg-card)',
        border: `1px solid ${isDark ? 'rgba(168, 85, 247, 0.2)' : 'var(--border-subtle)'}`,
        backdropFilter: 'blur(10px)',
    }}>
        <div className="flex justify-center mb-2" style={{ color }}>{icon}</div>
        <div className="text-2xl font-extrabold mb-1" style={{ color: 'var(--text-primary)' }}>{value}</div>
        <div className="text-xs" style={{ color: 'var(--text-muted)' }}>{label}</div>
    </div>
);
