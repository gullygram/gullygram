import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Trophy, Flag, X, Medal, AlertTriangle, Plus } from 'lucide-react';
import { challengeService } from '@/services/challengeService';
import type { CreateChallengeRequest } from '@/types/challenge';
import { useToastStore } from '@/store/toastStore';

const medal = (rank: number) => (rank === 1 ? '🥇' : rank === 2 ? '🥈' : rank === 3 ? '🥉' : `${rank}`);
const todayISO = () => new Date().toISOString().slice(0, 10);
const monthEndISO = () => {
    const d = new Date();
    return new Date(d.getFullYear(), d.getMonth() + 1, 0).toISOString().slice(0, 10);
};

interface Props { circleId: string; isOperator: boolean; }

export const ChallengeCard: React.FC<Props> = ({ circleId, isOperator }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [showForm, setShowForm] = useState(false);
    const [showLog, setShowLog] = useState(false);

    const { data: challenge } = useQuery({
        queryKey: ['activeChallenge', circleId],
        queryFn: () => challengeService.getActive(circleId),
    });

    const invalidate = () => qc.invalidateQueries({ queryKey: ['activeChallenge', circleId] });

    const closeMut = useMutation({
        mutationFn: () => challengeService.close(circleId, challenge!.id),
        onSuccess: () => { addToast({ type: 'success', message: 'Challenge ended' }); invalidate(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not end challenge' }),
    });
    const removeMut = useMutation({
        mutationFn: (logId: string) => challengeService.removeRun(circleId, challenge!.id, logId),
        onSuccess: () => { addToast({ type: 'success', message: 'Run removed' }); invalidate(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not remove run' }),
    });

    const bar = (label: string, pct: number | null | undefined, detail: string, accent: string) => (
        <div className="mb-2.5">
            <div className="flex justify-between text-xs mb-1" style={{ color: 'var(--text-secondary)' }}>
                <span>{label}</span><span className="font-semibold">{detail}</span>
            </div>
            <div className="h-2 rounded-full overflow-hidden" style={{ background: 'rgba(255,255,255,0.08)' }}>
                <div style={{ width: `${pct ?? 0}%`, height: '100%', background: accent, borderRadius: 999 }} />
            </div>
        </div>
    );

    if (!challenge) {
        if (!isOperator) return null;
        return (
            <>
                <button onClick={() => setShowForm(true)}
                    className="w-full flex items-center justify-center gap-2 py-3.5 rounded-2xl font-bold text-sm"
                    style={{ background: 'var(--bg-card)', border: '1px solid var(--border-accent)', color: 'var(--accent)' }}>
                    <Trophy size={18} /> Start a challenge
                </button>
                {showForm && <ChallengeForm circleId={circleId} onClose={() => setShowForm(false)} />}
            </>
        );
    }

    const c = challenge;
    return (
        <div className="rounded-2xl p-4" style={{
            background: 'linear-gradient(135deg, rgba(139,92,246,0.14), var(--bg-card))',
            border: '1px solid var(--border-accent)',
        }}>
            <div className="flex items-start gap-2 mb-1">
                <Trophy size={18} style={{ color: 'var(--accent)', marginTop: 2 }} />
                <div className="flex-1">
                    <div className="font-black" style={{ color: 'var(--text-primary)' }}>{c.title}</div>
                    {c.reward && <div className="text-xs mt-0.5" style={{ color: '#FBBF24' }}>🎁 {c.reward}</div>}
                </div>
                <span className="text-[11px] font-bold px-2 py-1 rounded-full shrink-0"
                    style={{ background: 'var(--badge-bg)', color: 'var(--accent)' }}>
                    {c.status === 'CLOSED' ? 'Ended' : `${c.daysLeft}d left`}
                </span>
            </div>

            {c.description && <p className="text-xs mb-3" style={{ color: 'var(--text-muted)' }}>{c.description}</p>}

            {c.goalValue != null && bar('You', c.myPct, `${c.myValue} / ${c.goalValue} km`, 'linear-gradient(90deg,#8b5cf6,#3b82f6)')}
            {c.collectiveGoal != null && bar('Club', c.clubPct, `${c.clubTotal} / ${c.collectiveGoal} km`, 'linear-gradient(90deg,#22c55e,#15803d)')}

            <div className="mt-2 space-y-1.5">
                {c.standings.length === 0 && (
                    <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                        No runs logged yet — log a run to get on the board.
                    </p>
                )}
                {c.standings.slice(0, 5).map((s) => (
                    <div key={s.userId} className="flex items-center gap-2.5 text-sm py-1 px-2 rounded-lg"
                        style={c.myRank && s.rank === c.myRank ? { background: 'rgba(139,92,246,0.12)' } : undefined}>
                        <span className="w-6 text-center" style={{ color: s.winner ? '#FBBF24' : 'var(--text-muted)' }}>{medal(s.rank)}</span>
                        <span className="flex-1 truncate" style={{ color: 'var(--text-primary)' }}>
                            {s.realName || s.alias || 'Runner'}
                            {s.winner && <Medal size={12} style={{ display: 'inline', marginLeft: 4, color: '#FBBF24' }} />}
                            {s.flagged && <AlertTriangle size={12} style={{ display: 'inline', marginLeft: 4, color: '#FBBF24' }} />}
                        </span>
                        <span className="font-bold" style={{ color: 'var(--accent)' }}>{s.value} km</span>
                    </div>
                ))}
            </div>

            {/* Log your run — any member */}
            {c.status === 'ACTIVE' && (
                <button onClick={() => setShowLog(true)}
                    className="w-full mt-3 flex items-center justify-center gap-2 py-2.5 rounded-xl font-bold text-sm"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    <Plus size={16} /> Log your run
                </button>
            )}

            {/* Owner flagged-run review */}
            {isOperator && (c.flaggedRuns?.length ?? 0) > 0 && (
                <div className="mt-3 rounded-xl p-2.5" style={{ background: 'rgba(251,191,36,0.08)', border: '1px solid rgba(251,191,36,0.3)' }}>
                    <div className="text-[11px] font-bold mb-1.5 flex items-center gap-1" style={{ color: '#FBBF24' }}>
                        <AlertTriangle size={12} /> Flagged for review ({c.flaggedRuns!.length})
                    </div>
                    {c.flaggedRuns!.map((f) => (
                        <div key={f.logId} className="flex items-center gap-2 text-xs py-1" style={{ color: 'var(--text-secondary)' }}>
                            <span className="flex-1 truncate">{f.realName || f.alias} · {f.distanceKm} km · {f.reason}</span>
                            <button onClick={() => removeMut.mutate(f.logId)} disabled={removeMut.isPending}
                                className="px-2 py-0.5 rounded-md font-semibold"
                                style={{ color: '#fca5a5', border: '1px solid rgba(239,68,68,0.3)' }}>Remove</button>
                        </div>
                    ))}
                </div>
            )}

            {isOperator && c.status === 'ACTIVE' && (
                <button onClick={() => closeMut.mutate()} disabled={closeMut.isPending}
                    className="mt-3 text-xs font-semibold flex items-center gap-1.5" style={{ color: 'var(--text-muted)' }}>
                    <Flag size={12} /> End challenge
                </button>
            )}

            {showLog && <LogRunModal circleId={circleId} challengeId={c.id} onClose={() => setShowLog(false)} />}
        </div>
    );
};

// ── Log run modal ──
const LogRunModal: React.FC<{ circleId: string; challengeId: string; onClose: () => void }> = ({ circleId, challengeId, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [km, setKm] = useState('');
    const [mins, setMins] = useState('');

    const logMut = useMutation({
        mutationFn: () => challengeService.logRun(circleId, challengeId, {
            distanceKm: Number(km),
            durationSeconds: mins ? Math.round(Number(mins) * 60) : undefined,
        }),
        onSuccess: (c) => {
            const flaggedMine = c.standings.find((s) => s.rank === c.myRank)?.flagged;
            addToast({ type: 'success', message: flaggedMine ? 'Logged — flagged for review (unusually fast)' : 'Run logged!' });
            qc.invalidateQueries({ queryKey: ['activeChallenge', circleId] });
            onClose();
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not log run' }),
    });

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    <Plus size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Log your run</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>
                <div className="grid grid-cols-2 gap-2.5">
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Distance (km)</label>
                        <input type="number" value={km} onChange={(e) => setKm(e.target.value)} placeholder="5.2"
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Time (min)</label>
                        <input type="number" value={mins} onChange={(e) => setMins(e.target.value)} placeholder="32"
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                </div>
                <button disabled={!km || logMut.isPending} onClick={() => logMut.mutate()}
                    className="w-full mt-4 rounded-xl py-3 font-bold text-sm disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    {logMut.isPending ? 'Logging…' : 'Add to challenge'}
                </button>
            </div>
        </div>
    );
};

// ── Create form (modal) ──
const ChallengeForm: React.FC<{ circleId: string; onClose: () => void }> = ({ circleId, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [form, setForm] = useState<CreateChallengeRequest>({
        title: '', description: '', metric: 'DISTANCE',
        goalValue: null, collectiveGoal: null,
        startDate: todayISO(), endDate: monthEndISO(), reward: '',
    });

    const createMut = useMutation({
        mutationFn: () => challengeService.create(circleId, {
            ...form,
            goalValue: form.goalValue ? Number(form.goalValue) : null,
            collectiveGoal: form.collectiveGoal ? Number(form.collectiveGoal) : null,
        }),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Challenge posted to the circle!' });
            qc.invalidateQueries({ queryKey: ['activeChallenge', circleId] });
            qc.invalidateQueries({ queryKey: ['circleBroadcasts', circleId] });
            onClose();
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not create challenge' }),
    });

    const fld = (label: string, key: keyof CreateChallengeRequest, type = 'text', ph = '') => (
        <div className="mb-3">
            <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>{label}</label>
            <input type={type} value={(form[key] as any) ?? ''} placeholder={ph}
                onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
        </div>
    );

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-md rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    <Trophy size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>New challenge</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>
                {fld('Title', 'title', 'text', 'October Mileage Madness')}
                {fld('Description', 'description', 'text', 'Most km this month wins')}
                <div className="text-xs font-semibold mb-3" style={{ color: 'var(--accent)' }}>📏 Metric: Distance (km)</div>
                <div className="grid grid-cols-2 gap-2.5">
                    {fld('Personal goal (km)', 'goalValue', 'number', '100')}
                    {fld('Club goal (km)', 'collectiveGoal', 'number', '1000')}
                    {fld('Start', 'startDate', 'date')}
                    {fld('End', 'endDate', 'date')}
                </div>
                {fld('Reward', 'reward', 'text', 'Top 3 → free month + medal')}
                <button disabled={!form.title || createMut.isPending} onClick={() => createMut.mutate()}
                    className="w-full mt-2 rounded-xl py-3.5 font-bold text-sm disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    {createMut.isPending ? 'Posting…' : 'Post challenge to circle'}
                </button>
            </div>
        </div>
    );
};
