import React, { useState } from 'react';
import { Button } from '@/components/ui/Button';
import { api } from '@/services/api';
import { UUID } from 'crypto';

interface Participant {
    userId: UUID;
    alias: string;
    avatarUrl?: string;
}

interface VibeCheckModalProps {
    isOpen: boolean;
    onClose: () => void;
    huddleId: string;
    huddleTitle: string;
    participants: Participant[];
    title?: string;
}

export const VibeCheckModal: React.FC<VibeCheckModalProps> = ({
    isOpen,
    onClose,
    huddleId,
    huddleTitle,
    participants,
    title = 'Vibe Check! ⚡',
}) => {
    const [ratings, setRatings] = useState<Record<string, number>>({});
    const [submitting, setSubmitting] = useState(false);

    if (!isOpen) return null;

    const handleSubmitAll = async () => {
        setSubmitting(true);
        try {
            for (const p of participants) {
                const rating = ratings[p.userId as unknown as string] || 5;
                await api.post('/karma/vibe-check', {
                    huddleId,
                    revieweeId: p.userId,
                    rating,
                    tags: ['Good Vibe'],
                });
            }
            alert('Ratings submitted! Karma points are on the way.');
            onClose();
        } catch (error) {
            console.error('Failed to submit vibe checks:', error);
            alert('Some ratings failed to submit.');
        } finally {
            setSubmitting(false);
        }
    };

    return (
        <div className="fixed inset-0 z-[60] flex items-end sm:items-center justify-center bg-black/60 p-4">
            <div
                className="w-full max-w-md rounded-2xl overflow-hidden shadow-2xl"
                style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
            >
                {/* Header */}
                <div className="p-5 text-center" style={{ borderBottom: '1px solid var(--border-subtle)' }}>
                    <h2 className="text-xl font-extrabold" style={{ color: 'var(--text-primary)' }}>
                        {title}
                    </h2>
                    <p className="text-sm mt-1" style={{ color: 'var(--text-muted)' }}>
                        {huddleTitle}
                    </p>
                </div>

                {/* Body */}
                <div className="p-5 space-y-5">
                    <p className="text-sm text-center" style={{ color: 'var(--text-secondary)' }}>
                        Rate the legends you met. Good vibes boost everyone's Karma!
                    </p>

                    <div className="space-y-3 max-h-[280px] overflow-y-auto pr-1">
                        {participants.map((p) => (
                            <div
                                key={p.userId as unknown as string}
                                className="flex items-center justify-between p-3 rounded-xl"
                                style={{ backgroundColor: 'var(--bg-hover)', border: '1px solid var(--border-subtle)' }}
                            >
                                <div className="flex items-center gap-3">
                                    {p.avatarUrl ? (
                                        <img
                                            src={p.avatarUrl}
                                            className="w-9 h-9 rounded-full object-cover"
                                            alt={p.alias}
                                        />
                                    ) : (
                                        <div
                                            className="w-9 h-9 rounded-full flex items-center justify-center font-bold text-sm"
                                            style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                                        >
                                            {p.alias[0]?.toUpperCase()}
                                        </div>
                                    )}
                                    <span className="font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>
                                        @{p.alias}
                                    </span>
                                </div>

                                <div className="flex gap-1" data-testid={`rating-${p.alias}`}>
                                    {[1, 2, 3, 4, 5].map((star) => (
                                        <button
                                            key={star}
                                            onClick={() =>
                                                setRatings(prev => ({
                                                    ...prev,
                                                    [p.userId as unknown as string]: star,
                                                }))
                                            }
                                            className={`text-xl transition-transform hover:scale-125 ${
                                                (ratings[p.userId as unknown as string] || 0) >= star
                                                    ? ''
                                                    : 'opacity-30'
                                            }`}
                                        >
                                            {star <= 2 ? '🤮' : star === 3 ? '😐' : star === 4 ? '😊' : '🔥'}
                                        </button>
                                    ))}
                                </div>
                            </div>
                        ))}
                    </div>

                    <Button
                        className="w-full py-3.5 rounded-xl text-base font-bold"
                        style={{ backgroundColor: 'var(--accent)', color: 'white' }}
                        onClick={handleSubmitAll}
                        disabled={submitting}
                        data-testid="submit-vibe-checks"
                    >
                        {submitting ? 'Sending Good Vibes...' : 'Submit Ratings 🚀'}
                    </Button>

                    <button
                        onClick={onClose}
                        className="w-full py-2 text-sm font-medium transition-opacity hover:opacity-70"
                        style={{ color: 'var(--text-muted)' }}
                    >
                        Cancel
                    </button>
                </div>
            </div>
        </div>
    );
};
