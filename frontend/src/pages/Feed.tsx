import React, { useEffect, useState } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { RefreshCw, Loader, MapPin, Clock, Users, ChevronDown, Star } from 'lucide-react';
import { feedService, FeedResponse, Huddle, Circle, ProofStats } from '@/services/feedService';
import { format } from 'date-fns';
import { huddleService } from '@/services/huddleService';
import { circleService } from '@/services/circleService';
import { interestService } from '@/services/interestService';
import { HuddleMap } from '@/components/huddles/HuddleMap';

import { useAuthStore } from '@/store/authStore';
import { useLocationStore } from '@/store/locationStore';
import { ComingSoonView } from '@/components/ComingSoonView';
import { LocationSettings } from '@/components/LocationSettings';
import { HomeSwitch } from '@/components/HomeSwitch';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';

// --- Helper: Time Until Start ---
const getTimeUntil = (startTime: string): string => {
    const diff = new Date(startTime).getTime() - Date.now();
    if (diff < 0) return 'Started';
    const mins = Math.floor(diff / 60000);
    if (mins < 60) return `Starts in ${mins} min`;
    const hours = Math.floor(mins / 60);
    if (hours < 24) return `In ${hours}h ${mins % 60}m`;
    return `Tomorrow ${new Date(startTime).toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit' })}`;
};

// --- Interest Emoji Map ---
const interestEmojis: Record<string, string> = {
    'badminton': '🏸', 'photography': '📷', 'chai': '☕', 'running': '🏃',
    'cricket': '🏏', 'football': '⚽', 'music': '🎵', 'dance': '💃',
    'cooking': '🍳', 'food': '🍕', 'travel': '✈️', 'gaming': '🎮',
    'fitness': '💪', 'yoga': '🧘', 'cycling': '🚴', 'reading': '📚',
    'movies': '🎬', 'art': '🎨', 'technology': '💻', 'fashion': '👗',
    'bodybuilding': '🏋️', 'books': '📖', 'sports': '🏅',
};

