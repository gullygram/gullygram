import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { ChevronDown, ChevronRight, Plus, CalendarClock, Repeat, Users, ClipboardCheck, QrCode } from 'lucide-react';
import { circleService, type CircleMemberSummary } from '@/services/circleService';
import { huddleService } from '@/services/huddleService';
import type { Circle } from '@/types/circle';
import { AddChildModal } from '@/components/circles/AddChildModal';
import { CreateHuddleModal } from '@/components/huddles/CreateHuddleModal';
import { RecurringScheduleModal } from '@/components/huddles/RecurringScheduleModal';
import { RosterCheckin } from '@/components/huddles/RosterCheckin';
import { CollectPaymentModal } from '@/components/academy/CollectPaymentModal';
import { fmtTimeIST, formatNextSession } from '@/utils/time';

const ACCENT = '#2da8ff';

const feeBadge = (status?: string | null) => {
    switch (status) {
        case 'ACTIVE': return { label: 'Paid', color: '#22c55e' };
        case 'TRIAL': return { label: 'Trial', color: '#FBBF24' };
        case 'EXPIRED':
        case 'TRIAL_EXPIRED': return { label: 'Unpaid', color: '#EF4444' };
        default: return { label: status || 'Free', color: 'var(--text-muted)' };
    }
};

interface Props {
    batch: Circle;
    defaultOpen?: boolean;
    autoOpenAddChild?: boolean;
    /** Coach's UPI ID + display name — enables the per-kid "Collect payment" QR for paid batches. */
    upiId?: string;
    payeeName?: string;
}

