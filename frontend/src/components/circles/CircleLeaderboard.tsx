import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Trophy, Loader2, Activity, Zap, Calendar, Flame } from 'lucide-react';
import { circleService, type CircleLeaderboard as CircleLeaderboardData } from '@/services/circleService';

type Lane = 'distance' | 'pace' | 'attendance' | 'streak';

const LANE_META: Record<Lane, { label: string; icon: React.ComponentType<any>; color: string }> = {
    distance: { label: 'Distance', icon: Activity, color: '#8B5CF6' },
    pace: { label: 'Pace', icon: Zap, color: '#3B82F6' },
    attendance: { label: 'Attendance', icon: Calendar, color: '#10B981' },
    streak: { label: 'Streak', icon: Flame, color: '#F97316' },
};

const fmtPace = (secondsPerKm: number): string => {
    const m = Math.floor(secondsPerKm / 60);
    const s = Math.floor(secondsPerKm % 60);
    return `${m}:${s.toString().padStart(2, '0')} /km`;
};

const fmtWeekRange = (start: string, end: string): string => {
    try {
        const s = new Date(start);
        const e = new Date(end);
        const opts: Intl.DateTimeFormatOptions = { month: 'short', day: 'numeric' };
        return `Week of ${s.toLocaleDateString(undefined, opts)} – ${e.toLocaleDateString(undefined, opts)}`;
    } catch {
        return `Week of ${start} – ${end}`;
    }
};

const rankStyle = (rank: number): { bg: string; color: string; border: string } => {
    if (rank === 1) return { bg: 'rgba(251,191,36,0.15)', color: '#FBBF24', border: 'rgba(251,191,36,0.35)' }; // gold
    if (rank === 2) return { bg: 'rgba(156,163,175,0.15)', color: '#9CA3AF', border: 'rgba(156,163,175,0.35)' }; // silver
    if (rank === 3) return { bg: 'rgba(217,119,6,0.15)', color: '#D97706', border: 'rgba(217,119,6,0.35)' }; // bronze
    return { bg: 'var(--bg-hover)', color: 'var(--text-muted)', border: 'var(--border-subtle)' };
};

interface RowEntry {
    rank: number;
    userId: string;
    alias: string;
    avatarUrl?: string;
    metric: string;
}

const Row: React.FC<{ entry: RowEntry; accentColor: string }> = ({ entry, accentColor }) => {
    const rs = rankStyle(entry.rank);
    return (
        <div
            className="flex items-center gap-3 p-3 rounded-xl"
            style={{
                backgroundColor: 'var(--bg-input)',
                border: '1px solid var(--border-subtle)',
            }}
        >
            <div
                className="w-9 h-9 rounded-lg flex items-center justify-center font-extrabold text-sm shrink-0"
                style={{ backgroundColor: rs.bg, color: rs.color, border: `1px solid ${rs.border}` }}
            >
                {entry.rank}
            </div>
            <div className="w-9 h-9 rounded-full overflow-hidden flex items-center justify-center text-sm font-bold shrink-0"
                style={{ backgroundColor: 'rgba(139,92,246,0.15)', color: 'var(--accent)' }}>
                {entry.avatarUrl ? (
                    <img src={entry.avatarUrl} alt={entry.alias} className="w-full h-full object-cover" />
                ) : (
                    (entry.alias?.[0] || '?').toUpperCase()
                )}
            </div>
            <div className="flex-1 min-w-0">
                <p className="text-sm font-bold theme-text truncate">@{entry.alias}</p>
            </div>
            <div className="text-sm font-extrabold shrink-0" style={{ color: accentColor }}>
                {entry.metric}
            </div>
        </div>
    );
};

const laneToRows = (lane: Lane, data: CircleLeaderboardData): RowEntry[] => {
    switch (lane) {
        case 'distance':
            return data.distance.map(e => ({ ...e, metric: `${e.totalDistanceKm.toFixed(1)} km` }));
        case 'pace':
            return data.pace.map(e => ({ ...e, metric: fmtPace(e.bestPaceSecondsPerKm) }));
        case 'attendance':
            return data.attendance.map(e => ({ ...e, metric: `${e.huddlesAttended} run${e.huddlesAttended === 1 ? '' : 's'} this week` }));
        case 'streak':
            return data.streak.map(e => ({ ...e, metric: `${e.streakDays} day streak` }));
    }
};

interface Props {
    circleId: string;
}

export const CircleLeaderboard: React.FC<Props> = ({ circleId }) => {
    const [lane, setLane] = useState<Lane>('distance');

    const { data, isLoading, isError } = useQuery({
        queryKey: ['circle-leaderboard', circleId],
        queryFn: () => circleService.getLeaderboard(circleId),
        enabled: !!circleId,
    });

    if (isLoading) {
        return (
            <div className="flex justify-center py-12">
                <Loader2 className="w-6 h-6 animate-spin" style={{ color: 'var(--text-muted)' }} />
            </div>
        );
    }

    if (isError || !data) {
        return (
            <div className="text-center py-8 text-sm" style={{ color: 'var(--text-muted)' }}>
                Couldn't load the leaderboard. Try again in a bit.
            </div>
        );
    }

    const rows = laneToRows(lane, data);
    const meta = LANE_META[lane];

    return (
        <div className="space-y-4">
            <div className="flex items-center justify-between">
                <h3 className="text-lg font-bold flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                    <Trophy size={18} style={{ color: '#FBBF24' }} />
                    Weekly Leaderboard
                </h3>
                <span className="text-xs font-semibold" style={{ color: 'var(--text-muted)' }}>
                    {fmtWeekRange(data.weekStart, data.weekEnd)}
                </span>
            </div>

            {/* Lane segmented control */}
            <div className="grid grid-cols-4 gap-1 p-1 rounded-lg" style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                {(Object.keys(LANE_META) as Lane[]).map(key => {
                    const m = LANE_META[key];
                    const Icon = m.icon;
                    const active = lane === key;
                    return (
                        <button
                            key={key}
                            onClick={() => setLane(key)}
                            className="flex items-center justify-center gap-1.5 py-2 px-2 rounded-md text-xs font-bold transition-all"
                            style={active ? {
                                backgroundColor: 'var(--bg-base)',
                                color: m.color,
                                border: '1px solid var(--border-subtle)',
                                boxShadow: '0 1px 3px rgba(0,0,0,0.08)',
                            } : {
                                color: 'var(--text-muted)',
                                backgroundColor: 'transparent',
                            }}
                        >
                            <Icon size={13} />
                            <span className="hidden sm:inline">{m.label}</span>
                        </button>
                    );
                })}
            </div>

            {/* Rows */}
            {rows.length > 0 ? (
                <div className="space-y-2">
                    {rows.map(r => (
                        <Row key={`${lane}-${r.userId}`} entry={r} accentColor={meta.color} />
                    ))}
                </div>
            ) : (
                <div
                    className="text-center py-8 rounded-xl"
                    style={{ border: '1px dashed var(--border-subtle)', color: 'var(--text-muted)' }}
                >
                    <p className="text-sm">No runs logged this week yet. Be the first.</p>
                </div>
            )}
        </div>
    );
};