// --- HUDDLE CARD (Dark Neon Design) ---
const HuddleCard: React.FC<{
    huddle: Huddle;
    onJoin: (id: string) => void;
    isHighlighted?: boolean;
    matchesInterests?: boolean;
    index: number;
}> = ({ huddle, onJoin, isHighlighted = false, matchesInterests = false, index }) => {
    const navToDetail = useNavigate();
    const isUrgent = new Date(huddle.startTime).getTime() - Date.now() < 3600000; // < 1 hour
    const isFull = huddle.currentParticipants >= huddle.maxParticipants && huddle.maxParticipants > 0;

    // Pick emoji from title
    const titleLower = huddle.title.toLowerCase();
    const matchedEmoji = Object.entries(interestEmojis).find(([key]) => titleLower.includes(key))?.[1] || '🎯';

    return (
        <div
            className={`rounded-xl p-5 transition-all card-enter theme-surface theme-shadow cursor-pointer ${isHighlighted ? 'ring-2 ring-purple-500 shadow-[0_0_15px_rgba(168,85,247,0.4)]' : ''
                }`}
            style={{ animationDelay: `${index * 80}ms`, border: isHighlighted ? 'none' : '1px solid var(--border-subtle)' }}
            onClick={() => navToDetail(`/huddles/${huddle.id}`)}
        >
            {/* Top badges row */}
            <div className="flex justify-between items-center mb-3">
                <span className={`text-[10px] font-bold uppercase tracking-widest px-2 py-0.5 rounded ${isHighlighted
                    ? 'text-purple-600 bg-purple-500/10'
                    : 'theme-text-sec bg-purple-500/5'
                    }`}>
                    {isHighlighted ? 'HIGHLIGHTED' : 'NORMAL'}
                </span>
                {matchesInterests && (
                    <span className="text-[10px] text-orange-400 flex items-center gap-1">
                        🎯 Matches your interests
                    </span>
                )}
                {huddle.circleName && (
                    <span className="text-[10px] font-bold text-blue-400 bg-blue-500/10 px-2 py-0.5 rounded flex items-center gap-1">
                        🔵 {huddle.circleName}
                    </span>
                )}
            </div>

            {/* Title */}
            <h3 className="text-xl font-extrabold theme-text mb-2 tracking-tight">
                {matchedEmoji} {huddle.title.toUpperCase()}
            </h3>

            {/* Meta row */}
            <div className="flex flex-col gap-1 mb-3">
                <div className="flex flex-wrap items-center gap-2 text-sm theme-text-sec">
                    <div className="flex items-center gap-1">
                        <Clock size={13} className={isUrgent ? 'text-red-400' : 'theme-text-mut'} />
                        <span className={isUrgent ? 'text-red-400 font-semibold' : ''}>
                            {getTimeUntil(huddle.startTime)}
                        </span>
                    </div>
                    <span className="theme-text-mut">·</span>
                    <div className="flex items-center gap-1">
                        <MapPin size={13} className="theme-text-mut" />
                        <span>{huddle.distanceKm ? huddle.distanceKm.toFixed(1) : '?'}km away</span>
                    </div>
                </div>
                {/* End time */}
                <div className="flex items-center gap-1 mt-0.5 text-[10px] sm:text-xs font-semibold theme-text-mut whitespace-nowrap overflow-hidden text-ellipsis">
                    <Clock className="w-3 h-3 flex-shrink-0" />
                    <span>Ends {huddle.endTime ? format(new Date(huddle.endTime), 'h:mm a') : '--'}</span>
                </div>
            </div>
            {/* Spots + Host */}
            <div className="flex items-center gap-3 text-sm theme-text-sec mb-4">
                <div className="flex items-center gap-1">
                    <Users size={13} className="theme-text-mut" />
                    <span>{huddle.currentParticipants}/{huddle.maxParticipants > 0 ? huddle.maxParticipants : '∞'} spots</span>
                </div>
                <span className="theme-text-mut">·</span>
                <span>Host: {huddle.creator.alias}</span>
                <span className="flex items-center gap-0.5 text-yellow-400">
                    <Star size={11} fill="currentColor" /> 4.8
                </span>
            </div>
            {huddle.hostAlias && huddle.hostId && huddle.hostId !== huddle.creator.userId && (
                <div className="mb-3 -mt-2">
                    <span
                        className="inline-block text-[10px] font-bold uppercase tracking-wider px-2 py-1 rounded-full"
                        style={{
                            backgroundColor: 'rgba(139,92,246,0.1)',
                            color: '#8B5CF6',
                            border: '1px solid rgba(139,92,246,0.25)',
                        }}
                    >
                        Hosted by {huddle.hostAlias}
                    </span>
                </div>
            )}

            {/* Action Button */}
            <div onClick={e => e.stopPropagation()}>
                {huddle.isJoined ? (
                    <button className="bg-green-500/20 text-green-600 font-bold text-sm px-5 py-2 rounded-lg border border-green-500/30 cursor-default">
                        Joined ✓
                    </button>
                ) : isFull ? (
                    <button className="theme-surface text-gray-500 font-bold text-sm px-5 py-2 rounded-lg border theme-border cursor-default">
                        Full
                    </button>
                ) : isHighlighted ? (
                    <button
                        onClick={() => onJoin(huddle.id)}
                        className="bg-green-500 text-white font-bold text-sm px-6 py-2 rounded-lg hover:bg-green-600 transition-all shadow-md"
                    >
                        JOIN NOW ✅
                    </button>
                ) : (
                    <button
                        onClick={() => navToDetail(`/huddles/${huddle.id}`)}
                        className="text-white font-bold text-sm px-6 py-2 rounded-lg transition-all shadow-md"
                        style={{ backgroundColor: 'var(--accent)' }}
                    >
                        VIEW →
                    </button>
                )}
            </div>
        </div >
    );
};