export const BatchPanel: React.FC<Props> = ({ batch, defaultOpen, autoOpenAddChild, upiId, payeeName }) => {
    const [open, setOpen] = useState(!!defaultOpen || !!autoOpenAddChild);
    const [showAddChild, setShowAddChild] = useState(!!autoOpenAddChild);
    const [showSchedule, setShowSchedule] = useState(false);
    const [showRecurring, setShowRecurring] = useState(false);
    const [activeHuddleId, setActiveHuddleId] = useState<string | null>(null);
    const [collectingFor, setCollectingFor] = useState<CircleMemberSummary | null>(null);

    const { data: members = [] } = useQuery({
        queryKey: ['circleMembers', batch.id],
        queryFn: () => circleService.getMembers(batch.id),
        enabled: open,
    });
    const kids = members.filter((m) => m.role === 'MEMBER');

    const { data: huddles = [] } = useQuery({
        queryKey: ['circleHuddles', batch.id],
        queryFn: () => huddleService.getCircleHuddles(batch.id),
        enabled: open,
    });
    const upcoming = huddles
        .filter((h) => h.status !== 'CANCELLED' && new Date(h.startTime).getTime() > Date.now() - 3 * 60 * 60 * 1000)
        .sort((a, b) => +new Date(a.startTime) - +new Date(b.startTime));

    return (
        <div className="rounded-2xl overflow-hidden" style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
            <button onClick={() => setOpen((o) => !o)} className="w-full flex items-center gap-3 p-4 text-left">
                <div className="flex-1 min-w-0">
                    <div className="font-bold truncate" style={{ color: 'var(--text-primary)' }}>{batch.name}</div>
                    <div className="text-xs" style={{ color: 'var(--text-muted)' }}>
                        {batch.paid ? `₹${batch.pricePerMonth}/mo` : 'Free'} · {batch.memberCount ?? 0} member{batch.memberCount === 1 ? '' : 's'}
                    </div>
                </div>
                {open ? <ChevronDown size={18} style={{ color: 'var(--text-muted)' }} /> : <ChevronRight size={18} style={{ color: 'var(--text-muted)' }} />}
            </button>

            {open && (
                <div className="px-4 pb-4 space-y-4">
                    {/* Roster */}
                    <div>
                        <div className="flex items-center justify-between mb-2">
                            <span className="text-[11px] font-bold uppercase tracking-wide flex items-center gap-1.5" style={{ color: 'var(--text-muted)' }}>
                                <Users size={12} /> Kids ({kids.length})
                            </span>
                            <button onClick={() => setShowAddChild(true)} className="text-xs font-bold flex items-center gap-1" style={{ color: ACCENT }}>
                                <Plus size={13} /> Add child
                            </button>
                        </div>
                        {kids.length === 0 ? (
                            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>No kids yet — add your first one.</p>
                        ) : batch.paid ? (
                            <div className="space-y-1.5">
                                {kids.map((k) => {
                                    const badge = feeBadge(k.subscriptionStatus);
                                    const unpaid = k.subscriptionStatus !== 'ACTIVE';
                                    return (
                                        <div key={k.userId} className="flex items-center gap-2 rounded-xl px-3 py-2"
                                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
                                            <span className="flex-1 text-sm font-semibold truncate" style={{ color: 'var(--text-primary)' }}>
                                                {k.realName || k.alias}
                                            </span>
                                            <span className="text-[10px] font-bold px-2 py-1 rounded-full flex-shrink-0"
                                                style={{ color: badge.color, border: `1px solid ${badge.color}33` }}>
                                                {badge.label}
                                            </span>
                                            {unpaid && upiId && (
                                                <button onClick={() => setCollectingFor(k)}
                                                    className="text-xs font-bold flex items-center gap-1 flex-shrink-0" style={{ color: ACCENT }}>
                                                    <QrCode size={13} /> Collect
                                                </button>
                                            )}
                                        </div>
                                    );
                                })}
                                {!upiId && (
                                    <p className="text-[11px]" style={{ color: 'var(--text-muted)' }}>
                                        Add a UPI ID in Payment settings to collect fees via QR.
                                    </p>
                                )}
                            </div>
                        ) : (
                            <div className="flex flex-wrap gap-1.5">
                                {kids.map((k) => (
                                    <span key={k.userId} className="px-2.5 py-1 rounded-full text-xs font-semibold"
                                        style={{ background: 'var(--bg-input)', color: 'var(--text-secondary)' }}>
                                        {k.realName || k.alias}
                                    </span>
                                ))}
                            </div>
                        )}
                    </div>

                    {/* Sessions + attendance */}
                    <div>
                        <div className="flex items-center justify-between mb-2">
                            <span className="text-[11px] font-bold uppercase tracking-wide flex items-center gap-1.5" style={{ color: 'var(--text-muted)' }}>
                                <ClipboardCheck size={12} /> Sessions
                            </span>
                            <div className="flex gap-3">
                                <button onClick={() => setShowRecurring(true)} className="text-xs font-bold flex items-center gap-1" style={{ color: ACCENT }}>
                                    <Repeat size={12} /> Auto
                                </button>
                                <button onClick={() => setShowSchedule(true)} className="text-xs font-bold flex items-center gap-1" style={{ color: ACCENT }}>
                                    <CalendarClock size={12} /> Schedule
                                </button>
                            </div>
                        </div>
                        {upcoming.length === 0 ? (
                            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>No sessions scheduled.</p>
                        ) : (
                            <div className="space-y-1.5">
                                {upcoming.slice(0, 5).map((h) => (
                                    <div key={h.id}>
                                        <button onClick={() => setActiveHuddleId((cur) => (cur === h.id ? null : h.id))}
                                            className="w-full flex items-center justify-between rounded-xl px-3 py-2"
                                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
                                            <span className="text-xs font-semibold truncate" style={{ color: 'var(--text-primary)' }}>
                                                {formatNextSession(h.startTime)} · {fmtTimeIST(h.startTime)} · {h.title}
                                            </span>
                                            <span className="text-[11px] font-bold flex-shrink-0 ml-2" style={{ color: ACCENT }}>
                                                {activeHuddleId === h.id ? 'Hide' : 'Attendance'}
                                            </span>
                                        </button>
                                        {activeHuddleId === h.id && (
                                            <div className="mt-2">
                                                <RosterCheckin huddleId={h.id} circleId={batch.id} />
                                            </div>
                                        )}
                                    </div>
                                ))}
                            </div>
                        )}
                    </div>
                </div>
            )}

            {showAddChild && <AddChildModal circleId={batch.id} onClose={() => setShowAddChild(false)} />}
            {showSchedule && (
                <CreateHuddleModal isOpen circleId={batch.id} circleName={batch.name} onClose={() => setShowSchedule(false)} />
            )}
            {showRecurring && (
                <RecurringScheduleModal circleId={batch.id} circleName={batch.name} lat={batch.lat} lon={batch.lon} onClose={() => setShowRecurring(false)} />
            )}
            {collectingFor && upiId && (
                <CollectPaymentModal
                    circleId={batch.id}
                    batchName={batch.name}
                    kidName={collectingFor.realName || collectingFor.alias || 'this kid'}
                    kidUserId={collectingFor.userId}
                    amount={batch.pricePerMonth}
                    upiId={upiId}
                    payeeName={payeeName || 'Coach'}
                    onClose={() => setCollectingFor(null)}
                />
            )}
        </div>
    );
};
