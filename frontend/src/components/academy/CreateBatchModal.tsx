import React, { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { X, Layers, Baby, Dumbbell, Landmark } from 'lucide-react';
import { academyService } from '@/services/academyService';
import type { Circle } from '@/types/circle';
import { useToastStore } from '@/store/toastStore';

interface Props {
    academyId: string;
    societyName: string;
    lat?: number;
    lon?: number;
    onClose: () => void;
    /** When provided, called with the new batch instead of navigating away (inline/embedded use). */
    onCreated?: (circle: Circle) => void;
    /** If the academy already has payout details on file, a paid batch inherits them — no need to ask again. */
    hasAcademyBankAccount?: boolean;
}

const SPORTS = [
    { label: 'Multi-sport', emoji: '🏆' },
    { label: 'Swimming', emoji: '🏊' },
    { label: 'Badminton', emoji: '🏸' },
    { label: 'Football', emoji: '⚽' },
    { label: 'Cricket', emoji: '🏏' },
    { label: 'Tennis', emoji: '🎾' },
    { label: 'Skating', emoji: '🛼' },
    { label: 'Fitness', emoji: '🧘' },
];

export const CreateBatchModal: React.FC<Props> = ({ academyId, societyName, lat, lon, onClose, onCreated, hasAcademyBankAccount }) => {
    const qc = useQueryClient();
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const [sport, setSport] = useState('');
    const [name, setName] = useState('');
    const [nameTouched, setNameTouched] = useState(false);
    const [audience, setAudience] = useState<'KIDS' | 'ADULTS'>('KIDS');
    const [isPaid, setIsPaid] = useState(false);
    const [pricePerMonth, setPricePerMonth] = useState('');
    const [coachWhatsappNumber, setCoachWhatsappNumber] = useState('');
    const [bankAccountHolder, setBankAccountHolder] = useState('');
    const [bankAccountNumber, setBankAccountNumber] = useState('');
    const [bankIfsc, setBankIfsc] = useState('');

    const pickSport = (label: string) => {
        setSport(label);
        // Auto-fill a sensible name unless the coach has already typed their own.
        if (!nameTouched) setName(`${label} — ${audience === 'KIDS' ? 'Kids' : 'Adults'}`);
    };

    const pickAudience = (v: 'KIDS' | 'ADULTS') => {
        setAudience(v);
        if (!nameTouched && sport) setName(`${sport} — ${v === 'KIDS' ? 'Kids' : 'Adults'}`);
    };

    const invalidate = () => {
        qc.invalidateQueries({ queryKey: ['academyBatches', academyId] });
        qc.invalidateQueries({ queryKey: ['society', academyId] });
        qc.invalidateQueries({ queryKey: ['academyKpis', academyId] });
    };

    const createMut = useMutation({
        mutationFn: () => academyService.createBatch(academyId, {
            name: name.trim(),
            description: `${name.trim()} batch at ${societyName}`,
            isPublic: true,
            pricePerMonth: isPaid ? Number(pricePerMonth) || 0 : 0,
            coachWhatsappNumber: isPaid ? coachWhatsappNumber.trim() : undefined,
            coachBankAccountHolder: isPaid ? bankAccountHolder.trim() || undefined : undefined,
            coachBankAccountNumber: isPaid ? bankAccountNumber.trim() || undefined : undefined,
            coachBankIfsc: isPaid ? bankIfsc.trim() || undefined : undefined,
            trialSessionsAllowed: isPaid ? 1 : 0,
            lat: lat ?? 0,
            lon: lon ?? 0,
            academyId,
            audience,
        }),
        onSuccess: (circle) => {
            addToast({ type: 'success', message: `${name.trim()} created — add your kids now` });
            invalidate();
            onClose();
            if (onCreated) onCreated(circle);
            else navigate(`/circles/${circle.id}`, { state: { openAddChild: true } });
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not create batch' }),
    });

    const needsBankDetails = isPaid && !hasAcademyBankAccount;
    const canSubmit = name.trim().length > 0 && (!isPaid || (
        Number(pricePerMonth) > 0 && coachWhatsappNumber.trim().length > 0
        && (!needsBankDetails || (bankAccountNumber.trim().length > 0 && bankIfsc.trim().length > 0))
    ));

    const AudienceBtn: React.FC<{ v: 'KIDS' | 'ADULTS'; icon: React.ReactNode; label: string }> = ({ v, icon, label }) => (
        <button type="button" onClick={() => pickAudience(v)}
            className="flex-1 flex items-center justify-center gap-2 py-3 rounded-xl text-sm font-bold"
            style={audience === v
                ? { background: 'var(--accent)', color: '#fff' }
                : { background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
            {icon} {label}
        </button>
    );

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5 max-h-[90vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    <Layers size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Create a batch</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>

                <p className="text-xs font-semibold mb-2" style={{ color: 'var(--text-muted)' }}>Sport</p>
                <div className="flex flex-wrap gap-2 mb-3">
                    {SPORTS.map((sp) => (
                        <button key={sp.label} type="button" onClick={() => pickSport(sp.label)}
                            className="px-3 py-2 rounded-full text-xs font-bold flex items-center gap-1.5"
                            style={sport === sp.label
                                ? { background: 'var(--accent)', color: '#fff' }
                                : { background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                            <span>{sp.emoji}</span> {sp.label}
                        </button>
                    ))}
                </div>

                <input value={name} onChange={(e) => { setName(e.target.value); setNameTouched(true); }} placeholder="Batch name — e.g. Palazza City Kids"
                    className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-3"
                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />

                <div className="flex gap-2 mb-3">
                    <AudienceBtn v="KIDS" icon={<Baby size={15} />} label="Kids" />
                    <AudienceBtn v="ADULTS" icon={<Dumbbell size={15} />} label="Adults" />
                </div>

                <div className="flex gap-2 mb-3">
                    <button type="button" onClick={() => setIsPaid(false)}
                        className="flex-1 py-2.5 rounded-xl text-sm font-bold"
                        style={!isPaid ? { background: 'var(--accent)', color: '#fff' } : { background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                        Free
                    </button>
                    <button type="button" onClick={() => setIsPaid(true)}
                        className="flex-1 py-2.5 rounded-xl text-sm font-bold"
                        style={isPaid ? { background: 'var(--accent)', color: '#fff' } : { background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                        Paid
                    </button>
                </div>

                {isPaid && (
                    <div className="space-y-2 mb-3">
                        <input value={pricePerMonth} onChange={(e) => setPricePerMonth(e.target.value)} type="number" min="1" placeholder="Price per month (₹)"
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <input value={coachWhatsappNumber} onChange={(e) => setCoachWhatsappNumber(e.target.value)} placeholder="Your WhatsApp number"
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />

                        {needsBankDetails && (
                            <div className="rounded-xl p-3 space-y-2" style={{ background: 'var(--badge-bg)', border: '1px solid var(--border-subtle)' }}>
                                <p className="text-xs font-semibold flex items-center gap-1.5" style={{ color: 'var(--text-muted)' }}>
                                    <Landmark size={13} /> Payout bank details — we pay out 70% of collected fees here monthly
                                </p>
                                <input value={bankAccountHolder} onChange={(e) => setBankAccountHolder(e.target.value)} placeholder="Account holder name"
                                    className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                                <input value={bankAccountNumber} onChange={(e) => setBankAccountNumber(e.target.value)} placeholder="Account number"
                                    className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                                <input value={bankIfsc} onChange={(e) => setBankIfsc(e.target.value)} placeholder="IFSC code"
                                    className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                            </div>
                        )}
                    </div>
                )}

                <button disabled={!canSubmit || createMut.isPending} onClick={() => createMut.mutate()}
                    className="w-full rounded-xl py-3 font-bold text-sm disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    {createMut.isPending ? 'Creating…' : 'Create batch'}
                </button>
            </div>
        </div>
    );
};
