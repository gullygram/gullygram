import React, { useEffect } from 'react';
import { createPortal } from 'react-dom';
import { useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { X, MapPin, Users, ArrowRight, Loader2 } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { Circle } from '@/types/circle';

interface DiscoverNearbyCirclesModalProps {
    isOpen: boolean;
    onClose: () => void;
    lat: number;
    lon: number;
    excludeCircleId?: string;
}

const SHOWN_FLAG = 'firstRsvpDiscoverShown';
const MAX_CIRCLES = 3;

/**
 * Post-RSVP nudge — after a user's first huddle RSVP, show up to 3 nearby
 * circles they're not already in so they can extend engagement past one huddle.
 * Fires once per user (localStorage flag) and only when there are real
 * suggestions to show.
 */
export const DiscoverNearbyCirclesModal: React.FC<DiscoverNearbyCirclesModalProps> = ({
    isOpen,
    onClose,
    lat,
    lon,
    excludeCircleId,
}) => {
    const navigate = useNavigate();

    const { data: nearby, isLoading } = useQuery({
        queryKey: ['nearbyCirclesAfterRsvp', lat, lon],
        queryFn: () => circleService.getCirclesNearby(lat, lon, 10),
        enabled: isOpen && lat != null && lon != null,
        staleTime: 60_000,
    });

    const candidates: Circle[] = (nearby || [])
        .filter((c) => !c.isMember && c.id !== excludeCircleId)
        .slice(0, MAX_CIRCLES);

    // Close silently (and DO NOT mark "shown") if the fetch resolved with no
    // suggestions — the nudge can still fire on a later RSVP once circles exist.
    useEffect(() => {
        if (isOpen && !isLoading && candidates.length === 0) {
            onClose();
        }
    }, [isOpen, isLoading, candidates.length, onClose]);

    // Mark "shown" once we actually display content, so the first-RSVP nudge
    // doesn't fire again for this user.
    useEffect(() => {
        if (isOpen && !isLoading && candidates.length > 0) {
            localStorage.setItem(SHOWN_FLAG, 'true');
        }
    }, [isOpen, isLoading, candidates.length]);

    if (!isOpen) return null;

    return createPortal(
        <div
            className="fixed inset-0 z-50 flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }}
            onClick={onClose}
        >
            <div
                className="w-full max-w-md rounded-2xl p-6 animate-slide-up"
                style={{ background: 'var(--surface)', border: '1px solid var(--border-subtle)' }}
                onClick={(e) => e.stopPropagation()}
            >
                <div className="flex items-start justify-between mb-2">
                    <div>
                        <h2 className="text-xl font-bold theme-text">🎉 You're in!</h2>
                        <p className="theme-text-sec text-sm mt-1">More circles near you:</p>
                    </div>
                    <button
                        type="button"
                        onClick={onClose}
                        className="theme-text-sec hover:opacity-70"
                        aria-label="Close"
                    >
                        <X size={20} />
                    </button>
                </div>

                {isLoading ? (
                    <div className="py-10 flex justify-center theme-text-mut">
                        <Loader2 className="animate-spin" size={24} />
                    </div>
                ) : (
                    <div className="space-y-2 mt-4">
                        {candidates.map((c) => {
                            const isFree =
                                c.pricePerMonth == null || Number(c.pricePerMonth) === 0;
                            return (
                                <button
                                    type="button"
                                    key={c.id}
                                    onClick={() => {
                                        onClose();
                                        navigate(`/circles/${c.id}`);
                                    }}
                                    className="w-full text-left p-3 rounded-lg transition-colors hover:opacity-90"
                                    style={{
                                        background: 'var(--badge-bg)',
                                        border: '1px solid var(--badge-border)',
                                    }}
                                >
                                    <div className="flex items-center justify-between gap-3">
                                        <div className="min-w-0 flex-1">
                                            <p className="font-semibold theme-text truncate">{c.name}</p>
                                            <div className="flex items-center gap-3 mt-1 text-xs theme-text-sec">
                                                <span className="flex items-center gap-1">
                                                    <Users size={12} />
                                                    {c.memberCount ?? 0} members
                                                </span>
                                                <span
                                                    className="px-1.5 py-0.5 rounded font-semibold"
                                                    style={{
                                                        background: isFree ? 'rgba(34,197,94,0.15)' : 'rgba(139,92,246,0.15)',
                                                        color: isFree ? '#22c55e' : 'var(--accent)',
                                                    }}
                                                >
                                                    {isFree ? 'FREE' : `₹${c.pricePerMonth}/mo`}
                                                </span>
                                            </div>
                                        </div>
                                        <ArrowRight size={16} className="theme-text-mut shrink-0" />
                                    </div>
                                </button>
                            );
                        })}
                    </div>
                )}

                <button
                    type="button"
                    onClick={() => {
                        onClose();
                        navigate('/circles/discover');
                    }}
                    className="mt-4 w-full flex items-center justify-center gap-1 text-sm font-semibold py-2 hover:underline"
                    style={{ color: 'var(--accent)' }}
                >
                    <MapPin size={14} />
                    See all circles near me
                </button>

                <button
                    type="button"
                    onClick={onClose}
                    className="mt-2 w-full py-2 rounded-lg text-sm theme-text-sec hover:opacity-70"
                >
                    Maybe later
                </button>
            </div>
        </div>,
        document.body
    );
};
