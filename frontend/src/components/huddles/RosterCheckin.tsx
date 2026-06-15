import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ClipboardCheck, Check } from 'lucide-react';
import { api } from '@/services/api';
import { guardianService } from '@/services/guardianService';
import { useToastStore } from '@/store/toastStore';

interface Member { userId: string; alias?: string; realName?: string; role: string; }

/** Coach taps each member/kid present (kids have no QR). */
export const RosterCheckin: React.FC<{ huddleId: string; circleId: string }> = ({ huddleId, circleId }) => {
    const { addToast } = useToastStore();
    const [done, setDone] = useState<Record<string, boolean>>({});

    const { data: members = [] } = useQuery({
        queryKey: ['circleMembers', circleId],
        queryFn: async () => (await api.get(`/circles/${circleId}/members`)).data as Member[],
    });

    const mark = async (userId: string) => {
        try {
            await guardianService.markPresent(huddleId, userId);
            setDone((d) => ({ ...d, [userId]: true }));
        } catch (e: any) {
            addToast({ type: 'error', message: e.message || 'Could not mark present' });
        }
    };

    const attendees = members.filter((m) => m.role === 'MEMBER');
    if (attendees.length === 0) return null;

    return (
        <div className="glass-card rounded-xl p-4">
            <div className="flex items-center gap-2 mb-3">
                <ClipboardCheck size={16} style={{ color: 'var(--accent)' }} />
                <p className="text-xs theme-text-mut">Roster — tap to mark present</p>
            </div>
            <div className="space-y-2">
                {attendees.map((m) => (
                    <div key={m.userId} className="flex items-center gap-2">
                        <span className="flex-1 text-sm font-semibold theme-text">{m.realName || m.alias}</span>
                        <button onClick={() => mark(m.userId)} disabled={done[m.userId]}
                            className="px-3 py-1.5 rounded-lg text-xs font-bold flex items-center gap-1.5"
                            style={done[m.userId]
                                ? { background: 'rgba(34,197,94,0.15)', color: '#22c55e' }
                                : { background: 'var(--accent)', color: '#fff' }}>
                            {done[m.userId] ? <><Check size={13} /> Present</> : 'Present'}
                        </button>
                    </div>
                ))}
            </div>
        </div>
    );
};
