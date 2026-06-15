import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Flame, CalendarCheck, Award, CalendarClock } from 'lucide-react';
import { guardianService } from '@/services/guardianService';
import { formatNextSession } from '@/utils/time';

const feeColor = (s?: string) => {
    switch (s) {
        case 'ACTIVE': case 'FREE': return '#22c55e';
        case 'TRIAL': return '#FBBF24';
        case 'EXPIRED': case 'TRIAL_EXPIRED': return '#EF4444';
        default: return 'var(--text-muted)';
    }
};

export const MyKidDetail: React.FC = () => {
    const navigate = useNavigate();
    const { childId = '' } = useParams();

    const { data: kid, isLoading } = useQuery({
        queryKey: ['childDetail', childId],
        queryFn: () => guardianService.childDetail(childId),
        enabled: !!childId,
    });

    if (isLoading) return (
        <div className="max-w-2xl mx-auto px-4 pt-6 space-y-3">
            {[0, 1].map((i) => (
                <div key={i} className="rounded-2xl animate-pulse"
                    style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', height: 150 }} />
            ))}
        </div>
    );
    if (!kid) return <div className="p-6" style={{ color: 'var(--text-muted)' }}>Not found.</div>;

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-5">
                    <button onClick={() => navigate('/my-kids')} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <div className="w-10 h-10 rounded-xl grid place-items-center font-black text-white"
                        style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)' }}>
                        {(kid.realName || kid.alias || '?').charAt(0)}
                    </div>
                    <h1 className="text-xl font-black flex-1" style={{ color: 'var(--text-primary)' }}>{kid.realName || kid.alias}</h1>
                    {kid.streak > 0 && (
                        <div className="flex items-center gap-1 text-sm font-bold" style={{ color: '#F97316' }}>
                            <Flame size={15} fill="currentColor" /> {kid.streak} day streak
                        </div>
                    )}
                </div>

                {kid.batches.length === 0 && (
                    <div className="rounded-2xl p-8 text-center text-sm"
                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-muted)' }}>
                        Not enrolled in any batch yet.
                    </div>
                )}

                <div className="space-y-4">
                    {kid.batches.map((b) => (
                        <div key={b.circleId} className="rounded-2xl p-4"
                            style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                            <div className="flex items-center gap-2 mb-3">
                                <span className="font-bold flex-1" style={{ color: 'var(--text-primary)' }}>{b.batchName}</span>
                                <span className="text-[10px] font-bold px-2 py-0.5 rounded-full"
                                    style={{ color: feeColor(b.feeStatus), border: `1px solid ${feeColor(b.feeStatus)}33` }}>{b.feeStatus}</span>
                            </div>

                            <div className="flex items-center gap-4 mb-3">
                                {b.stage && (
                                    <div className="flex items-center gap-1.5 text-xs font-bold px-2.5 py-1 rounded-lg"
                                        style={{ background: 'rgba(139,92,246,0.15)', color: '#c4b5fd' }}>
                                        <Award size={13} /> {b.stage}
                                    </div>
                                )}
                                <div className="flex items-center gap-1.5 text-xs font-semibold" style={{ color: 'var(--text-secondary)' }}>
                                    <CalendarCheck size={14} style={{ color: '#22c55e' }} />
                                    {b.attendedSessions} session{b.attendedSessions === 1 ? '' : 's'} attended
                                </div>
                            </div>

                            {b.nextSessionTime && (
                                <div className="flex items-center gap-1.5 mb-3 text-xs font-semibold" style={{ color: 'var(--accent)' }}>
                                    <CalendarClock size={13} /> Next class: {formatNextSession(b.nextSessionTime)}
                                </div>
                            )}

                            {b.skills.length > 0 ? (
                                <div className="space-y-2.5">
                                    {b.skills.map((s, i) => (
                                        <div key={i}>
                                            <div className="flex items-center justify-between mb-1">
                                                <span className="text-xs font-semibold" style={{ color: 'var(--text-primary)' }}>
                                                    {s.skillName} {s.level > 0 && <span style={{ color: 'var(--text-muted)' }}>· Lvl {s.level}</span>}
                                                </span>
                                                <span className="text-xs font-bold" style={{ color: '#06b6d4' }}>{s.progressPct}%</span>
                                            </div>
                                            <div className="h-2 rounded-full overflow-hidden" style={{ background: 'var(--bg-input)' }}>
                                                <div className="h-full rounded-full" style={{ width: `${s.progressPct}%`, background: 'linear-gradient(90deg,#06b6d4,#0e7490)' }} />
                                            </div>
                                        </div>
                                    ))}
                                </div>
                            ) : (
                                <p className="text-xs" style={{ color: 'var(--text-muted)' }}>No skills tracked yet.</p>
                            )}
                        </div>
                    ))}
                </div>
            </div>
        </div>
    );
};
