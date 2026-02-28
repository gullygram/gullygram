import React, { useState } from 'react';
import { useThemeStore } from '@/store/themeStore';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import {
    ArrowLeft, Users, TrendingUp, Calendar, Plus,
    CheckCircle, Loader2, AlertCircle, Star, Lock, Globe, Crown, Image as ImageIcon,
    Megaphone, Send, X
} from 'lucide-react';
import { circleService } from '@/services/circleService';
import { useAuthStore } from '@/store/authStore';
import { useToastStore } from '@/store/toastStore';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { api } from '@/services/api';

export const CircleDetails: React.FC = () => {
    const { theme } = useThemeStore();
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();
    const queryClient = useQueryClient();
    const { userId: currentUserId } = useAuthStore();
    const { addToast } = useToastStore();
    const [joinSuccess, setJoinSuccess] = useState(false);
    const [showCreateHuddle, setShowCreateHuddle] = useState(false);
    const [showBroadcastModal, setShowBroadcastModal] = useState(false);
    const [broadcastContent, setBroadcastContent] = useState('');
    const [activeTab, setActiveTab] = useState<'announcements' | 'moments' | 'members'>('announcements');

    const { data: circle, isLoading, isError } = useQuery({
        queryKey: ['circle', id],
        queryFn: () => circleService.getCircleById(id!),
        enabled: !!id,
    });

    // Fetch host profile by createdBy UUID using /api/people/:userId
    const { data: hostProfile } = useQuery({
        queryKey: ['userProfile', circle?.createdBy],
        queryFn: async () => {
            const res = await api.get(`/people/${circle!.createdBy}`);
            return res.data?.data ?? res.data;
        },
        enabled: !!circle?.createdBy,
    });

    const joinMutation = useMutation({
        mutationFn: () => circleService.joinCircle(id!),
        onSuccess: () => {
            setJoinSuccess(true);
            addToast({ type: 'success', message: "You've joined this circle!" });
            queryClient.invalidateQueries({ queryKey: ['myCircles'] });
            queryClient.invalidateQueries({ queryKey: ['circle', id] });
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
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.response?.data?.message || 'Failed to send broadcast' });
        },
    });

    if (isLoading) {
        return (
            <div className="min-h-screen bg-dark-bg flex items-center justify-center">
                <Loader2 className="w-12 h-12 animate-spin text-neon-purple" />
            </div>
        );
    }

    if (isError || !circle) {
        return (
            <div className="min-h-screen bg-dark-bg flex flex-col items-center justify-center gap-4 p-6">
                <AlertCircle className="w-12 h-12 text-red-400" />
                <p className="text-white text-xl font-bold">Circle not found</p>
                <button
                    onClick={() => navigate(-1)}
                    className="mt-4 px-6 py-3 bg-neon-purple/20 text-neon-purple border border-neon-purple/30 rounded-xl font-semibold hover:bg-neon-purple/30 transition-all"
                >
                    Go Back
                </button>
            </div>
        );
    }

    const isOwner = circle.createdBy === currentUserId;
    const hostAlias = hostProfile?.alias ?? hostProfile?.username ?? null;
    const hostName = hostProfile?.realName ?? hostProfile?.name ?? null;

    return (
        <div className="min-h-screen bg-dark-bg pb-28 font-sans">
            {/* ── Hero Header ── */}
            <div className="relative bg-gradient-to-br from-[#1a0f04] via-[#100a1e] to-dark-bg border-b border-dark-border overflow-hidden">
                {/* Ambient glow */}
                <div className="absolute top-0 right-0 w-64 h-64 bg-orange-500/10 rounded-full blur-3xl pointer-events-none" />

                <div className="relative z-10 p-4 pb-8 max-w-xl mx-auto">
                    <button
                        onClick={() => navigate(-1)}
                        className="flex items-center gap-2 text-gray-400 hover:text-white transition-colors mb-6"
                    >
                        <ArrowLeft size={20} />
                        <span className="text-sm font-medium">Back</span>
                    </button>

                    {/* Circle type badge */}
                    <div className="flex items-center gap-2 mb-3">
                        <span className="flex items-center gap-1 text-xs font-bold uppercase tracking-widest text-orange-400 bg-orange-400/10 border border-orange-400/20 px-3 py-1 rounded-full">
                            {circle.isPublic ? <Globe size={10} /> : <Lock size={10} />}
                            {circle.isPublic ? 'Public Circle' : 'Private Circle'}
                        </span>
                        {circle.pricePerMonth > 0 && (
                            <span className="text-xs font-bold text-yellow-400 bg-yellow-400/10 border border-yellow-400/20 px-3 py-1 rounded-full">
                                ₹{circle.pricePerMonth}/mo
                            </span>
                        )}
                    </div>

                    {/* Title */}
                    <h1 className="text-3xl font-extrabold text-white tracking-tight mb-2">
                        🔵 {circle.name}
                    </h1>
                    <p className="text-gray-400 text-sm leading-relaxed">{circle.description}</p>
                </div>
            </div>

            {/* ── Main Content ── */}
            <div className="max-w-xl mx-auto px-4 py-6 space-y-5">

                {/* ── Stats Grid ── */}
                <div className="grid grid-cols-3 gap-3">
                    <StatCard icon={<Users size={18} />} label="Members" value="–" color="text-neon-blue" />
                    <StatCard icon={<TrendingUp size={18} />} label="Reliability" value="–" color="text-neon-green" />
                    <StatCard icon={<Calendar size={18} />} label="Huddles" value="–" color="text-neon-purple" />
                </div>

                {/* ── Host Card ── */}
                <div className="glass-card rounded-xl p-5">
                    <h3 className="text-xs font-bold uppercase tracking-widest text-gray-500 mb-3 flex items-center gap-1">
                        <Crown size={12} className="text-yellow-400" /> Hosted by
                    </h3>
                    {hostProfile ? (
                        <div className="flex items-center gap-3">
                            <div className="w-11 h-11 rounded-full bg-neon-purple/30 flex items-center justify-center text-neon-purple font-extrabold text-lg shrink-0">
                                {(hostAlias ?? 'H').charAt(0).toUpperCase()}
                            </div>
                            <div>
                                <p className="text-white font-bold text-sm">
                                    {hostName ?? 'Anonymous'} {isOwner && <span className="text-[10px] text-neon-green font-semibold ml-1">(You)</span>}
                                </p>
                                {hostAlias && (
                                    <p className="text-gray-400 text-xs">@{hostAlias}</p>
                                )}
                            </div>
                            {isOwner && (
                                <div className="ml-auto flex items-center gap-1 px-2 py-1 bg-yellow-400/10 border border-yellow-400/20 rounded-full">
                                    <Star size={10} className="text-yellow-400" fill="currentColor" />
                                    <span className="text-[10px] text-yellow-400 font-semibold">Owner</span>
                                </div>
                            )}
                        </div>
                    ) : (
                        <div className="flex items-center gap-3">
                            <div className="w-11 h-11 rounded-full bg-dark-card animate-pulse" />
                            <div className="space-y-1.5">
                                <div className="h-3 w-24 bg-dark-card rounded animate-pulse" />
                                <div className="h-2 w-16 bg-dark-card rounded animate-pulse" />
                            </div>
                        </div>
                    )}
                </div>

                {/* About Section */}
                {circle.description && (
                    <div className="glass-card rounded-xl p-5">
                        <h3 className="text-xs font-bold uppercase tracking-widest text-gray-500 mb-3">About</h3>
                        <p className="text-gray-200 text-sm leading-relaxed">{circle.description}</p>
                    </div>
                )}

                {/* Subscription */}
                {circle.pricePerMonth > 0 && (
                    <div className="glass-card rounded-xl p-5 border border-yellow-400/20">
                        <h3 className="text-xs font-bold uppercase tracking-widest text-gray-500 mb-3">Subscription</h3>
                        <div className="flex items-center justify-between">
                            <div>
                                <p className="text-3xl font-extrabold text-yellow-400">₹{circle.pricePerMonth}</p>
                                <p className="text-xs text-gray-500">per month</p>
                            </div>
                            <div className="flex items-center gap-1 text-yellow-400">
                                <Star size={14} fill="currentColor" />
                                <Star size={14} fill="currentColor" />
                                <Star size={14} fill="currentColor" />
                            </div>
                        </div>
                    </div>
                )}

                {/* Upcoming Huddles */}
                <div className="glass-card rounded-xl p-5">
                    <div className="flex items-center justify-between mb-3">
                        <h3 className="text-lg font-bold text-white">Upcoming Huddles</h3>
                        {isOwner && (
                            <button
                                onClick={() => setShowCreateHuddle(true)}
                                className="flex items-center gap-1 text-[11px] font-bold text-neon-purple bg-neon-purple/10 border border-neon-purple/20 px-3 py-1.5 rounded-full hover:bg-neon-purple/20 transition-all"
                            >
                                <Plus size={12} /> Schedule
                            </button>
                        )}
                    </div>
                    <div className="flex items-center justify-center py-6">
                        <p className="text-sm text-gray-500">No upcoming huddles scheduled.</p>
                    </div>
                </div>

                {/* Flow Tabs */}
                <div className="flex bg-dark-card rounded-lg p-1 border border-dark-border shadow-sm">
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'announcements'
                            ? 'bg-dark-bg text-neon-blue shadow border border-dark-border'
                            : 'text-gray-500 hover:text-gray-300'
                            }`}
                        onClick={() => setActiveTab('announcements')}
                    >
                        Announcements
                    </button>
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'moments'
                            ? 'bg-dark-bg text-neon-purple shadow border border-dark-border'
                            : 'text-gray-500 hover:text-gray-300'
                            }`}
                        onClick={() => setActiveTab('moments')}
                    >
                        Moments
                    </button>
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'members'
                            ? 'bg-dark-bg text-neon-green shadow border border-dark-border'
                            : 'text-gray-500 hover:text-gray-300'
                            }`}
                        onClick={() => setActiveTab('members')}
                    >
                        Members
                    </button>
                </div>

                {/* Tab Content */}
                {activeTab === 'announcements' && (
                    <div className="glass-card rounded-xl p-5 mb-5 border-neon-blue/20">
                        <div className="flex items-center justify-between mb-4">
                            <h3 className="text-lg font-bold text-white flex items-center gap-2">
                                <AlertCircle size={18} className="text-neon-blue" />
                                Host Broadcasts
                            </h3>
                            {isOwner && (
                                <button
                                    onClick={() => setShowBroadcastModal(true)}
                                    className="text-[11px] font-bold text-neon-blue bg-neon-blue/10 border border-neon-blue/20 px-3 py-1.5 rounded-full hover:bg-neon-blue/20 flex items-center gap-1 transition-all"
                                >
                                    <Megaphone size={12} /> New Broadcast
                                </button>
                            )}
                        </div>

                        <div className="text-center py-8 border border-dashed border-dark-border rounded-xl">
                            <p className="text-gray-400 font-mono text-sm mb-1">NO ACTIVE BROADCASTS</p>
                            <p className="text-gray-600 text-xs">The host hasn't transmitted any updates yet.</p>
                        </div>
                    </div>
                )}

                {activeTab === 'moments' && (
                    <div className="glass-card rounded-xl p-5 mb-5 border-neon-purple/20">
                        <div className="flex items-center justify-between mb-3">
                            <h3 className="text-lg font-bold text-white flex items-center gap-2">
                                <ImageIcon size={18} className="text-neon-purple" />
                                Moments
                            </h3>
                            <span className="text-xs text-neon-purple font-semibold bg-neon-purple/10 px-2 py-1 rounded-md border border-neon-purple/20">Coming Soon</span>
                        </div>

                        {/* Placeholder Grid */}
                        <div className="grid grid-cols-3 gap-2 mt-4">
                            <div className="aspect-square bg-dark-bg/50 rounded-lg flex flex-col items-center justify-center border border-dark-border group hover:border-neon-purple/50 transition-colors">
                                <div className="w-8 h-8 rounded-full bg-dark-card flex items-center justify-center mb-1">📷</div>
                                <span className="text-[10px] text-gray-500 group-hover:text-neon-purple transition-colors">Capture</span>
                            </div>
                            <div className="aspect-square bg-dark-bg/50 rounded-lg flex flex-col items-center justify-center border border-dark-border group hover:border-neon-purple/50 transition-colors">
                                <div className="w-8 h-8 rounded-full bg-dark-card flex items-center justify-center mb-1">📸</div>
                                <span className="text-[10px] text-gray-500 group-hover:text-neon-purple transition-colors">Huddle</span>
                            </div>
                            <div className="aspect-square bg-dark-bg/50 rounded-lg flex flex-col items-center justify-center border border-dark-border group hover:border-neon-purple/50 transition-colors">
                                <div className="w-8 h-8 rounded-full bg-dark-card flex items-center justify-center mb-1">✨</div>
                                <span className="text-[10px] text-gray-500 group-hover:text-neon-purple transition-colors">Vibes</span>
                            </div>
                        </div>
                        <p className="text-xs text-gray-400 text-center mt-4">
                            Photos from completed huddles will appear here to showcase your circle's vibe.
                        </p>
                    </div>
                )}

                {activeTab === 'members' && (
                    <div className="glass-card rounded-xl p-5 border-neon-green/20">
                        <h3 className="text-lg font-bold text-white mb-3 flex items-center gap-2">
                            <Users size={18} className="text-neon-green" /> Members
                        </h3>
                        <p className="text-sm text-gray-500 text-center py-6">Member list will appear here.</p>
                    </div>
                )}
            </div>

            {/* ── Sticky Action Bar ── */}
            <div className="fixed bottom-16 left-0 right-0 z-30 px-4 pb-2">
                <div className="max-w-xl mx-auto">
                    <div className="glass-card rounded-2xl p-4 border border-dark-border shadow-xl space-y-3">

                        {/* Success state */}
                        {joinSuccess && (
                            <div className="flex items-center justify-center gap-2 text-neon-green text-sm font-semibold py-2">
                                <CheckCircle size={18} />
                                You've joined this circle!
                            </div>
                        )}

                        {/* Owner: Create Huddle CTA */}
                        {isOwner && (
                            <button
                                onClick={() => setShowCreateHuddle(true)}
                                className="w-full py-4 rounded-xl bg-neon-purple text-white font-extrabold text-sm uppercase tracking-widest hover:bg-neon-purple/80 shadow-[0_0_20px_rgba(139,92,246,0.4)] transition-all flex items-center justify-center gap-2"
                            >
                                <Plus size={18} />
                                Create Huddle in This Circle
                            </button>
                        )}

                        {/* Non-owner: Join CTA */}
                        {!isOwner && !joinSuccess && (
                            <button
                                onClick={() => joinMutation.mutate()}
                                disabled={joinMutation.isPending || !circle.isPublic}
                                className={`w-full py-4 rounded-xl font-extrabold text-base uppercase tracking-widest transition-all ${!circle.isPublic
                                    ? 'bg-white/5 text-gray-500 cursor-not-allowed'
                                    : 'bg-orange-500 text-white hover:bg-orange-400 shadow-[0_0_20px_rgba(249,115,22,0.4)]'
                                    }`}
                            >
                                {joinMutation.isPending ? '⏳ Joining...' :
                                    !circle.isPublic ? '🔒 Private Circle' :
                                        '🔵 Join Circle'}
                            </button>
                        )}

                        {!circle.isPublic && !isOwner && (
                            <p className="text-center text-xs text-gray-500">This circle is invite-only</p>
                        )}
                    </div>
                </div>
            </div>

            {/* ── Create Huddle Modal ── */}
            <CreateHuddleModal
                isOpen={showCreateHuddle}
                onClose={() => setShowCreateHuddle(false)}
                circleId={id}
                circleName={circle.name}
            />

            {/* ── Broadcast Modal ── */}
            {showBroadcastModal && (
                <div className="fixed inset-0 bg-black/80 backdrop-blur-sm flex items-center justify-center z-[100] px-4">
                    <div
                        className={`w-full max-w-lg ${theme === 'dark' ? 'bg-[#0e0a13] text-white' : 'bg-white text-black'} border border-white/10 rounded-3xl overflow-hidden shadow-2xl animate-in zoom-in duration-200`}
                        onClick={(e) => e.stopPropagation()}
                    >
                        <div className="p-6">
                            <div className="flex items-center justify-between mb-6">
                                <div className="flex items-center gap-3">
                                    <div className="w-10 h-10 rounded-full bg-neon-blue/20 flex items-center justify-center text-neon-blue">
                                        <Megaphone size={20} />
                                    </div>
                                    <div>
                                        <h2 className="text-white font-bold text-lg">Circle Broadcast</h2>
                                        <p className="text-gray-500 text-xs">Reach all members privately</p>
                                    </div>
                                </div>
                                <button
                                    onClick={() => setShowBroadcastModal(false)}
                                    className="p-2 hover:bg-white/5 rounded-full text-gray-400 transition-colors"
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
                                        className="w-full h-48 bg-white/5 border border-white/10 rounded-2xl p-4 text-white placeholder-gray-600 focus:outline-none focus:border-neon-blue/50 focus:ring-1 focus:ring-neon-blue/50 transition-all resize-none"
                                        maxLength={2000}
                                    />
                                    <div className="absolute bottom-3 right-3 text-[10px] font-medium text-gray-500 bg-black/50 px-2 py-0.5 rounded-md">
                                        {broadcastContent.length}/2000
                                    </div>
                                </div>

                                <div className="bg-yellow-400/5 border border-yellow-400/10 rounded-xl p-4 flex gap-3">
                                    <AlertCircle size={16} className="text-yellow-400 shrink-0 mt-0.5" />
                                    <p className="text-[11px] text-yellow-400/80 leading-relaxed">
                                        Members will receive this as a direct message from you. They can reply to you privately via their Messages tab.
                                    </p>
                                </div>
                            </div>

                            <div className="flex gap-3 mt-8">
                                <button
                                    onClick={() => setShowBroadcastModal(false)}
                                    className="flex-1 py-4 rounded-2xl bg-white/5 text-gray-400 font-bold text-sm hover:bg-white/10 transition-all"
                                >
                                    Cancel
                                </button>
                                <button
                                    onClick={() => broadcastMutation.mutate(broadcastContent)}
                                    disabled={!broadcastContent.trim() || broadcastMutation.isPending}
                                    className="flex-[2] py-4 rounded-2xl bg-neon-blue text-white font-bold text-sm hover:bg-neon-blue/80 disabled:opacity-50 disabled:cursor-not-allowed transition-all shadow-[0_0_20px_rgba(0,255,255,0.2)] flex items-center justify-center gap-2"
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
        </div>
    );
};

// ── Stat Card ──
const StatCard: React.FC<{ icon: React.ReactNode; label: string; value: string; color: string }> = ({
    icon, label, value, color
}) => (
    <div className="glass-card rounded-xl p-4 text-center">
        <div className={`flex justify-center mb-2 ${color}`}>{icon}</div>
        <div className="text-2xl font-extrabold text-white mb-1">{value}</div>
        <div className="text-xs text-gray-500">{label}</div>
    </div>
);
