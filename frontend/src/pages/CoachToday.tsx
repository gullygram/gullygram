import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, CalendarDays, Users, ChevronRight, ClipboardCheck } from 'lucide-react';
import { coachToday } from '@/services/guardianService';
import { fmtTimeIST } from '@/utils/time';

export const CoachToday: React.FC = () => {
    const navigate = useNavigate();

    const { data: sessions, isLoading } = useQuery({
        queryKey: ['coachToday'],
        queryFn: () => coachToday.list(),
    });

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-1">
                    <button onClick={() => navigate('/dashboard')} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                        <CalendarDays size={20} style={{ color: 'var(--accent)' }} /> Today's Classes
                    </h1>
                </div>
                <p className="text-xs mb-5 ml-9" style={{ color: 'var(--text-muted)' }}>
                    Every session across your batches — tap to take the roster.
                </p>

                {isLoading && (
                    <div className="space-y-3">
                        {[0, 1, 2].map((i) => (
                            <div key={i} className="rounded-2xl p-4 animate-pulse"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', height: 76 }} />
                        ))}
                    </div>
                )}

                {!isLoading && (!sessions || sessions.length === 0) && (
                    <div className="rounded-2xl p-8 text-center"
                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                        <ClipboardCheck size={28} className="mx-auto mb-2" style={{ color: 'var(--text-muted)' }} />
                        <p className="text-sm font-semibold" style={{ color: 'var(--text-secondary)' }}>No classes today</p>
                        <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>Sessions you run today will show up here.</p>
                    </div>
                )}

                <div className="space-y-3">
                    {sessions?.map((s) => {
                        const allIn = s.total > 0 && s.present === s.total;
                        return (
                            <button key={s.huddleId} onClick={() => navigate(`/huddles/${s.huddleId}`)}
                                className="w-full text-left rounded-2xl p-4 flex items-center gap-3 transition-all active:scale-[0.99]"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                <div className="w-12 h-12 rounded-xl grid place-items-center flex-shrink-0"
                                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)' }}>
                                    <span className="text-[11px] font-black text-white text-center leading-tight">{fmtTimeIST(s.startTime)}</span>
                                </div>
                                <div className="flex-1 min-w-0">
                                    <div className="font-bold text-sm truncate" style={{ color: 'var(--text-primary)' }}>{s.title}</div>
                                    <div className="text-xs truncate" style={{ color: 'var(--text-muted)' }}>{s.batchName}</div>
                                </div>
                                <div className="flex items-center gap-1 text-xs font-bold px-2.5 py-1 rounded-full"
                                    style={allIn
                                        ? { background: 'rgba(34,197,94,0.15)', color: '#22c55e' }
                                        : { background: 'var(--bg-input)', color: 'var(--text-secondary)' }}>
                                    <Users size={12} /> {s.present}/{s.total}
                                </div>
                                <ChevronRight size={18} style={{ color: 'var(--text-muted)' }} />
                            </button>
                        );
                    })}
                </div>
            </div>
        </div>
    );
};
