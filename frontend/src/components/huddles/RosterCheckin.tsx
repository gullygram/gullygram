import React, { useEffect, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ClipboardCheck, Check, CheckCheck } from 'lucide-react';
import { api } from '@/services/api';
import { huddleService } from '@/services/huddleService';
import { guardianService } from '@/services/guardianService';
import { useToastStore } from '@/store/toastStore';

interface Member { userId: string; alias?: string; realName?: string; role: string; }

/** Coach roster: Mark-all-present in one tap, then flip any no-show to absent. */
export const RosterCheckin: React.FC<{ huddleId: string; circleId: string }> = ({ huddleId, circleId }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [present, setPresent] = useState<Record<string, boolean>>({});
    const [busy, setBusy] = useState(false);

    const { data: members = [] } = useQuery({
        queryKey: ['circleMembers', circleId],
        queryFn: async () => (await api.get(`/circles/${circleId}/members`)).data as Member[],
    });
    const { data: participants = [] } = useQuery({
        queryKey: ['huddleParticipants', huddleId],
        queryFn: () => huddleService.getParticipants(huddleId),
    });

    useEffect(() => {
        const init: Record<string, boolean> = {};
        for (const p of participants as any[]) if (p.checkedIn) init[p.userId] = true;
        if (Object.keys(init).length) setPresent((d) => ({ ...init, ...d }));
    }, [participants]);

    const attendees = members.filter((m) => m.role === 'MEMBER');
    if (attendees.length === 0) return null;
    const presentCount = attendees.filter((m) => present[m.userId]).length;
    const allPresent = presentCount === attendees.length;

    const toggle = async (userId: string) => {
        const wasPresent = !!present[userId];
        setPresent((d) => ({ ...d, [userId]: !wasPresent })); // optimistic
        try {
            if (wasPresent) await guardianService.markAbsent(huddleId, userId);
            else await guardianService.markPresent(huddleId, userId);
        } catch (e: any) {
            setPresent((d) => ({ ...d, [userId]: wasPresent })); // revert
            addToast({ type: 'error', message: e.message || 'Could not update' });
        }
    };

    const markAll = async () => {
        setBusy(true);
        const snapshot = present;
        setPresent(Object.fromEntries(attendees.map((m) => [m.userId, true])));
        try {
            await guardianService.markAllPresent(huddleId);
            qc.invalidateQueries({ queryKey: ['huddleParticipants', huddleId] });
        } catch (e: any) {
            setPresent(snapshot);
            addToast({ type: 'error', message: e.message || 'Could not mark all present' });
        } finally {
            setBusy(false);
        }
    };

    return (
        <div className="glass-card rounded-xl p-4">
            <div className="flex items-center gap-2 mb-3">
                <ClipboardCheck size={16} style={{ color: 'var(--accent)' }} />
                <p className="text-xs theme-text-mut flex-1">Roster</p>
                <span className="text-xs font-bold" style={{ color: presentCount ? '#22c55e' : 'var(--text-muted)' }}>
                    {presentCount}/{attendees.length} present
                </span>
            </div>

            {!allPresent && (
                <button onClick={markAll} disabled={busy}
                    className="w-full mb-3 py-2.5 rounded-lg text-xs font-bold flex items-center justify-center gap-2 disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    <CheckCheck size={15} /> {busy ? 'Marking…' : 'Mark all present'}
                </button>
            )}
            <p className="text-[11px] mb-2 theme-text-mut">Tap a name to flip present / absent.</p>

            <div className="space-y-2">
                {attendees.map((m) => {
                    const on = !!present[m.userId];
                    return (
                        <button key={m.userId} onClick={() => toggle(m.userId)}
                            className="w-full flex items-center gap-2 rounded-lg px-3 py-2 transition-colors"
                            style={{ background: on ? 'rgba(34,197,94,0.10)' : 'var(--bg-input)', border: `1px solid ${on ? 'rgba(34,197,94,0.30)' : 'var(--border-subtle)'}` }}>
                            <span className="flex-1 text-left text-sm font-semibold theme-text">{m.realName || m.alias}</span>
                            <span className="px-2.5 py-1 rounded-md text-[11px] font-bold flex items-center gap-1"
                                style={on ? { background: 'rgba(34,197,94,0.18)', color: '#22c55e' } : { background: 'var(--bg-surface)', color: 'var(--text-muted)' }}>
                                {on ? <><Check size={12} /> Present</> : 'Absent'}
                            </span>
                        </button>
                    );
                })}
            </div>
        </div>
    );
};