// --- CIRCLE CARD (Dark Theme) ---
const CircleCard: React.FC<{ circle: Circle; index: number }> = ({ circle, index }) => {
    const navigate = useNavigate();
    return (
        <div
            className="theme-surface theme-shadow rounded-xl p-5 card-enter cursor-pointer hover:border-orange-500/50 transition-all"
            style={{ animationDelay: `${index * 80}ms`, border: '1px solid var(--border-subtle)' }}
            onClick={() => navigate(`/circles/${circle.id}`)}
        >
            <div className="flex justify-between items-start mb-2">
                <span className="text-[10px] font-bold uppercase tracking-widest text-orange-500 bg-orange-500/10 px-2 py-0.5 rounded">
                    RECURRING
                </span>
            </div>
            <h3 className="text-lg font-bold theme-text mb-1">{circle.name}</h3>
            <p className="theme-text-sec text-sm mb-3 line-clamp-2">{circle.description}</p>
            <button
                onClick={e => { e.stopPropagation(); navigate(`/circles/${circle.id}`); }}
                className="text-sm font-semibold flex items-center gap-1 hover:opacity-80 transition-colors"
                style={{ color: 'var(--accent)' }}
            >
                View Circle →
            </button>
        </div>
    );
};

// --- PROOF CARD (Dark Theme) ---
const ProofCard: React.FC<{ stats: ProofStats; index: number }> = ({ stats, index }) => {
    return (
        <div
            className="theme-surface theme-shadow rounded-xl p-6 text-center card-enter"
            style={{ animationDelay: `${index * 80}ms`, border: '1px solid var(--border-subtle)' }}
        >
            <p className="theme-text-sec text-sm font-medium">Nothing active right now, but...</p>
            <h4 className="theme-text font-bold text-lg mt-1">
                {stats.huddlesCompletedLast7Days} Huddles happened here recently.
            </h4>
            <div className="text-xs theme-text-sec mt-2">
                Top Activity: <span className="font-semibold" style={{ color: 'var(--accent)' }}>{stats.topActivity || 'Unknown'}</span>
            </div>
        </div>
    );
};

