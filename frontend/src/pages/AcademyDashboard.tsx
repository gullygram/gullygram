import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, Users, IndianRupee, Activity, Layers, UserPlus, ChevronRight, Flame, Plus, Camera, X, Landmark } from 'lucide-react';
import { academyService } from '@/services/academyService';
import { societyService } from '@/services/societyService';
import { CreateBatchModal } from '@/components/academy/CreateBatchModal';
import { PayoutDetailsModal } from '@/components/academy/PayoutDetailsModal';
import { ImageUpload } from '@/components/ImageUpload';
import { useToastStore } from '@/store/toastStore';

type Tab = 'batches' | 'coaches' | 'students';

const feeColor = (s?: string) => {
    switch (s) {
        case 'ACTIVE':
        case 'FREE': return '#22c55e';
        case 'TRIAL': return '#FBBF24';
        case 'EXPIRED':
        case 'TRIAL_EXPIRED': return '#EF4444';
        default: return 'var(--text-muted)';
    }
};

export const AcademyDashboard: React.FC = () => {
    const { id = '' } = useParams();
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const qc = useQueryClient();
    const [tab, setTab] = useState<Tab>('students');
    const [coachEmail, setCoachEmail] = useState('');
    const [batchFilter, setBatchFilter] = useState<string>(''); // '' = all batches
    const [showCreateBatch, setShowCreateBatch] = useState(false);
    const [editingBanner, setEditingBanner] = useState(false);
    const [showPayoutDetails, setShowPayoutDetails] = useState(false);

    const { data: academy } = useQuery({ queryKey: ['academy', id], queryFn: () => academyService.getById(id) });
    const { data: kpis } = useQuery({ queryKey: ['academyKpis', id], queryFn: () => academyService.getKpis(id) });
    const { data: batches } = useQuery({ queryKey: ['academyBatches', id], queryFn: () => academyService.getBatches(id) });
    const { data: coaches } = useQuery({ queryKey: ['academyCoaches', id], queryFn: () => academyService.getCoaches(id) });
    const { data: students } = useQuery({ queryKey: ['academyStudents', id], queryFn: () => academyService.getStudents(id) });

    const addCoach = useMutation({
        mutationFn: (email: string) => academyService.addCoach(id, email),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Coach added' });
            setCoachEmail('');
            qc.invalidateQueries({ queryKey: ['academyCoaches', id] });
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not add coach' }),
    });

    const updateBanner = useMutation({
        mutationFn: (bannerUrl: string) => societyService.update(id, { societyBannerUrl: bannerUrl }),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Banner updated' });
            qc.invalidateQueries({ queryKey: ['academy', id] });
            qc.invalidateQueries({ queryKey: ['society', id] });
            setEditingBanner(false);
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not update banner' }),
    });

    const kpiCard = (label: string, value: React.ReactNode, Icon: any, accent?: boolean) => (
        <div
            className="rounded-2xl p-3.5"
            style={{
                background: 'var(--bg-card)',
                border: `1px solid ${accent ? 'var(--border-accent)' : 'var(--border-subtle)'}`,
            }}
        >
            <Icon size={16} style={{ color: accent ? 'var(--accent)' : 'var(--text-muted)' }} />
            <div className="text-2xl font-black mt-1.5" style={{ color: 'var(--text-primary)' }}>{value}</div>
            <div className="text-[11px] uppercase tracking-wide mt-0.5" style={{ color: 'var(--text-muted)' }}>{label}</div>
        </div>
    );

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-5">
                    <button onClick={() => navigate('/academy')} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black truncate flex-1" style={{ color: 'var(--text-primary)' }}>
                        {academy?.name || 'Academy'}
                    </h1>
                    <button onClick={() => setEditingBanner(true)}
                        className="flex items-center gap-1.5 px-3 py-1.5 rounded-full text-xs font-bold flex-shrink-0"
                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                        <Camera size={13} /> Banner
                    </button>
                </div>

                {/* KPI strip — revenue card shows only to the owner (null for others) */}
                <div className="grid grid-cols-2 gap-2.5 mb-5">
                    {kpiCard('active members', kpis?.activeMembers ?? '—', Users)}
                    {kpis?.monthlyRevenue != null &&
                        kpiCard('this month', <span>₹{kpis.monthlyRevenue}</span>, IndianRupee, true)}
                    {kpiCard('batches', kpis?.batchCount ?? '—', Layers)}
                    {kpiCard('coaches', kpis?.coachCount ?? '—', Activity)}
                </div>

                {/* Tabs */}
                <div className="flex gap-1 p-1 rounded-xl mb-4" style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                    {(['batches', 'coaches', 'students'] as Tab[]).map((t) => (
                        <button
                            key={t}
                            onClick={() => setTab(t)}
                            className="flex-1 py-2 rounded-lg text-sm font-semibold capitalize"
                            style={tab === t
                                ? { background: 'var(--accent)', color: '#fff' }
                                : { color: 'var(--text-secondary)' }}
                        >
                            {t}
                        </button>
                    ))}
                </div>

                {/* Batches */}
                {tab === 'batches' && (
                    <div className="space-y-2.5">
                        <button onClick={() => setShowCreateBatch(true)}
                            className="w-full flex items-center justify-center gap-2 py-3 rounded-xl font-bold text-sm"
                            style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                            <Plus size={16} /> Create batch
                        </button>
                        {batches?.map((b) => (
                            <button key={b.id} onClick={() => navigate(`/circles/${b.id}`)}
                                className="w-full rounded-2xl p-4 flex items-center gap-3 text-left"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                <div className="flex-1">
                                    <div className="font-bold" style={{ color: 'var(--text-primary)' }}>{b.name}</div>
                                    <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                                        {b.paid ? `₹${b.pricePerMonth}/mo` : 'Free'} · {b.memberCount ?? 0} members · tap to add kids & take attendance
                                    </div>
                                </div>
                                <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                            </button>
                        ))}
                        {(!batches || batches.length === 0) && <Empty label="No batches yet" />}
                    </div>
                )}

                {/* Coaches */}
                {tab === 'coaches' && (
                    <div className="space-y-2.5">
                        {academy?.myRole === 'OWNER' && (
                            <button onClick={() => setShowPayoutDetails(true)}
                                className="w-full flex items-center justify-between rounded-2xl px-3.5 py-3"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                <span className="flex items-center gap-2 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                                    <Landmark size={15} style={{ color: academy?.hasBankAccount ? '#22c55e' : 'var(--accent)' }} />
                                    Payout details
                                </span>
                                <span className="text-xs font-bold" style={{ color: academy?.hasBankAccount ? '#22c55e' : 'var(--accent)' }}>
                                    {academy?.hasBankAccount ? '✓ On file' : 'Set up →'}
                                </span>
                            </button>
                        )}
                        <div className="flex gap-2 mb-1">
                            <input
                                value={coachEmail}
                                onChange={(e) => setCoachEmail(e.target.value)}
                                placeholder="Coach email…"
                                className="flex-1 rounded-xl px-3 py-2.5 text-sm outline-none"
                                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                            />
                            <button
                                onClick={() => coachEmail && addCoach.mutate(coachEmail)}
                                className="px-3 rounded-xl grid place-items-center"
                                style={{ background: 'rgba(139,92,246,0.16)', border: '1px solid var(--border-accent)', color: 'var(--accent)' }}
                            >
                                <UserPlus size={18} />
                            </button>
                        </div>
                        {coaches?.map((c) => (
                            <div key={c.userId} className="rounded-2xl p-3.5 flex items-center gap-3"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                <div className="w-9 h-9 rounded-xl grid place-items-center font-bold text-sm"
                                    style={{ background: 'linear-gradient(135deg,#3b82f6,#0891b2)', color: '#fff' }}>
                                    {(c.realName || c.alias || '?').charAt(0)}
                                </div>
                                <div className="flex-1">
                                    <div className="font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>
                                        {c.realName || c.alias}
                                    </div>
                                </div>
                                <span className="text-[10px] font-bold px-2 py-1 rounded-md"
                                    style={{ background: 'var(--badge-bg)', color: 'var(--accent)' }}>{c.role}</span>
                            </div>
                        ))}
                    </div>
                )}

                {/* Students roll-up */}
                {tab === 'students' && (
                    <div className="space-y-2.5">
                        {/* Batch filter — keeps the roster manageable across many batches */}
                        {batches && batches.length > 1 && (
                            <div className="flex gap-2 overflow-x-auto pb-1 -mx-1 px-1">
                                <FilterChip label="All" active={batchFilter === ''} onClick={() => setBatchFilter('')} />
                                {batches.map((b) => (
                                    <FilterChip key={b.id} label={b.name} active={batchFilter === b.id} onClick={() => setBatchFilter(b.id)} />
                                ))}
                            </div>
                        )}
                        {students === undefined && [0, 1, 2, 3].map((i) => (
                            <div key={`sk-${i}`} className="rounded-2xl p-3.5 animate-pulse"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', height: 64 }} />
                        ))}
                        {students?.filter((s) => !batchFilter || s.batchId === batchFilter).map((s) => (
                            <button
                                key={`${s.batchId}-${s.userId}`}
                                onClick={() => navigate(`/academy/${id}/skills/${s.batchId}/${s.userId}`)}
                                className="w-full rounded-2xl p-3.5 flex items-center gap-3 text-left"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}
                            >
                                <div className="w-9 h-9 rounded-xl grid place-items-center font-bold text-sm"
                                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                                    {(s.realName || s.alias || '?').charAt(0)}
                                </div>
                                <div className="flex-1 min-w-0">
                                    <div className="font-semibold text-sm flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                                        {s.realName || s.alias}
                                        {s.stage && (
                                            <span className="text-[9px] font-bold px-1.5 py-0.5 rounded"
                                                style={{ background: 'rgba(6,182,212,0.14)', color: '#7dd3fc' }}>{s.stage}</span>
                                        )}
                                    </div>
                                    <div className="text-xs flex items-center gap-2 mt-0.5" style={{ color: 'var(--text-muted)' }}>
                                        {s.batchName}
                                        {s.streak > 0 && <span className="flex items-center gap-0.5" style={{ color: '#F97316' }}><Flame size={11} /> {s.streak}</span>}
                                    </div>
                                </div>
                                <span className="text-[10px] font-bold px-2 py-1 rounded-full"
                                    style={{ color: feeColor(s.feeStatus), border: `1px solid ${feeColor(s.feeStatus)}33` }}>
                                    {s.feeStatus}
                                </span>
                                <ChevronRight size={16} style={{ color: 'var(--text-muted)' }} />
                            </button>
                        ))}
                        {students && students.filter((s) => !batchFilter || s.batchId === batchFilter).length === 0 && (
                            <Empty label={batchFilter ? 'No students in this batch' : 'No students enrolled yet'} />
                        )}
                    </div>
                )}
            </div>

            {showCreateBatch && (
                <CreateBatchModal
                    academyId={id}
                    societyName={academy?.name || 'the academy'}
                    lat={academy?.lat}
                    lon={academy?.lon}
                    hasAcademyBankAccount={academy?.hasBankAccount}
                    onClose={() => setShowCreateBatch(false)}
                />
            )}

            {editingBanner && (
                <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
                    style={{ background: 'rgba(0,0,0,0.6)' }} onClick={() => setEditingBanner(false)}>
                    <div className="w-full max-w-sm rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                        style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                        <div className="flex items-center gap-2 mb-4">
                            <Camera size={18} style={{ color: 'var(--accent)' }} />
                            <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Society banner</h3>
                            <button onClick={() => setEditingBanner(false)}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                        </div>
                        <ImageUpload
                            folder="society-banners"
                            currentImageUrl={academy?.bannerUrl || undefined}
                            label="Upload a photo of your venue or kids training"
                            className="w-full"
                            onImageUploaded={(url) => { if (url) updateBanner.mutate(url); }}
                        />
                        {updateBanner.isPending && <p className="text-xs mt-2 text-center" style={{ color: 'var(--text-muted)' }}>Saving…</p>}
                    </div>
                </div>
            )}

            {showPayoutDetails && (
                <PayoutDetailsModal academyId={id} hasBankAccount={academy?.hasBankAccount} upiId={academy?.upiId} onClose={() => setShowPayoutDetails(false)} />
            )}
        </div>
    );
};

const Empty: React.FC<{ label: string }> = ({ label }) => (
    <div className="rounded-2xl p-8 text-center text-sm"
        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-muted)' }}>
        {label}
    </div>
);

const FilterChip: React.FC<{ label: string; active: boolean; onClick: () => void }> = ({ label, active, onClick }) => (
    <button onClick={onClick} className="whitespace-nowrap px-3 py-1.5 rounded-full text-xs font-bold flex-shrink-0"
        style={active
            ? { background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }
            : { background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
        {label}
    </button>
);
