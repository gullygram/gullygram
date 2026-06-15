import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { X, Plus, ArrowLeft, MapPin, CalendarClock } from 'lucide-react';
import { facilityService, type Facility } from '@/services/facilityService';
import { useToastStore } from '@/store/toastStore';

const hhmm = (iso: string) => new Date(iso).toLocaleTimeString('en-IN', { hour: '2-digit', minute: '2-digit' });
const todayISO = () => new Date().toISOString().slice(0, 10);

interface Props { circleId: string; isOperator: boolean; onClose: () => void; }

export const FacilitiesModal: React.FC<Props> = ({ circleId, isOperator, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [creating, setCreating] = useState(false);
    const [selected, setSelected] = useState<Facility | null>(null);
    const [date, setDate] = useState(todayISO());
    const [asSession, setAsSession] = useState(false);
    const [form, setForm] = useState({ name: '', type: 'COURT', openTime: '06:00', closeTime: '22:00', slotMinutes: '60' });

    const { data: facilities = [] } = useQuery({ queryKey: ['facilities', circleId], queryFn: () => facilityService.list(circleId) });
    const { data: avail, refetch: refetchAvail } = useQuery({
        queryKey: ['availability', selected?.id, date],
        queryFn: () => facilityService.availability(selected!.id, date),
        enabled: !!selected,
    });

    const createMut = useMutation({
        mutationFn: () => facilityService.create(circleId, { name: form.name.trim(), type: form.type, openTime: form.openTime, closeTime: form.closeTime, slotMinutes: Number(form.slotMinutes) || 60 }),
        onSuccess: () => { addToast({ type: 'success', message: 'Facility added' }); setCreating(false); setForm({ ...form, name: '' }); qc.invalidateQueries({ queryKey: ['facilities', circleId] }); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not add' }),
    });

    const bookMut = useMutation({
        mutationFn: (s: { start: string; end: string }) => facilityService.book(selected!.id, { startTime: s.start, endTime: s.end, asSession, title: asSession ? selected!.name + ' session' : undefined }),
        onSuccess: () => { addToast({ type: 'success', message: 'Booked' }); refetchAvail(); qc.invalidateQueries({ queryKey: ['circleHuddles', circleId] }); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not book' }),
    });

    const fld = (label: string, key: keyof typeof form, type = 'text') => (
        <div className="mb-2.5">
            <label className="block text-xs font-semibold mb-1" style={{ color: 'var(--input-label)' }}>{label}</label>
            <input type={type} value={form[key]} onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
        </div>
    );

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-md rounded-2xl p-5 max-h-[92vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    {(selected || creating) && <button onClick={() => { setSelected(null); setCreating(false); }}><ArrowLeft size={18} style={{ color: 'var(--text-secondary)' }} /></button>}
                    <MapPin size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>
                        {selected ? selected.name : creating ? 'New facility' : 'Facilities'}
                    </h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>

                {/* List */}
                {!selected && !creating && (
                    <>
                        <div className="space-y-2 mb-3">
                            {facilities.length === 0 && <p className="text-xs" style={{ color: 'var(--text-muted)' }}>No facilities yet.</p>}
                            {facilities.map((f) => (
                                <button key={f.id} onClick={() => setSelected(f)} className="w-full flex items-center gap-2 rounded-xl p-3 text-left"
                                    style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                    <span className="flex-1 font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>{f.name}</span>
                                    <span className="text-xs" style={{ color: 'var(--text-muted)' }}>{f.openTime}–{f.closeTime}</span>
                                </button>
                            ))}
                        </div>
                        {isOperator && (
                            <button onClick={() => setCreating(true)} className="w-full flex items-center justify-center gap-2 py-3 rounded-xl font-bold text-sm"
                                style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                                <Plus size={16} /> Add facility
                            </button>
                        )}
                    </>
                )}

                {/* Create */}
                {creating && (
                    <>
                        {fld('Name', 'name')}
                        {fld('Type', 'type')}
                        <div className="grid grid-cols-3 gap-2">{fld('Open', 'openTime')}{fld('Close', 'closeTime')}{fld('Slot (min)', 'slotMinutes', 'number')}</div>
                        <button disabled={!form.name.trim() || createMut.isPending} onClick={() => createMut.mutate()}
                            className="w-full mt-2 rounded-xl py-3 font-bold text-sm disabled:opacity-50"
                            style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                            {createMut.isPending ? 'Saving…' : 'Save facility'}
                        </button>
                    </>
                )}

                {/* Availability grid */}
                {selected && (
                    <>
                        <div className="flex items-center gap-2 mb-3">
                            <CalendarClock size={15} style={{ color: 'var(--text-muted)' }} />
                            <input type="date" value={date} onChange={(e) => setDate(e.target.value)}
                                className="rounded-lg px-2 py-1.5 text-sm outline-none"
                                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                            {isOperator && (
                                <label className="ml-auto flex items-center gap-1.5 text-xs" style={{ color: 'var(--text-secondary)' }}>
                                    <input type="checkbox" checked={asSession} onChange={(e) => setAsSession(e.target.checked)} /> as session
                                </label>
                            )}
                        </div>
                        <div className="grid grid-cols-2 gap-2">
                            {avail?.slots.map((s, i) => (
                                <button key={i} disabled={s.booked || bookMut.isPending}
                                    onClick={() => bookMut.mutate({ start: s.start, end: s.end })}
                                    className="py-2.5 rounded-xl text-sm font-semibold"
                                    style={s.booked
                                        ? { background: 'var(--bg-card)', color: 'var(--text-muted)', border: '1px solid var(--border-subtle)' }
                                        : { background: 'rgba(34,197,94,0.12)', color: '#86efac', border: '1px solid rgba(34,197,94,0.35)' }}>
                                    {hhmm(s.start)}{s.booked ? ' · booked' : ''}
                                </button>
                            ))}
                        </div>
                    </>
                )}
            </div>
        </div>
    );
};
