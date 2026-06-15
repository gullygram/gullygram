import React, { useState } from 'react';
import { useParams, useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import {
    ArrowLeft, MapPin, Clock, Users, Calendar, Star,
    CheckCircle, AlertCircle, Loader2, Share2, Shield, Image as ImageIcon, Link as LinkIcon
} from 'lucide-react';
import { Share } from '@capacitor/share';
import { Capacitor } from '@capacitor/core';
import { format, formatDistanceToNow } from 'date-fns';
import { huddleService } from '@/services/huddleService';
import { api } from '@/services/api';
import { useAuthStore } from '@/store/authStore';
import { VibeCheckModal } from '@/components/huddles/VibeCheckModal';
import { RouteMap } from '@/components/circles/RouteMap';
import { RosterCheckin } from '@/components/huddles/RosterCheckin';
import { EditHuddleModal } from '@/components/huddles/EditHuddleModal';
import { HuddleQRScreen } from '@/components/huddles/HuddleQRScreen';
import { HuddleScanScreen } from '@/components/huddles/HuddleScanScreen';
import { CheckInSuccessScreen } from '@/components/huddles/CheckInSuccessScreen';
import { CheckInResponse } from '@/services/checkinService';
import { LogRunModal } from '@/components/huddles/LogRunModal';
import { DiscoverNearbyCirclesModal } from '@/components/huddles/DiscoverNearbyCirclesModal';
import { WhatsAppShareButton, buildShareEntityUrl } from '@/components/share/WhatsAppShareButton';

// Status badge colors
const statusConfig: Record<string, { label: string; color: string; bg: string }> = {
    OPEN: { label: 'OPEN', color: 'text-neon-green', bg: 'bg-neon-green/10 border border-neon-green/30' },
    FULL: { label: 'FULL', color: 'text-yellow-400', bg: 'bg-yellow-400/10 border border-yellow-400/30' },
    COMPLETED: { label: 'COMPLETED', color: 'text-blue-400', bg: 'bg-blue-400/10 border border-blue-400/30' },
    CANCELLED: { label: 'CANCELLED', color: 'text-red-400', bg: 'bg-red-400/10 border border-red-400/30' },
};

const genderFilterLabel: Record<string, string> = {
    EVERYONE: '👥 Everyone Welcome',
    WOMEN_ONLY: '👩 Women Only',
    MEN_ONLY: '👨 Men Only',
};

const getTimeUntil = (startTime: string): string => {
    const diff = new Date(startTime).getTime() - Date.now();
    if (diff < 0) return 'Already started';
    const mins = Math.floor(diff / 60000);
    if (mins < 60) return `Starts in ${mins} min`;
    const hours = Math.floor(mins / 60);
    if (hours < 24) return `Starts in ${hours}h ${mins % 60}m`;
    return `${formatDistanceToNow(new Date(startTime), { addSuffix: true })}`;
};

// Interest emoji mapping
const interestEmojis: Record<string, string> = {
    'badminton': '🏸', 'photography': '📷', 'chai': '☕', 'running': '🏃',
    'cricket': '🏏', 'football': '⚽', 'music': '🎵', 'dance': '💃',
    'cooking': '🍳', 'food': '🍕', 'travel': '✈️', 'gaming': '🎮',
    'fitness': '💪', 'yoga': '🧘', 'cycling': '🚴', 'reading': '📚',
};

const getHuddleEmoji = (title: string): string => {
    const lower = title.toLowerCase();
    return Object.entries(interestEmojis).find(([key]) => lower.includes(key))?.[1] || '🎯';
};

export const HuddleDetail: React.FC = () => {
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();
    const [searchParams, setSearchParams] = useSearchParams();
    const queryClient = useQueryClient();
    const { userId: currentUserId, isAuthenticated } = useAuthStore();
    // ?remind=1 set by the T-2h owner push (HUDDLE_REMINDER_OWNER). When present
    // we open the WhatsApp-share modal so the owner can forward one tap.
    const [showRemindModal, setShowRemindModal] = useState(searchParams.get('remind') === '1');
    const [showVibeCheck, setShowVibeCheck] = useState(false);
    const [isEditModalOpen, setIsEditModalOpen] = useState(false);
    const [participants, setParticipants] = useState<any[]>([]);
    const [isEditingAbout, setIsEditingAbout] = useState(false);
    const [aboutDescription, setAboutDescription] = useState('');
    const [aboutLink, setAboutLink] = useState('');
    const [showQR, setShowQR] = useState(false);
    const [showScan, setShowScan] = useState(false);
    const [checkInResult, setCheckInResult] = useState<CheckInResponse | null>(null);
    const [showLogRun, setShowLogRun] = useState(false);

    // Fetch huddle
    const {
        data: huddle,
        isLoading,
        isError,
        error,
        refetch
    } = useQuery({
        queryKey: ['huddle', id],
        queryFn: () => huddleService.getHuddleById(id!),
        enabled: !!id,
    });

    // Sync about fields when huddle loads
    React.useEffect(() => {
        if (huddle) {
            setAboutDescription(huddle.description || '');
            setAboutLink((huddle as any).externalLink || '');
        }
    }, [huddle?.id]);

    // Fetch RSVP roster — public, visible to anyone viewing the huddle (incl.
    // anonymous share-link viewers). Returns alias + avatar only.
    const { data: rsvpList = [] } = useQuery({
        queryKey: ['huddleParticipants', id],
        queryFn: () => huddleService.getParticipants(id!),
        enabled: !!id,
    });

    // Fetch host profile
    const { data: hostProfile } = useQuery({
        queryKey: ['userProfile', huddle?.creator?.userId],
        queryFn: async () => {
            const res = await api.get(`/people/${huddle!.creator.userId}`);
            return res.data?.data ?? res.data;
        },
        // /api/people/{id} is auth-gated; skip the fetch for anonymous viewers
        // so we don't trip the interceptor's 401-redirect. The huddle response
        // already carries enough creator info (alias) for the public card.
        enabled: !!huddle?.creator?.userId && isAuthenticated,
    });

    // Post-RSVP nudge: on the user's first-ever huddle RSVP, suggest nearby circles.
    const [showDiscoverModal, setShowDiscoverModal] = useState(false);

    // Join mutation
    const joinMutation = useMutation({
        mutationFn: () => huddleService.joinHuddle(id!),
        onSuccess: () => {
            refetch();
            queryClient.invalidateQueries({ queryKey: ['feed'] });
            queryClient.invalidateQueries({ queryKey: ['huddles'] });
            queryClient.invalidateQueries({ queryKey: ['huddleParticipants', id] });
            if (localStorage.getItem('firstRsvpDiscoverShown') !== 'true') {
                setShowDiscoverModal(true);
            }
        },
        onError: (error: any) => {
            const status = error?.response?.status;
            if (status === 401 || status === 403) {
                localStorage.setItem('postAuthRedirect', window.location.pathname);
                navigate('/signup');
                return;
            }
            const msg = error?.response?.data?.message
                || error?.response?.data?.error
                || error?.message
                || 'Failed to join huddle';
            alert(msg);
        },
    });

    // Leave mutation
    const leaveMutation = useMutation({
        mutationFn: () => huddleService.leaveHuddle(id!),
        onSuccess: () => {
            refetch();
            queryClient.invalidateQueries({ queryKey: ['feed'] });
            queryClient.invalidateQueries({ queryKey: ['huddleParticipants', id] });
        },
        onError: () => {
            // Creator leaving cancels the huddle — navigate back
            navigate('/feed');
        }
    });

    // Complete mutation
    const completeMutation = useMutation({
        mutationFn: () => huddleService.completeHuddle(id!),
        onSuccess: () => {
            refetch();
        },
    });

    const saveAboutMutation = useMutation({
        mutationFn: () => huddleService.updateHuddle(id!, {
            title: huddle!.title,
            description: aboutDescription,
            lat: huddle!.lat,
            lon: huddle!.lon,
            locationName: huddle!.locationName || '',
            startTime: huddle!.startTime,
            endTime: huddle!.endTime,
            maxParticipants: huddle!.maxParticipants,
            genderFilter: huddle!.genderFilter,
            photoUrl: huddle!.photoUrl,
            externalLink: aboutLink.trim() || undefined,
        } as any),
        onSuccess: () => {
            setIsEditingAbout(false);
            refetch();
        },
        onError: (err: any) => {
            alert(err?.response?.data?.message || 'Failed to save. Try again.');
        },
    });

    const handleShare = async () => {
        if (!huddle) return;

        const shareOptions = {
            title: huddle.title,
            text: `Check out this huddle: ${huddle.title}\nhttps://gullygram.pages.dev/huddles/${huddle.id}`,
            dialogTitle: 'Share Huddle'
        };

        try {
            // Priority 1: Capacitor Native Share
            if (Capacitor.isNativePlatform()) {
                await Share.share(shareOptions);
                return;
            }

            // Priority 2: Web Share API
            if (navigator.share) {
                await navigator.share(shareOptions);
                return;
            }

        } catch (err: any) {
            if (err?.name === 'AbortError') return;
        }
    };

    const handleRateParticipants = async (isCreatorRating: boolean) => {
        try {
            if (isCreatorRating) {
                // Host rates all participants (excluding themselves)
                const list = await huddleService.getParticipants(id!);
                setParticipants(list.filter(p => p.userId !== currentUserId));
            } else {
                // Participant rates only the host
                setParticipants([{
                    userId: huddle!.creator.userId,
                    alias: huddle!.creator.alias,
                    avatarUrl: hostProfile?.avatarUrlAlias,
                }]);
            }
            setShowVibeCheck(true);
        } catch (err) {
            console.error('Failed to load participants for rating', err);
        }
    };

    // ── Loading state ──
    if (isLoading) {
        return (
            <div className="min-h-screen theme-bg flex items-center justify-center">
                <Loader2 className="w-12 h-12 animate-spin text-neon-purple" />
            </div>
        );
    }

    // ── Error state ──
    if (isError || (!isLoading && !huddle)) {
        const apiError = error as any;
        const is404 = apiError?.status === 404;

        return (
            <div className="min-h-screen theme-bg flex flex-col items-center justify-center gap-4 p-6 text-center">
                <AlertCircle className="w-12 h-12 text-red-500 animate-pulse" />
                <h1 className="text-white text-2xl font-black tracking-tight">SIGNAL_LOST</h1>
                <p className="text-gray-400 text-sm max-w-xs mx-auto">
                    {is404
                        ? "The huddle signature you're looking for was not found in this sector. It may have expired or been cancelled."
                        : `An error occurred while connecting to the neural link: ${apiError?.message || 'Unknown Protocol Error'}`}
                </p>
                <button
                    onClick={() => navigate('/feed')}
                    className="mt-6 px-8 py-3 bg-neon-purple text-white rounded-xl font-bold uppercase tracking-widest hover:bg-neon-purple/80 transition-all shadow-[0_0_20px_rgba(139,92,246,0.3)]"
                >
                    Return to Radar
                </button>
            </div>
        );
    }

    // Now huddle is guaranteed to exist
    const h = huddle!;

    const isCreator = currentUserId === h.creator.userId;
    const isCircleOwner = !!(h.circleId && (h.circleOwnerId === currentUserId || h.viewerIsCircleAdminOrOwner));
    const isOpen = h.status === 'OPEN';
    const isFull = h.currentParticipants >= h.maxParticipants;
    const isCompleted = h.status === 'COMPLETED';
    const isCancelled = h.status === 'CANCELLED';
    const emoji = getHuddleEmoji(h.title);
    const statusCfg = statusConfig[h.status] ?? statusConfig.OPEN;
    const isUrgent = new Date(h.startTime).getTime() - Date.now() < 3600000;

    const slotsLeft = h.maxParticipants - h.currentParticipants;
    const hasStarted = new Date(h.startTime).getTime() <= Date.now();
    const canLogRun = h.isJoined && hasStarted && !isCancelled;

    return (
        <div className="min-h-screen theme-bg pb-24 font-sans">
            {/* ── Hero Header ── */}
            <div className="relative theme-surface border-b theme-border overflow-hidden">
                {/* Ambient glow orb */}
                <div className="absolute top-0 right-0 w-64 h-64 bg-neon-purple/10 rounded-full blur-3xl pointer-events-none" />

                <div className="relative z-10 p-4 pb-8 max-w-xl mx-auto pt-[calc(var(--safe-area-top,0px)+0.5rem)]">
                    {/* Back Button */}
                    <button
                        onClick={() => navigate(-1)}
                        className="flex items-center gap-2 theme-text-sec hover:opacity-75 transition-colors mb-6"
                    >
                        <ArrowLeft size={20} />
                        <span className="text-sm font-medium">Back</span>
                    </button>

                    {/* Status + Share Row */}
                    <div className="flex items-center justify-between mb-4">
                        <span className={`text-xs font-bold uppercase tracking-widest px-3 py-1 rounded-full ${statusCfg.bg} ${statusCfg.color}`}>
                            {statusCfg.label}
                        </span>
                        <div className="flex gap-2 items-center">
                            {(isCreator || isCircleOwner) && isOpen && (
                                <button
                                    onClick={() => setIsEditModalOpen(true)}
                                    className="px-3 py-1 text-xs font-bold rounded-lg text-neon-purple border border-neon-purple/30 hover:bg-neon-purple/10 transition-colors"
                                >
                                    Edit
                                </button>
                            )}
                            <button
                                onClick={handleShare}
                                className="p-2 theme-text-sec hover:opacity-75 transition-colors"
                            >
                                <Share2 size={18} />
                            </button>
                        </div>
                    </div>

                    {/* Title */}
                    <div className="flex items-start gap-3 mb-3">
                        <span className="text-4xl">{emoji}</span>
                        <h1 className="text-3xl font-extrabold theme-text tracking-tight leading-tight">
                            {h.title}
                        </h1>
                    </div>

                    {/* Host Info */}
                    <div className="flex items-center gap-3 bg-neon-purple/10 border border-neon-purple/20 p-3 rounded-xl mt-4">
                        <div className="w-10 h-10 rounded-full bg-neon-purple/30 flex items-center justify-center text-neon-purple font-extrabold text-lg shrink-0 overflow-hidden">
                            {hostProfile?.avatarUrlAlias || h.creator.avatarUrl ? (
                                <img src={hostProfile?.avatarUrlAlias ?? h.creator.avatarUrl} alt="Host Avatar" className="w-full h-full object-cover" />
                            ) : (
                                (hostProfile?.alias ?? h.creator.alias ?? 'H').charAt(0).toUpperCase()
                            )}
                        </div>
                        <div className="flex-1">
                            <p className="theme-text font-bold text-sm">
                                {hostProfile?.realName ?? h.creator.alias ?? '—'} {isCreator && <span className="text-[10px] text-neon-green font-semibold ml-1 bg-neon-green/10 px-1.5 py-0.5 rounded">YOU</span>}
                            </p>
                            <p className="theme-text-sec text-xs">@{hostProfile?.alias ?? h.creator.alias}</p>
                        </div>
                        <div className="flex flex-col items-end">
                            <div className="flex items-center gap-1">
                                <Star size={12} className="text-yellow-400" fill="currentColor" />
                                <span className="text-yellow-400 text-xs font-bold">{hostProfile?.karmaScore ?? 4.8}</span>
                            </div>
                            <span className="text-[10px] text-gray-500 uppercase font-semibold">Karma</span>
                        </div>
                    </div>
                </div>
            </div>

            {/* ── Main Content ── */}
            <div className="max-w-xl mx-auto px-4 py-6 space-y-5">

                {/* ── Proof Photo ── */}
                {h.photoUrl && (
                    <div className="glass-card rounded-xl overflow-hidden">
                        <div className="relative">
                            <img src={h.photoUrl} alt="Proof of Place / Work" className="w-full h-48 object-cover" />
                            <div className="absolute bottom-0 left-0 right-0 bg-gradient-to-t from-black/70 to-transparent p-4">
                                <div className="flex items-center gap-2 text-white">
                                    <ImageIcon size={14} />
                                    <span className="text-xs font-bold uppercase tracking-widest">Proof of Place / Work</span>
                                </div>
                            </div>
                        </div>
                    </div>
                )}

                {/* ── Circle Event Badge ── */}
                {h.circleId && (
                    <div
                        className="flex items-center gap-3 p-4 rounded-xl cursor-pointer transition-all hover:opacity-90"
                        style={{
                            backgroundColor: 'rgba(59,130,246,0.08)',
                            border: '1px solid rgba(59,130,246,0.2)',
                        }}
                        onClick={() => navigate(`/circles/${h.circleId}`)}
                    >
                        <div className="w-9 h-9 rounded-full flex items-center justify-center text-lg" style={{ backgroundColor: 'rgba(59,130,246,0.15)' }}>
                            🔵
                        </div>
                        <div className="flex-1">
                            <p className="text-sm font-bold" style={{ color: 'var(--text-primary)' }}>
                                Circle Event — {h.circleName}
                            </p>
                            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                Only circle members can join this huddle
                            </p>
                        </div>
                        <LinkIcon size={14} style={{ color: 'rgba(59,130,246,0.7)' }} />
                    </div>
                )}

                {/* ── Stats Grid ── */}
                <div className="grid grid-cols-2 gap-3">
                    {/* Time */}
                    <div className={`glass-card rounded-xl p-4 ${isUrgent ? 'border border-red-500/30' : ''}`}>
                        <Clock size={16} className={`mb-2 ${isUrgent ? 'text-red-400' : 'text-neon-purple'}`} />
                        <p className="text-xs theme-text-mut mb-1">When</p>
                        <p className={`text-sm font-bold ${isUrgent ? 'text-red-400' : 'theme-text'}`}>
                            {getTimeUntil(h.startTime)}
                        </p>
                        <p className="text-xs theme-text-mut mt-1">
                            {format(new Date(h.startTime), 'MMM d, h:mm a')}
                            {h.endTime && (
                                <span className="ml-1 text-red-400">– {format(new Date(h.endTime), 'h:mm a')}</span>
                            )}
                        </p>
                    </div>

                    {/* Location */}
                    <a
                        href={`https://www.google.com/maps/search/?api=1&query=${h.lat},${h.lon}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="glass-card rounded-xl p-4 block active:opacity-70 transition-opacity"
                    >
                        <MapPin size={16} className="text-neon-green mb-2" />
                        <p className="text-xs theme-text-mut mb-1">Where</p>
                        <p className="text-sm font-bold theme-text truncate">{h.locationName || 'Location TBD'}</p>
                        {h.distanceKm !== undefined && (
                            <p className="text-xs theme-text-mut mt-1">{h.distanceKm.toFixed(1)} km away</p>
                        )}
                        <p className="text-xs mt-2 font-semibold" style={{ color: 'var(--accent)' }}>Open in Maps ↗</p>
                    </a>

                    {/* Route — map + "you are here" */}
                    {h.routeName && (
                        <div className="glass-card rounded-xl p-4">
                            <MapPin size={16} style={{ color: 'var(--accent)' }} className="mb-2" />
                            <p className="text-xs theme-text-mut mb-1">Route</p>
                            <p className="text-sm font-bold theme-text">
                                {h.routeName}{h.routeDistanceKm != null ? ` · ${h.routeDistanceKm} km` : ''}
                            </p>
                            <p className="text-xs theme-text-mut mt-1 mb-3">Auto-credited to checked-in attendees on completion</p>
                            {(() => {
                                try {
                                    const p = h.routePath ? JSON.parse(h.routePath) : null;
                                    return Array.isArray(p) && p.length >= 2 ? <RouteMap path={p} height={220} /> : null;
                                } catch { return null; }
                            })()}
                        </div>
                    )}

                    {/* Coach roster check-in (operators only) */}
                    {h.viewerIsCircleAdminOrOwner && h.circleId && (
                        <RosterCheckin huddleId={h.id} circleId={h.circleId} />
                    )}

                    {/* Participants */}
                    <div className="glass-card rounded-xl p-4">
                        <Users size={16} className="text-neon-blue mb-2" />
                        <p className="text-xs theme-text-mut mb-1">Spots</p>
                        <p className="text-sm font-bold theme-text">
                            {h.currentParticipants}
                            <span className="theme-text-mut font-normal"> / {h.maxParticipants}</span>
                        </p>
                        {isOpen && !isFull && (
                            <p className="text-xs text-neon-green mt-1">{slotsLeft} {slotsLeft === 1 ? 'spot' : 'spots'} left</p>
                        )}
                        {isFull && <p className="text-xs text-yellow-400 mt-1">Full</p>}
                        {!!h.checkedInCount && h.checkedInCount > 0 && (
                            <p className="text-xs mt-1" style={{ color: 'var(--accent)' }}>
                                {h.checkedInCount} checked in
                            </p>
                        )}
                    </div>

                    {/* Gender filter */}
                    <div className="glass-card rounded-xl p-4">
                        <Shield size={16} className="text-orange-400 mb-2" />
                        <p className="text-xs theme-text-mut mb-1">Open to</p>
                        <p className="text-sm font-bold theme-text">{genderFilterLabel[h.genderFilter]}</p>
                    </div>

                    {/* Entry fee */}
                    {h.entryFee != null && Number(h.entryFee) > 0 && (
                        <div className="glass-card rounded-xl p-4">
                            <p className="text-xs theme-text-mut mb-1">Entry Fee</p>
                            <p className="text-sm font-bold" style={{ color: '#FBBF24' }}>₹{Number(h.entryFee)}</p>
                        </div>
                    )}
                </div>

                {/* ── About / Origin ── */}
                <div className="glass-card rounded-xl p-5">
                    <div className="flex items-center justify-between mb-3">
                        <h3 className="text-xs font-bold uppercase tracking-widest theme-text-mut">About</h3>
                        {isCreator && !isEditingAbout && (
                            <button
                                onClick={() => setIsEditingAbout(true)}
                                className="text-xs font-bold px-3 py-1 rounded-lg"
                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                            >
                                ✏️ Edit
                            </button>
                        )}
                    </div>

                    {isEditingAbout ? (
                        <div className="space-y-3">
                            <textarea
                                value={aboutDescription}
                                onChange={(e) => setAboutDescription(e.target.value)}
                                placeholder="Describe the huddle — what to bring, pace, skill level..."
                                rows={3}
                                className="w-full px-3 py-2 rounded-xl text-sm theme-text resize-none focus:outline-none focus:ring-2"
                                style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', '--tw-ring-color': 'var(--accent)' } as React.CSSProperties}
                            />
                            <div className="flex items-center gap-2 px-3 py-2 rounded-xl" style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
                                <LinkIcon size={14} style={{ color: 'var(--accent)', flexShrink: 0 }} />
                                <input
                                    type="url"
                                    value={aboutLink}
                                    onChange={(e) => setAboutLink(e.target.value)}
                                    placeholder="Attach a link (WhatsApp group, Strava route, form...)"
                                    className="w-full bg-transparent border-none focus:outline-none text-sm theme-text"
                                />
                            </div>
                            <div className="flex gap-2">
                                <button
                                    onClick={() => saveAboutMutation.mutate()}
                                    disabled={saveAboutMutation.isPending}
                                    className="flex-1 py-2 rounded-xl text-sm font-bold text-white"
                                    style={{ backgroundColor: 'var(--accent)' }}
                                >
                                    {saveAboutMutation.isPending ? 'Saving...' : 'Save'}
                                </button>
                                <button
                                    onClick={() => { setIsEditingAbout(false); setAboutDescription(h.description || ''); setAboutLink(h.externalLink || ''); }}
                                    className="px-4 py-2 rounded-xl text-sm font-semibold theme-text-sec"
                                    style={{ border: '1px solid var(--border-subtle)' }}
                                >
                                    Cancel
                                </button>
                            </div>
                        </div>
                    ) : (
                        <>
                            {h.description ? (
                                <p className="theme-text text-sm leading-relaxed mb-3">{h.description}</p>
                            ) : isCreator ? (
                                <p className="text-sm theme-text-mut mb-3 italic">No description yet. Tap Edit to add one.</p>
                            ) : null}

                            {h.externalLink && (
                                <a
                                    href={h.externalLink}
                                    target="_blank"
                                    rel="noopener noreferrer"
                                    className="flex items-center gap-2 text-sm font-semibold mb-3 hover:opacity-80 transition-opacity"
                                    style={{ color: 'var(--accent)' }}
                                >
                                    <LinkIcon size={14} />
                                    <span className="truncate">{h.externalLink.replace(/^https?:\/\//, '')}</span>
                                    <span className="flex-shrink-0">↗</span>
                                </a>
                            )}
                        </>
                    )}

                    <div className="flex items-center gap-2 text-xs font-semibold px-3 py-2 rounded-lg" style={{
                        backgroundColor: h.circleId ? 'rgba(59,130,246,0.08)' : 'rgba(139,92,246,0.08)',
                        color: h.circleId ? '#3B82F6' : '#8B5CF6',
                        border: `1px solid ${h.circleId ? 'rgba(59,130,246,0.15)' : 'rgba(139,92,246,0.15)'}`,
                    }}>
                        {h.circleId ? (
                            <>
                                🔵 Created as a Circle Event for <span
                                    className="underline cursor-pointer"
                                    onClick={() => navigate(`/circles/${h.circleId}`)}
                                >{h.circleName}</span>
                            </>
                        ) : (
                            <>⚡ Created via Quick Start</>
                        )}
                    </div>
                </div>

                {/* ── Registered (RSVP roster) ── */}
                <div className="glass-card rounded-xl p-5">
                    <div className="flex items-center justify-between mb-3">
                        <h3 className="text-xs font-bold uppercase tracking-widest theme-text-mut">
                            Registered ({rsvpList.length})
                        </h3>
                        <span className="text-[11px] theme-text-mut">
                            {h.currentParticipants} / {h.maxParticipants} spots
                        </span>
                    </div>
                    {rsvpList.length === 0 ? (
                        <p className="text-sm theme-text-mut italic">
                            No one's RSVP'd yet. Be the first!
                        </p>
                    ) : (
                        <div className="flex flex-wrap gap-3">
                            {rsvpList.map((p) => {
                                const isHost = p.userId === h.creator.userId;
                                const isMe = currentUserId && p.userId === currentUserId;
                                return (
                                    <button
                                        key={p.userId}
                                        type="button"
                                        onClick={() => isAuthenticated && navigate(`/people/${p.userId}`)}
                                        className="flex items-center gap-2 px-2.5 py-1.5 rounded-full text-left transition-opacity active:opacity-70"
                                        style={{
                                            backgroundColor: 'var(--bg-hover)',
                                            border: '1px solid var(--border-subtle)',
                                            cursor: isAuthenticated ? 'pointer' : 'default',
                                        }}
                                    >
                                        <div className="w-7 h-7 rounded-full overflow-hidden flex items-center justify-center font-bold text-xs shrink-0"
                                            style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}>
                                            {p.avatarUrl ? (
                                                <img src={p.avatarUrl} alt={p.alias} className="w-full h-full object-cover" />
                                            ) : (
                                                (p.alias?.[0] ?? '?').toUpperCase()
                                            )}
                                        </div>
                                        <div className="flex flex-col leading-tight min-w-0">
                                            <span className="text-xs font-semibold theme-text truncate max-w-[140px]">
                                                {p.realName?.trim() || p.alias}
                                            </span>
                                            {p.realName?.trim() && (
                                                <span className="text-[10px] theme-text-mut truncate max-w-[140px]">
                                                    @{p.alias}
                                                </span>
                                            )}
                                        </div>
                                        {isHost && (
                                            <span className="text-[9px] font-bold uppercase tracking-wide px-1.5 py-0.5 rounded"
                                                style={{ backgroundColor: 'rgba(139,92,246,0.15)', color: '#8B5CF6' }}>
                                                Host
                                            </span>
                                        )}
                                        {isMe && !isHost && (
                                            <span className="text-[9px] font-bold uppercase tracking-wide px-1.5 py-0.5 rounded"
                                                style={{ backgroundColor: 'rgba(16,185,129,0.15)', color: '#10B981' }}>
                                                You
                                            </span>
                                        )}
                                    </button>
                                );
                            })}
                        </div>
                    )}
                </div>

                {/* ── Time Details ── */}
                <div className="glass-card rounded-xl p-5">
                    <h3 className="text-xs font-bold uppercase tracking-widest theme-text-mut mb-3">Schedule</h3>
                    <div className="space-y-2">
                        <div className="flex items-center justify-between text-sm">
                            <span className="theme-text-sec flex items-center gap-2">
                                <Calendar size={14} /> Starts
                            </span>
                            <span className="theme-text font-medium">
                                {format(new Date(h.startTime), 'EEE, MMM d · h:mm a')} – {format(new Date(h.endTime), 'h:mm a')}
                            </span>
                        </div>
                        <div className="flex items-center justify-between text-sm">
                            <span className="theme-text-sec flex items-center gap-2">
                                <Calendar size={14} /> Ends
                            </span>
                            <span className="theme-text font-medium">
                                {format(new Date(h.startTime), 'EEE, MMM d · h:mm a')} – {format(new Date(h.endTime), 'h:mm a')}
                            </span>
                        </div>
                    </div>
                </div>

                {/* ── Cancelled notice ── */}
                {isCancelled && (
                    <div className="bg-red-500/10 border border-red-500/30 rounded-xl p-4 flex items-center gap-3">
                        <AlertCircle size={20} className="text-red-400 shrink-0" />
                        <p className="text-red-400 text-sm font-medium">This huddle has been cancelled.</p>
                    </div>
                )}

                {/* ── Completed notice ── */}
                {isCompleted && (
                    <div className="bg-blue-500/10 border border-blue-500/30 rounded-xl p-4 flex items-center gap-3">
                        <CheckCircle size={20} className="text-blue-400 shrink-0" />
                        <p className="text-blue-400 text-sm font-medium">This huddle is complete. Great session!</p>
                    </div>
                )}
            </div>

            {/* ── Action Bar (Inline, Theme-Aware) ── */}
            {!isCancelled && (
                <div className="mt-8 mb-8" style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', borderRadius: '1rem', padding: '1rem', boxShadow: 'var(--shadow-md)' }}>
                    <div className="space-y-3">
                        {/* Owner/Circle-Owner: Start Check-in QR */}
                        {(isCreator || isCircleOwner) && isOpen && (
                            <button
                                onClick={() => setShowQR(true)}
                                className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-wide transition-all text-white"
                                style={{ background: 'linear-gradient(135deg, #e85d00, #fc4c02)' }}
                            >
                                📲 Start Check-in QR
                            </button>
                        )}

                        {/* Any joined participant (incl. owner/circle-owner): Scan to Check In */}
                        {h.isJoined && isOpen && (
                            <button
                                onClick={() => setShowScan(true)}
                                className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-wide transition-all text-white"
                                style={{ background: 'linear-gradient(135deg, #e85d00, #fc4c02)' }}
                            >
                                📷 Scan to Check In
                            </button>
                        )}

                        {/* Still-open huddle: anyone (joined, non-joined logged-in, or
                            anonymous share-link viewer) can forward to WhatsApp. This
                            is the viral loop — it must run even from people who never
                            sign up. Copy adapts to whether the sharer has RSVP'd. */}
                        {isOpen && (() => {
                            const spotsLeft = h.maxParticipants - h.currentParticipants;
                            const feeStr = h.entryFee ? `₹${h.entryFee} entry` : 'Free';
                            const timeStr = h.startTime ? format(new Date(h.startTime), 'EEE, d MMM · h:mm a') : '';
                            const inviteText = [
                                `🏃 ${h.title}`,
                                [h.locationName, timeStr].filter(Boolean).join(' · '),
                                `👥 ${spotsLeft > 0 ? `${spotsLeft} spots left` : 'Almost full'} · ${feeStr}`,
                                ``,
                                h.isJoined ? `I'm in — come join me 💪` : `Looks solid, join us 👇`,
                            ].filter(s => s !== undefined).join('\n');
                            return (
                                <WhatsAppShareButton
                                    text={inviteText}
                                    url={buildShareEntityUrl('huddle', h.id)}
                                    source="rsvp_invite"
                                    sharerId={currentUserId || undefined}
                                    label="Invite a friend on WhatsApp"
                                    fullWidth
                                />
                            );
                        })()}

                        {/* Creator Actions */}
                        {(isCreator || isCircleOwner) && isOpen && (
                            <button
                                onClick={() => {
                                    if (window.confirm('Mark this huddle as complete? Karma will be awarded.')) {
                                        completeMutation.mutate();
                                    }
                                }}
                                disabled={completeMutation.isPending}
                                className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-wide transition-all disabled:opacity-50"
                                style={{ backgroundColor: 'var(--accent)', color: 'white' }}
                            >
                                {completeMutation.isPending ? '⏳ Completing...' : '✅ Complete Huddle'}
                            </button>
                        )}

                        {/* Log Run — joined participants, once huddle has started */}
                        {canLogRun && (
                            <button
                                onClick={() => setShowLogRun(true)}
                                className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-wide transition-all text-white"
                                style={{ background: 'linear-gradient(135deg, #e85d00, #fc4c02)' }}
                            >
                                🏃 Log Your Run
                            </button>
                        )}

                        {/* After-action report — only after huddle is COMPLETED */}
                        {isCompleted && (h.isJoined || isCreator || isCircleOwner) && (
                            <button
                                onClick={() => navigate(`/huddles/${h.id}/report`)}
                                className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-wide transition-all text-white"
                                style={{ background: 'linear-gradient(135deg, #e85d00, #fc4c02)' }}
                            >
                                📋 View After-Action Report
                            </button>
                        )}

                        {/* Rate button — only after huddle is COMPLETED */}
                        {h.isJoined && isCompleted && (
                            <button
                                onClick={() => handleRateParticipants(isCreator)}
                                className="w-full py-3.5 rounded-xl font-bold text-sm uppercase tracking-wide transition-all"
                                style={{
                                    backgroundColor: 'rgba(250, 204, 21, 0.1)',
                                    color: 'rgb(250, 204, 21)',
                                    border: '1px solid rgba(250, 204, 21, 0.3)'
                                }}
                            >
                                {isCreator ? '⭐ Rate Your Participants' : '⭐ Rate Your Host'}
                            </button>
                        )}

                        {/* Not Joined: Join CTA. Anonymous viewers are routed to
                            /signup with the huddle URL stashed so they return here
                            after auth (handled by PostAuthRedirect). */}
                        {!h.isJoined && isOpen && (
                            <button
                                onClick={() => {
                                    if (!isAuthenticated) {
                                        localStorage.setItem('postAuthRedirect', window.location.pathname);
                                        navigate('/signup');
                                        return;
                                    }
                                    joinMutation.mutate();
                                }}
                                disabled={isFull || joinMutation.isPending}
                                className={`w-full py-4 rounded-xl font-extrabold text-base uppercase tracking-widest transition-all ${isFull ? 'cursor-not-allowed opacity-50' : 'text-white'}`}
                                style={{
                                    backgroundColor: isFull ? 'var(--bg-hover)' : 'var(--accent)',
                                    color: isFull ? 'var(--text-muted)' : 'white'
                                }}
                            >
                                {joinMutation.isPending ? '⏳ Joining...' : isFull ? 'HUDDLE FULL' : h.circleId ? '🔵 JOIN CIRCLE HUDDLE' : '🚀 JOIN HUDDLE'}
                            </button>
                        )}
                        {/* Circle join error hint */}
                        {!h.isJoined && isOpen && h.circleId && (
                            <p className="text-center text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
                                You must be a member of <span className="font-bold" style={{ color: '#3B82F6' }}>{h.circleName}</span> to join.
                                <span
                                    className="underline cursor-pointer ml-1"
                                    style={{ color: '#3B82F6' }}
                                    onClick={() => navigate(`/circles/${h.circleId}`)}
                                >Join Circle</span>
                            </p>
                        )}

                        {/* Joined: Leave */}
                        {h.isJoined && (
                            <button
                                onClick={() => {
                                    if (isCreator && window.confirm('Leaving will cancel this huddle for everyone. Continue?')) {
                                        leaveMutation.mutate();
                                    } else if (!isCreator) {
                                        leaveMutation.mutate();
                                    }
                                }}
                                disabled={leaveMutation.isPending}
                                className="w-full py-3 rounded-xl font-medium text-sm transition-all disabled:opacity-50"
                                style={{
                                    backgroundColor: 'transparent',
                                    color: 'var(--text-secondary)',
                                    border: '1px solid var(--border-subtle)'
                                }}
                            >
                                {leaveMutation.isPending ? 'Leaving...' : isCreator ? '🗑 Cancel Huddle' : 'Leave Huddle'}
                            </button>
                        )}

                        {/* Already joined badge */}
                        {h.isJoined && (
                            <div className="flex items-center justify-center gap-2 text-sm font-semibold mt-4" style={{ color: 'var(--accent)' }}>
                                <CheckCircle size={16} />
                                You're in this huddle!
                            </div>
                        )}
                    </div>
                </div>
            )}

            {showVibeCheck && (
                <VibeCheckModal
                    isOpen={showVibeCheck}
                    onClose={() => setShowVibeCheck(false)}
                    huddleId={h.id}
                    huddleTitle={h.title}
                    participants={participants}
                    title={isCreator ? '⭐ Rate Your Participants' : '⭐ Rate Your Host'}
                />
            )}

            {isEditModalOpen && (
                <EditHuddleModal
                    isOpen={isEditModalOpen}
                    onClose={() => setIsEditModalOpen(false)}
                    huddle={h}
                    isCircleOwner={isCircleOwner}
                />
            )}

            <DiscoverNearbyCirclesModal
                isOpen={showDiscoverModal}
                onClose={() => setShowDiscoverModal(false)}
                lat={h.lat}
                lon={h.lon}
                excludeCircleId={h.circleId}
            />


            {showQR && (
                <HuddleQRScreen
                    huddleId={h.id}
                    huddleTitle={h.title}
                    circleName={h.circleName ?? ''}
                    locationName={h.locationName ?? ''}
                    onClose={() => setShowQR(false)}
                />
            )}

            {showScan && (
                <HuddleScanScreen
                    huddleId={h.id}
                    huddleTitle={h.title}
                    circleName={h.circleName ?? ''}
                    locationName={h.locationName ?? ''}
                    onSuccess={(result) => { setShowScan(false); setCheckInResult(result); refetch(); }}
                    onClose={() => setShowScan(false)}
                />
            )}

            {showLogRun && (
                <LogRunModal
                    isOpen={showLogRun}
                    onClose={() => setShowLogRun(false)}
                    huddleId={h.id}
                    circleId={h.circleId}
                />
            )}

            {checkInResult && (
                <CheckInSuccessScreen
                    result={checkInResult}
                    huddleTitle={h.title}
                    circleName={h.circleName ?? ''}
                    onClose={() => setCheckInResult(null)}
                />
            )}

            {/* T-2h owner reminder modal — fired by the HUDDLE_REMINDER_OWNER push.
                Owner taps push → lands here with ?remind=1 → forwards to WhatsApp group. */}
            {showRemindModal && (isCreator || isCircleOwner) && (
                <div
                    className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-4"
                    style={{ backgroundColor: 'rgba(0,0,0,0.55)' }}
                    onClick={() => { setShowRemindModal(false); setSearchParams({}); }}
                >
                    <div
                        className="w-full max-w-md rounded-2xl p-5 space-y-4"
                        style={{ backgroundColor: 'var(--bg-base)', border: '1px solid var(--border-subtle)' }}
                        onClick={(e) => e.stopPropagation()}
                    >
                        <div className="flex items-start justify-between gap-3">
                            <div>
                                <h3 className="text-lg font-extrabold" style={{ color: 'var(--text-primary)' }}>
                                    Starts in 2 hours
                                </h3>
                                <p className="text-sm mt-1" style={{ color: 'var(--text-muted)' }}>
                                    Forward a reminder to your WhatsApp group — most check-ins happen in the last 2 hours.
                                </p>
                            </div>
                            <button
                                onClick={() => { setShowRemindModal(false); setSearchParams({}); }}
                                className="p-1 rounded-lg hover:bg-white/5"
                                style={{ color: 'var(--text-muted)' }}
                                aria-label="Close"
                            >✕</button>
                        </div>
                        <div
                            className="rounded-xl p-3 text-sm font-medium"
                            style={{
                                backgroundColor: 'var(--bg-input)',
                                border: '1px solid var(--border-subtle)',
                                color: 'var(--text-primary)',
                            }}
                        >
                            ⏰ Reminder: {h.title}
                            {h.locationName ? ` at ${h.locationName}` : ''}
                            {h.startTime ? ` starts in 2 hours.` : ''}
                            <br />
                            Check in when you arrive 👇
                        </div>
                        <WhatsAppShareButton
                            text={[
                                `⏰ ${h.title} — starting at ${format(new Date(h.startTime), 'h:mm a')}`,
                                h.locationName ? `📍 ${h.locationName}` : '',
                                ``,
                                `Scan the QR at the spot to check in 👇`,
                            ].filter(Boolean).join('\n')}
                            url={buildShareEntityUrl('huddle', h.id)}
                            source="reminder"
                            sharerId={currentUserId || undefined}
                            label="Forward to WhatsApp group"
                            fullWidth
                        />
                    </div>
                </div>
            )}
        </div>
    );
};
