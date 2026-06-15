import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Flame, Link2, Baby, ChevronRight, CalendarClock } from 'lucide-react';
import { guardianService } from '@/services/guardianService';
import { useToastStore } from '@/store/toastStore';
import { formatNextSession } from '@/utils/time';

const feeColor = (s?: string) => {
    switch (s) {
        case 'ACTIVE': case 'FREE': return '#22c55e';
        case 'TRIAL': return '#FBBF24';
        case 'EXPIRED': case 'TRIAL_EXPIRED': return '#EF4444';
        default: return 'var(--text-muted)';
    }
};

export const MyKids: React.FC = () => {
    const navigate = useNavigate();
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [code, setCode] = useState('');

    const { data: kids = [], isLoading } = useQuery({
        queryKey: ['myChildren'],
        queryFn: () => guardianService.myChildren(),
    });

    const linkMut = useMutation({
        mutationFn: () => guardianService.link(code.trim().toUpperCase()),
        onSuccess: (k) => {
            addToast({ type: 'success', message: `Linked ${k.realName || 'your child'}` });
            setCode('');
            qc.invalidateQueries({ queryKey: ['myChildren'] });
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Invalid code' }),
    });

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-5">
                    <button onClick={() => navigate('/dashboard')} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                        <Baby size={20} style={{ color: 'var(--accent)' }} /> My Kids
                    </h1>
                </div>

                {/* Link a child */}
                <div className="rounded-2xl p-4 mb-5" style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                    <div className="text-xs font-bold mb-2" style={{ color: 'var(--text-secondary)' }}>Link your child with the coach's code</div>
                    <div className="flex gap-2">
                        <input value={code} onChange={(e) => setCode(e.target.value)} placeholder="e.g. K7P2QM"
                            className="flex-1 rounded-xl px-3 py-2.5 text-sm outline-none uppercase"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <button disabled={!code.trim() || linkMut.isPending} onClick={() => linkMut.mutate()}
                            className="px-4 rounded-xl font-bold text-sm flex items-center gap-1.5 disabled:opacity-50"
                            style={{ background: 'var(--accent)', color: '#fff' }}>
                            <Link2 size={15} /> Link
                        </button>
                    </div>
                </div>

                {isLoading && (
                    <div className="space-y-3">
                        {[0, 1].map((i) => (
                            <div key={i} className="rounded-2xl p-4 animate-pulse"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', height: 96 }} />
                        ))}
                    </div>
                )}
                {!isLoading && kids.length === 0 && (
                    <div className="rounded-2xl p-8 text-center text-sm"
                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-muted)' }}>
                        No kids yet. Ask your coach for a link code and enter it above.
                    </div>
                )}

                <div className="space-y-3">
                    {kids.map((k) => (
                        <button key={k.childId} onClick={() => navigate(`/my-kids/${k.childId}`)}
                            className="w-full text-left rounded-2xl p-4 transition-all active:scale-[0.99]"
                            style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                            <div className="flex items-center gap-3 mb-2">
                                <div className="w-10 h-10 rounded-xl grid place-items-center font-black text-white"
                                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)' }}>
                                    {(k.realName || k.alias || '?').charAt(0)}
                                </div>
                                <div className="flex-1">
                                    <div className="font-bold" style={{ color: 'var(--text-primary)' }}>{k.realName || k.alias}</div>
                                </div>
                                {k.streak > 0 && (
                                    <div className="flex items-center gap-1 text-sm font-bold" style={{ color: '#F97316' }}>
                                        <Flame size={14} fill="currentColor" /> {k.streak}
                                    </div>
                                )}
                                <ChevronRight size={18} style={{ color: 'var(--text-muted)' }} />
                            </div>
                            <div className="space-y-1.5">
                                {k.batches.length === 0 && <div className="text-xs" style={{ color: 'var(--text-muted)' }}>Not in any batch yet.</div>}
                                {k.batches.map((b) => (
                                    <div key={b.circleId} className="flex items-center gap-2 text-sm py-1">
                                        <span className="flex-1" style={{ color: 'var(--text-primary)' }}>{b.batchName}</span>
                                        {b.stage && <span className="text-[10px] font-bold px-1.5 py-0.5 rounded"
                                            style={{ background: 'rgba(6,182,212,0.14)', color: '#7dd3fc' }}>{b.stage}</span>}
                                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full"
                                            style={{ color: feeColor(b.feeStatus), border: `1px solid ${feeColor(b.feeStatus)}33` }}>{b.feeStatus}</span>
                                    </div>
                                ))}
                            </div>
                            {k.nextSessionTime && (
                                <div className="flex items-center gap-1.5 mt-2.5 pt-2.5 text-xs font-semibold"
                                    style={{ borderTop: '1px solid var(--border-subtle)', color: 'var(--accent)' }}>
                                    <CalendarClock size={13} />
                                    Next: {k.nextSessionBatch} · {formatNextSession(k.nextSessionTime)}
                                </div>
                            )}
                        </button>
                    ))}
                </div>
            </div>
        </div>
    );
};
