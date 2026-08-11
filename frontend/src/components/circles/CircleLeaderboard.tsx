import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { Trophy, Loader2, Flame } from 'lucide-react';
import { circleService, type CrewRow, type CrewLabel } from '@/services/circleService';

const fmtWeekRange = (start: string, end: string): string => {
    try {
        const toUTC = (iso: string) => new Date(iso.endsWith('Z') ? iso : iso + 'Z');
        const opts: Intl.DateTimeFormatOptions = { timeZone: 'Asia/Kolkata', month: 'short', day: 'numeric' };
        return `Week of ${toUTC(start).toLocaleDateString('en-IN', opts)} – ${toUTC(end).toLocaleDateString('en-IN', opts)}`;
    } catch {
        return `Week of ${start} – ${end}`;
    }
};

const rankStyle = (rank: number): { bg: string; color: string; border: string } => {
    if (rank === 1) return { bg: 'rgba(251,191,36,0.15)', color: '#FBBF24', border: 'rgba(251,191,36,0.35)' };
    if (rank === 2) return { bg: 'rgba(156,163,175,0.15)', color: '#9CA3AF', border: 'rgba(156,163,175,0.35)' };
    if (rank === 3) return { bg: 'rgba(217,119,6,0.15)', color: '#D97706', border: 'rgba(217,119,6,0.35)' };
    return { bg: 'var(--bg-hover)', color: 'var(--text-muted)', border: 'var(--border-subtle)' };
};

// Each label gets its own colour so the pills read at a glance. Matches the
// palette in the plan; tweak if/when design opens up theming opinions.
const LABEL_COLOR: Record<CrewLabel, string> = {
    ON_FIRE: '#F97316',
    COMMUNITY_REGULAR: '#A855F7',
    WELCOME_BACK: '#EC4899',
    NEW_FACE: '#22C55E',
    WEEKEND_WARRIOR: '#3B82F6',
    CONSISTENT: '#14B8A6',
    SHOWED_UP: '#FBBF24',
};

const LabelPill: React.FC<{ row: CrewRow }> = ({ row }) => {
    const color = LABEL_COLOR[row.label] ?? 'var(--text-muted)';
    return (
        <span
            className="inline-flex items-center gap-1 px-3 py-1 rounded-full text-[11px] font-bold whitespace-nowrap"
            style={{
                color,
                backgroundColor: `${color}1A`,
                border: `1px solid ${color}40`,
            }}
        >
            <span aria-hidden>{row.labelEmoji}</span>
            <span>{row.labelText}</span>
        </span>
    );
};

const CrewRowView: React.FC<{ row: CrewRow }> = ({ row }) => {
    const rs = rankStyle(row.rank);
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
                {row.rank}
            </div>
            <div
                className="w-9 h-9 rounded-full overflow-hidden flex items-center justify-center text-sm font-bold shrink-0"
                style={{ backgroundColor: 'rgba(139,92,246,0.15)', color: 'var(--accent)' }}
            >
                {row.avatarUrl ? (
                    <img src={row.avatarUrl} alt={row.alias} className="w-full h-full object-cover" />
                ) : (
                    (row.alias?.[0] || '?').toUpperCase()
                )}
            </div>
            <div className="flex-1 min-w-0">
                <p className="text-sm font-bold theme-text truncate">@{row.alias}</p>
                <p className="text-[11px] font-semibold flex items-center gap-1" style={{ color: 'var(--text-muted)' }}>
                    <Flame size={11} style={{ color: '#F97316' }} />
                    <span style={{ color: 'var(--text-primary)' }}>{row.streakDays}</span>
                    <span>·</span>
                    <span>{row.huddlesThisWeek} {row.huddlesThisWeek === 1 ? 'huddle' : 'huddles'}</span>
                </p>
            </div>
            <LabelPill row={row} />
        </div>
    );
};

interface Props {
    circleId: string;
}

export const CircleLeaderboard: React.FC<Props> = ({ circleId }) => {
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

    const crew = data.crew ?? [];

    return (
        <div className="space-y-4">
            <div className="flex items-center justify-between">
                <h3 className="text-lg font-bold flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                    <Trophy size={18} style={{ color: '#FBBF24' }} />
                    🔥 This Week's Active Crew
                </h3>
                <span className="text-xs font-semibold" style={{ color: 'var(--text-muted)' }}>
                    {fmtWeekRange(data.weekStart, data.weekEnd)}
                </span>
            </div>

            {crew.length > 0 ? (
                <div className="space-y-2">
                    {crew.map(r => <CrewRowView key={r.userId} row={r} />)}
                </div>
            ) : (
                <div
                    className="text-center py-8 rounded-xl"
                    style={{ border: '1px dashed var(--border-subtle)', color: 'var(--text-muted)' }}
                >
                    <p className="text-sm">No one's shown up yet this week. Be the first.</p>
                </div>
            )}
        </div>
    );
};
