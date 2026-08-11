import React, { useEffect, useState } from 'react';
import { useQuery, useMutation } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Plus, Trash2, Award } from 'lucide-react';
import { academyService } from '@/services/academyService';
import type { SkillBar } from '@/types/academy';
import { useToastStore } from '@/store/toastStore';

// Sport-specific stage ladders — the coach picks a chip or types a custom stage.
const STAGE_PRESETS: Record<string, string[]> = {
    swimming: ['Water Intro', 'Floating', 'Freestyle - Level 1', 'Freestyle - Level 2', 'Freestyle - Level 3', 'All Strokes'],
    skating: ['Inline - Beginner', 'Inline - Intermediate', 'Inline - Advanced', 'Speed', 'Artistic'],
    badminton: ['Singles - Level 1', 'Singles - Level 2', 'Singles - Level 3', 'Doubles', 'Competitive'],
    karate: ['White Belt', 'Yellow Belt', 'Orange Belt', 'Green Belt', 'Blue Belt', 'Brown Belt', 'Black Belt'],
    'table tennis': ['Rally - Level 1', 'Rally - Level 2', 'Rally - Level 3', 'Spin Mastery', 'Competitive'],
    default: ['Beginner', 'Level 1', 'Level 2', 'Level 3', 'Advanced'],
};

function detectSport(name?: string): string {
    const n = (name || '').toLowerCase();
    if (n.includes('swim')) return 'swimming';
    if (n.includes('skat')) return 'skating';
    if (n.includes('badmin')) return 'badminton';
    if (n.includes('karate') || n.includes('martial')) return 'karate';
    if (n.includes('table tennis') || n.includes('ping') || /\btt\b/.test(n)) return 'table tennis';
    return 'default';
}

export const StudentSkills: React.FC = () => {
    const { id = '', circleId = '', studentId = '' } = useParams();
    const navigate = useNavigate();
    const { addToast } = useToastStore();

    const { data: profile, isLoading } = useQuery({
        queryKey: ['skillProfile', circleId, studentId],
        queryFn: () => academyService.getSkillProfile(circleId, studentId),
    });

    // Look up this batch's name to choose a sport-appropriate stage ladder.
    const { data: batches } = useQuery({
        queryKey: ['academyBatches', id],
        queryFn: () => academyService.getBatches(id),
        enabled: !!id,
    });
    const batchName = batches?.find((b) => b.id === circleId)?.name;
    const stages = STAGE_PRESETS[detectSport(batchName)] || STAGE_PRESETS.default;

    const [stage, setStage] = useState<string>('');
    const [skills, setSkills] = useState<SkillBar[]>([]);

    useEffect(() => {
        if (profile) {
            setStage(profile.currentStage || '');
            setSkills(profile.skills?.length ? profile.skills : [{ skillName: '', level: 1, progressPct: 0 }]);
        }
    }, [profile]);

    const save = useMutation({
        mutationFn: () => academyService.updateSkills(circleId, studentId, { currentStage: stage, skills }),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Skills saved' });
            navigate(`/academy/${id}`);
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not save' }),
    });

    const setSkill = (i: number, patch: Partial<SkillBar>) =>
        setSkills((arr) => arr.map((s, idx) => (idx === i ? { ...s, ...patch } : s)));

    if (isLoading) return <div className="p-6" style={{ color: 'var(--text-muted)' }}>Loading…</div>;

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-5">
                    <button onClick={() => navigate(-1)} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                        <Award size={20} style={{ color: '#06b6d4' }} />
                        {profile?.realName || profile?.alias || 'Student'}
                    </h1>
                </div>
                {batchName && (
                    <div className="text-xs font-semibold mb-4 -mt-2" style={{ color: 'var(--text-muted)' }}>
                        {batchName}
                    </div>
                )}

                {/* Stage ladder — sport-aware chips + free-text for any custom stage */}
                <div className="text-xs font-bold uppercase tracking-wide mb-2" style={{ color: 'var(--text-muted)' }}>
                    Current stage
                </div>
                <input
                    value={stage}
                    placeholder="e.g. Yellow Belt, Freestyle - Level 2"
                    onChange={(e) => setStage(e.target.value)}
                    className="w-full rounded-xl px-3 py-2.5 text-sm font-semibold outline-none mb-2.5"
                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                />
                <div className="flex flex-wrap gap-2 mb-6">
                    {stages.map((st) => (
                        <button
                            key={st}
                            onClick={() => setStage(st)}
                            className="px-3 py-2 rounded-xl text-xs font-bold"
                            style={stage === st
                                ? { background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }
                                : { background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}
                        >
                            {st}
                        </button>
                    ))}
                </div>

                {/* Skill bars */}
                <div className="flex items-center justify-between mb-2">
                    <div className="text-xs font-bold uppercase tracking-wide" style={{ color: 'var(--text-muted)' }}>
                        Skills
                    </div>
                    <button
                        onClick={() => setSkills((a) => [...a, { skillName: '', level: 1, progressPct: 0 }])}
                        className="flex items-center gap-1 text-xs font-semibold"
                        style={{ color: 'var(--accent)' }}
                    >
                        <Plus size={14} /> Add skill
                    </button>
                </div>

                <div className="space-y-3 mb-6">
                    {skills.map((s, i) => (
                        <div key={i} className="rounded-2xl p-3.5"
                            style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                            <div className="flex items-center gap-2 mb-3">
                                <input
                                    value={s.skillName}
                                    placeholder="Skill name"
                                    onChange={(e) => setSkill(i, { skillName: e.target.value })}
                                    className="flex-1 rounded-lg px-2.5 py-2 text-sm outline-none"
                                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                />
                                <div className="flex items-center gap-1 text-xs" style={{ color: 'var(--text-secondary)' }}>
                                    Lvl
                                    <input
                                        type="number" min={0} max={10} value={s.level}
                                        onChange={(e) => setSkill(i, { level: Number(e.target.value) })}
                                        className="w-12 rounded-lg px-2 py-2 text-sm outline-none"
                                        style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                    />
                                </div>
                                <button onClick={() => setSkills((a) => a.filter((_, idx) => idx !== i))} aria-label="Remove">
                                    <Trash2 size={16} style={{ color: '#EF4444' }} />
                                </button>
                            </div>
                            <div className="flex items-center gap-3">
                                <input
                                    type="range" min={0} max={100} value={s.progressPct}
                                    onChange={(e) => setSkill(i, { progressPct: Number(e.target.value) })}
                                    className="flex-1"
                                />
                                <span className="text-xs font-bold w-10 text-right" style={{ color: '#06b6d4' }}>{s.progressPct}%</span>
                            </div>
                        </div>
                    ))}
                </div>

                <button
                    disabled={save.isPending}
                    onClick={() => save.mutate()}
                    className="w-full rounded-xl py-4 font-bold text-base disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#06b6d4,#0e7490)', color: '#fff' }}
                >
                    {save.isPending ? 'Saving…' : 'Save progress'}
                </button>
            </div>
        </div>
    );
};