// --- MAIN PAGE ---
export const Feed: React.FC = () => {
    const navigate = useNavigate();
    const { isAuthenticated } = useAuthStore();
    const queryClient = useQueryClient();
    const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);

    // Global Location State
    const {
        coords,
        radius,
        addressLabel,
        isSupportedZone,
        setLocation
    } = useLocationStore();

    const location = useLocation();
    const [interestBoost, setInterestBoost] = useState<boolean>(true);
    const [showSettings, setShowSettings] = useState(false);

    // Determine tab from URL
    const isHuddleRoute = location.pathname === '/huddles';
    const [feedTab, setFeedTab] = useState<'feed' | 'huddle' | 'circles'>(isHuddleRoute ? 'huddle' : 'feed');

    useEffect(() => {
        if (location.pathname === '/huddles') setFeedTab('huddle');
        else if (location.pathname === '/feed') setFeedTab('feed');
    }, [location.pathname]);

    // Initial Location Check
    useEffect(() => {
        if (!isAuthenticated) {
            navigate('/login');
            return;
        }

        if (!coords && 'geolocation' in navigator) {
            navigator.geolocation.getCurrentPosition(
                (position) => {
                    setLocation(
                        { lat: position.coords.latitude, lon: position.coords.longitude },
                        'Current Location',
                        'GPS'
                    );
                },
                (error) => {
                    console.error('Location error:', error);
                    setLocation({ lat: 12.9698, lon: 77.7499 }, 'Whitefield, Bangalore', 'MANUAL');
                },
                { timeout: 5000, enableHighAccuracy: false }
            );
        }
    }, [isAuthenticated, navigate, coords, setLocation]);

    // --- User's Interests ---
    const { data: myInterests } = useQuery({
        queryKey: ['myInterests'],
        queryFn: interestService.getMyInterests,
        enabled: isAuthenticated && feedTab === 'feed',
    });

    // --- Feed Query (New 3-Layer) ---
    const {
        data: feedResponse,
        isLoading: isLoadingFeed,
        isError: isErrorFeed,
        refetch: refetchFeed,
    } = useQuery<FeedResponse>({
        queryKey: ['feed', coords, radius, interestBoost],
        queryFn: () => feedService.getFeed({
            lat: coords!.lat,
            lon: coords!.lon,
            radiusKm: radius,
            interestBoost
        }),
        enabled: !!coords && isSupportedZone && feedTab === 'feed',
    });

    // --- Huddle Query (Map View) ---
    const {
        data: huddlesRaw,
        isLoading: isLoadingHuddles
    } = useQuery({
        queryKey: ['huddles', coords, radius],
        queryFn: () => huddleService.getNearbyHuddles(coords!.lat, coords!.lon, radius),
        enabled: !!coords && feedTab === 'huddle',
        refetchInterval: 60 * 1000,
    });
    // Client-side filter: remove huddles whose endTime has already passed
    // new Date(h.endTime) interprets the naive datetime string as local IST time,
    // which is correct since the frontend also saves time in local IST.
    const huddlesData = huddlesRaw?.filter(h => !h.endTime || new Date(h.endTime) > new Date());

    // --- Circles Query ---
    const { data: myCircles, isLoading: isLoadingCircles } = useQuery({
        queryKey: ['myCircles'],
        queryFn: circleService.getMyCircles,
        enabled: feedTab === 'circles',
    });

    // Join Huddle Mutation
    const joinHuddleMutation = useMutation({
        mutationFn: (huddleId: string) => huddleService.joinHuddle(huddleId),
        onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ['feed'] });
            queryClient.invalidateQueries({ queryKey: ['huddles'] });
        },
        onError: (error) => {
            console.error("Failed to join huddle:", error);
        }
    });

    const handleJoinHuddle = (huddleId: string) => {
        if (!isAuthenticated) {
            navigate('/login');
            return;
        }
        joinHuddleMutation.mutate(huddleId);
    };

    const handleRefresh = () => {
        if (feedTab === 'feed') refetchFeed();
        if (feedTab === 'huddle') queryClient.invalidateQueries({ queryKey: ['huddles'] });
    };

    if (!coords) {
        return (
            <div className="min-h-screen theme-bg flex items-center justify-center">
                <Loader className="w-12 h-12 animate-spin mx-auto" style={{ color: 'var(--accent)' }} />
            </div>
        );
    }

    // BETA ZONE BLOCKER
    if (!isSupportedZone) {
        return (
            <div className="min-h-screen theme-bg pb-20">
                <div className="theme-surface theme-border border-b sticky top-0 z-10 px-4 py-4 flex justify-between items-center">
                    <h1 className="text-xl font-bold theme-text">GullyGram Beta</h1>
                    <button onClick={() => setShowSettings(true)} className="text-sm font-semibold" style={{ color: 'var(--accent)' }}>
                        {addressLabel}
                    </button>
                </div>
                <ComingSoonView onChangeLocation={() => setShowSettings(true)} />
                {showSettings && (
                    <div className="fixed inset-0 bg-black/70 z-50 flex items-center justify-center p-4">
                        <div className="w-full max-w-md">
                            <LocationSettings onClose={() => setShowSettings(false)} />
                        </div>
                    </div>
                )}
            </div>
        );
    }

    // Derive short location name
    const shortLocation = addressLabel.split(',')[0].trim();

    return (
        <div className="min-h-screen theme-bg theme-text pb-20 font-sans relative overflow-hidden">
            {/* Tactical Overlay */}
            <div className="scanline" />

            {/* ===== HEADER: GullyGram Branding ===== */}
            <div className="theme-surface theme-shadow sticky top-0 z-20 pt-safe pb-4 border-b theme-border" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.5rem)' }}>
                <div className="max-w-2xl mx-auto px-4">
                    {/* Brand + Refresh */}
                    <div className="flex items-center justify-between mb-2">
                        <div className="flex flex-col">
                            <h1 className="text-3xl font-black tracking-tighter">
                                <span className="theme-text">GULLY</span>
                                <span style={{ color: 'var(--accent)' }}>GRAM</span>
                            </h1>
                            <div className="flex items-center gap-2 mt-1">
                                <span className="h-1.5 w-1.5 rounded-full bg-green-500 animate-pulse" />
                                <span className="text-[10px] font-bold text-green-500 uppercase tracking-widest">System Online</span>
                            </div>
                        </div>
                        <button
                            onClick={handleRefresh}
                            disabled={isLoadingFeed}
                            className="p-3 theme-surface rounded-xl theme-text-sec hover:opacity-80 transition-all theme-hover"
                            style={{ border: '1px solid var(--border-subtle)' }}
                        >
                            <RefreshCw className={`w-5 h-5 ${isLoadingFeed ? 'animate-spin' : ''}`} />
                        </button>
                    </div>

                    {/* Society ⇄ Feed switch (only for society residents) */}
                    <div className="mb-3"><HomeSwitch current="feed" /></div>

                    {/* Sensor Readout (Location) */}
                    <button
                        onClick={() => setShowSettings(true)}
                        className="flex items-center gap-2 px-3 py-2 theme-surface rounded-lg text-xs theme-text-sec hover:opacity-80 transition-all group mb-4 theme-hover"
                        style={{ border: '1px solid var(--border-subtle)' }}
                    >
                        <div className="flex items-center gap-1.5 border-r theme-border pr-2" style={{ borderColor: 'var(--border-subtle)' }}>
                            <MapPin size={12} style={{ color: 'var(--accent)' }} />
                            <span className="font-bold tracking-tight uppercase theme-text">{shortLocation}</span>
                        </div>
                        <div className="flex items-center gap-1.5 pl-1">
                            <span className="text-[10px] theme-text-mut font-mono">RADAR_RANGE:</span>
                            <span className="font-bold font-mono" style={{ color: 'var(--accent)' }}>{radius}KM</span>
                        </div>
                        <ChevronDown size={14} className="theme-text-mut transition-transform group-hover:translate-y-0.5" />
                    </button>

                    {/* Navigation Tabs */}
                    <div className="flex gap-8">
                        {['feed', 'huddle', 'circles'].map((tab) => (
                            <button
                                key={tab}
                                onClick={() => setFeedTab(tab as any)}
                                className={`text-xs font-black uppercase tracking-[0.2em] pb-2 transition-all border-b-2 ${feedTab === tab
                                    ? 'theme-border-active opacity-100 glow-text'
                                    : 'border-transparent theme-text-sec hover:opacity-80'
                                    }`}
                                style={feedTab === tab ? { borderColor: 'var(--accent)', color: 'var(--accent)' } : {}}
                            >
                                {tab}
                            </button>
                        ))}
                    </div>
                </div>
            </div>

            {/* ===== CONTENT AREA ===== */}
            <div className="max-w-2xl mx-auto px-4 py-8 relative z-10">

                {feedTab === 'feed' && (
                    <>
                        {/* ===== MY OPERATIONS — Interest Tags ===== */}
                        <div className="mb-8">
                            <div className="flex items-center justify-between mb-4">
                                <h2 className="text-[10px] font-black theme-text-sec uppercase tracking-[0.3em] flex items-center gap-2">
                                    <div className="h-1 w-4" style={{ backgroundColor: 'var(--accent)' }} />
                                    Active Priorities
                                </h2>
                                <button
                                    onClick={() => setInterestBoost(!interestBoost)}
                                    className={`text-[9px] font-black px-3 py-1 rounded border transition-all ${interestBoost
                                        ? 'theme-surface theme-shadow'
                                        : 'theme-surface theme-text-mut'
                                        }`}
                                    style={interestBoost ? { color: 'var(--accent)', borderColor: 'var(--accent)' } : { borderColor: 'var(--border-subtle)' }}
                                >
                                    {interestBoost ? 'INTEREST_BOOST: ACTIVE' : 'INTEREST_BOOST: DISENGAGED'}
                                </button>
                            </div>
                            <div className="flex gap-3 overflow-x-auto hide-scrollbar pb-2">
                                {myInterests && myInterests.length > 0 ? (
                                    myInterests.map((interest) => (
                                        <span
                                            key={interest.id}
                                            className="interest-pill theme-surface flex items-center gap-2 px-4 py-2 rounded-lg text-xs theme-text whitespace-nowrap flex-shrink-0 transition-all hover:scale-105"
                                            style={{ border: '1px solid var(--border-subtle)' }}
                                        >
                                            <span className="text-base">{interestEmojis[interest.name.toLowerCase()] || '🎯'}</span>
                                            <span className="font-bold tracking-tight">{interest.name.toUpperCase()}</span>
                                        </span>
                                    ))
                                ) : (
                                    <div className="theme-surface p-4 rounded-xl w-full text-center" style={{ border: '1px solid var(--border-subtle)' }}>
                                        <span className="theme-text-mut text-[10px] font-bold uppercase tracking-widest">No Priority Data. Update Interests.</span>
                                    </div>
                                )}
                            </div>
                        </div>

                        {/* ===== MAIN FEED Label ===== */}
                        <div className="flex items-center justify-between mb-6">
                            <div className="flex items-center gap-3">
                                <div className="h-0.5 w-12" style={{ background: 'linear-gradient(90deg, var(--accent), transparent)' }} />
                                <span className="text-[10px] font-black theme-text-mut uppercase tracking-[0.4em]">
                                    Live Ops
                                </span>
                            </div>
                            <button
                                onClick={() => setIsCreateModalOpen(true)}
                                className="group relative px-4 py-1.5"
                            >
                                <div className="absolute inset-0 rounded skew-x-[-12deg] transition-all theme-hover" style={{ backgroundColor: 'var(--badge-bg)', border: '1px solid var(--badge-border)' }} />
                                <span className="relative text-[10px] font-black uppercase tracking-widest" style={{ color: 'var(--accent)' }}>Deploy Huddle</span>
                            </button>
                        </div>
                    </>
                )}

                {/* ===== FEED TAB CONTENT ===== */}
                {feedTab === 'feed' ? (
                    isLoadingFeed ? (
                        <div className="space-y-4">
                            {[1, 2, 3].map(i => (
                                <div key={i} className="h-40 rounded-xl skeleton-dark" />
                            ))}
                        </div>
                    ) : isErrorFeed ? (
                        <div className="text-center py-10 text-red-400 bg-red-400/5 rounded-xl border border-red-400/20 p-6">
                            <p className="font-bold mb-1">Signal Lost</p>
                            <p className="text-sm text-gray-500">Failed to load feed. Pull to retry.</p>
                        </div>
                    ) : !feedResponse?.items || feedResponse.items.length === 0 ? (
                        <div className="text-center py-16">
                            <div className="w-24 h-24 rounded-full theme-surface flex items-center justify-center mx-auto mb-6 relative" style={{ border: '2px solid var(--border-subtle)' }}>
                                <div className="absolute inset-0 rounded-full animate-ping" style={{ border: '1px solid var(--badge-border)' }} />
                                <div className="absolute inset-2 rounded-full animate-ping [animation-delay:0.5s]" style={{ border: '1px solid var(--border-subtle)' }} />
                                <span className="text-4xl filter drop-shadow-lg">📡</span>
                            </div>
                            <h3 className="text-xl font-black theme-text mb-2 tracking-tight">OPERATIONAL_STASIS</h3>
                            <p className="theme-text-sec mb-8 text-[10px] font-bold uppercase tracking-[0.2em] max-w-xs mx-auto">
                                No active signatures detected in your sector. Refresh sensors or initialize a new signal.
                            </p>
                            <button
                                onClick={() => setIsCreateModalOpen(true)}
                                className="group relative px-8 py-3"
                            >
                                <div className="absolute inset-0 rounded skew-x-[-12deg] transition-all shadow-md" style={{ backgroundColor: 'var(--accent)' }} />
                                <span className="relative text-xs font-black text-white uppercase tracking-widest flex items-center gap-2">
                                    Initialize Signal 🚀
                                </span>
                            </button>
                        </div>
                    ) : (
                        /* ===== FEED ITEMS ===== */
                        <div className="space-y-4">
                            {feedResponse.items.map((item, index) => {
                                if (item.type === 'HUDDLE') {
                                    const huddle = item.payload as Huddle;
                                    // Skip expired huddles (timezone-safe client check)
                                    if (huddle.endTime && new Date(huddle.endTime) <= new Date()) return null;
                                    const isHighlighted = item.score > 50;
                                    const matchesInterests = item.score > 30;
                                    return (
                                        <HuddleCard
                                            key={index}
                                            huddle={huddle}
                                            onJoin={handleJoinHuddle}
                                            isHighlighted={isHighlighted}
                                            matchesInterests={matchesInterests}
                                            index={index}
                                        />
                                    );
                                } else if (item.type === 'CIRCLE_recurr') {
                                    return <CircleCard key={index} circle={item.payload as Circle} index={index} />;
                                } else if (item.type === 'PROOF_OF_LIFE') {
                                    return <ProofCard key={index} stats={item.payload as ProofStats} index={index} />;
                                }
                                return null;
                            })}
                        </div>
                    )
                ) : feedTab === 'huddle' ? (
                    <div className="h-[70vh] rounded-xl overflow-hidden theme-border" style={{ border: '1px solid var(--border-subtle)' }}>
                        {isLoadingHuddles ? (
                            <div className="h-full bg-gray-100 flex items-center justify-center theme-text-sec">
                                Loading Operations Map...
                            </div>
                        ) : (
                            <HuddleMap
                                huddles={huddlesData || []}
                                userLat={coords!.lat}
                                userLon={coords!.lon}
                                radiusKm={radius}
                                onJoin={handleJoinHuddle}
                            />
                        )}
                    </div>
                ) : (
                    /* ===== CIRCLES TAB ===== */
                    <div className="space-y-4">
                        <button
                            onClick={() => navigate('/circles/create')}
                            className="w-full theme-surface theme-shadow px-4 py-3 rounded-xl text-sm font-bold transition-all theme-hover"
                            style={{ color: 'var(--accent)', border: '1px solid var(--accent)' }}
                        >
                            + Create Circle
                        </button>
                        {isLoadingCircles ? (
                            <div className="h-20 rounded-xl bg-gray-100" />
                        ) : myCircles?.map((c: any) => (
                            <div
                                key={c.id}
                                onClick={() => navigate(`/circles/${c.id}`)}
                                className="theme-surface p-4 rounded-xl cursor-pointer hover:opacity-80 transition-all theme-shadow"
                                style={{ border: '1px solid var(--border-subtle)' }}
                            >
                                <h4 className="font-bold theme-text">{c.name}</h4>
                                <p className="text-sm theme-text-sec line-clamp-1">{c.description}</p>
                            </div>
                        ))}
                    </div>
                )}
            </div>

            {/* Modals */}
            {showSettings && (
                <div className="fixed inset-0 bg-black/70 z-50 flex items-center justify-center p-4">
                    <LocationSettings onClose={() => setShowSettings(false)} />
                </div>
            )
            }

            <CreateHuddleModal
                isOpen={isCreateModalOpen}
                onClose={() => setIsCreateModalOpen(false)}
            />
        </div >
    );
};
