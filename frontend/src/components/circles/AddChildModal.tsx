import React, { useEffect, useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { X, Baby, Copy, Check, UserPlus } from 'lucide-react';
import { guardianService, type AddChildResult } from '@/services/guardianService';
import { useToastStore } from '@/store/toastStore';

type Tab = 'new' | 'existing';

export const AddChildModal: React.FC<{ circleId: string; onClose: () => void }> = ({ circleId, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [tab, setTab] = useState<Tab>('new');
    const [name, setName] = useState('');
    const [contact, setContact] = useState('');
    const [result, setResult] = useState<AddChildResult | null>(null);
    const [copied, setCopied] = useState(false);
    const [addedNames, setAddedNames] = useState<string[]>([]);
    const nameInputRef = useRef<HTMLInputElement>(null);

    // Keep the name field ready to type into — on first open and after each "Add another".
    useEffect(() => {
        if (tab === 'new' && !result) nameInputRef.current?.focus();
    }, [tab, result]);

    const invalidate = () => {
        qc.invalidateQueries({ queryKey: ['circleMembers', circleId] });
        qc.invalidateQueries({ queryKey: ['academyStudents'] });
        qc.invalidateQueries({ queryKey: ['coachedChildren'] });
    };

    const mut = useMutation({
        mutationFn: () => guardianService.addChild(circleId, name.trim(), contact.trim() || undefined),
        onSuccess: (r) => { setResult(r); setAddedNames((n) => [...n, r.realName]); invalidate(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not add child' }),
    });

    const addAnother = () => {
        setResult(null);
        setName('');
        setContact('');
    };

    // Existing-kid picker: kids the coach already coaches, not yet in THIS batch.
    const { data: coached = [] } = useQuery({
        queryKey: ['coachedChildren'],
        queryFn: () => guardianService.coachedChildren(),
        enabled: tab === 'existing',
    });
    const candidates = coached.filter((c) => !c.batchIds.includes(circleId));

    const enroll = useMutation({
        mutationFn: (childId: string) => guardianService.enrollExisting(circleId, childId),
        onSuccess: (s) => { addToast({ type: 'success', message: `${s.realName} added to this batch` }); invalidate(); onClose(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not enroll' }),
    });

    const copy = () => {
        if (result) { navigator.clipboard?.writeText(result.code); setCopied(true); setTimeout(() => setCopied(false), 1500); }
    };

    const tabBtn = (t: Tab, label: string) => (
        <button onClick={() => setTab(t)} className="flex-1 py-2 rounded-lg text-xs font-bold"
            style={tab === t
                ? { background: 'var(--accent)', color: '#fff' }
                : { background: 'var(--bg-input)', color: 'var(--text-secondary)' }}>
            {label}
        </button>
    );

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className={`flex items-center gap-2 ${addedNames.length > 0 ? 'mb-1' : 'mb-4'}`}>
                    <Baby size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Add a child</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>
                {addedNames.length > 0 && (
                    <p className="text-xs mb-4" style={{ color: '#22c55e' }}>
                        ✓ Added so far: {addedNames.join(', ')}
                    </p>
                )}

                {!result && (
                    <div className="flex gap-2 mb-4">
                        {tabBtn('new', 'New child')}
                        {tabBtn('existing', 'Existing kid')}
                    </div>
                )}

                {result ? (
                    <>
                        <p className="text-sm mb-2" style={{ color: 'var(--text-primary)' }}>
                            <b>{result.realName}</b> added. Share this code with the parent to link & track:
                        </p>
                        <button onClick={copy} className="w-full flex items-center justify-center gap-2 rounded-xl py-4 mb-3"
                            style={{ background: 'var(--bg-input)', border: '1px dashed var(--border-accent)' }}>
                            <span className="text-2xl font-black tracking-widest" style={{ color: 'var(--accent)' }}>{result.code}</span>
                            {copied ? <Check size={16} style={{ color: '#22c55e' }} /> : <Copy size={16} style={{ color: 'var(--text-muted)' }} />}
                        </button>
                        <div className="flex gap-2">
                            <button onClick={addAnother} className="flex-1 rounded-xl py-3 font-bold text-sm"
                                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}>
                                + Add another
                            </button>
                            <button onClick={onClose} className="flex-1 rounded-xl py-3 font-bold text-sm"
                                style={{ background: 'var(--accent)', color: '#fff' }}>Done</button>
                        </div>
                    </>
                ) : tab === 'new' ? (
                    <>
                        <p className="text-xs mb-3" style={{ color: 'var(--text-muted)' }}>
                            Adds the kid to this batch (no app for them) and gives you a code to share with the parent.
                        </p>
                        <input ref={nameInputRef} value={name} onChange={(e) => setName(e.target.value)} placeholder="Child's name"
                            onKeyDown={(e) => { if (e.key === 'Enter' && name.trim() && !mut.isPending) mut.mutate(); }}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-2"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <input value={contact} onChange={(e) => setContact(e.target.value)} placeholder="Parent phone/email (optional)"
                            onKeyDown={(e) => { if (e.key === 'Enter' && name.trim() && !mut.isPending) mut.mutate(); }}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-4"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <button disabled={!name.trim() || mut.isPending} onClick={() => mut.mutate()}
                            className="w-full rounded-xl py-3 font-bold text-sm disabled:opacity-50"
                            style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                            {mut.isPending ? 'Adding…' : 'Add child'}
                        </button>
                    </>
                ) : (
                    <>
                        <p className="text-xs mb-3" style={{ color: 'var(--text-muted)' }}>
                            A kid you already coach — reuses their profile (no new code, parent stays linked).
                        </p>
                        {candidates.length === 0 ? (
                            <p className="text-sm py-6 text-center" style={{ color: 'var(--text-muted)' }}>
                                No other kids to add. Use “New child”.
                            </p>
                        ) : (
                            <div className="space-y-2 max-h-72 overflow-y-auto">
                                {candidates.map((c) => (
                                    <div key={c.childId} className="flex items-center gap-2 rounded-xl px-3 py-2.5"
                                        style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
                                        <span className="flex-1 text-sm font-semibold" style={{ color: 'var(--text-primary)' }}>
                                            {c.realName || c.alias}
                                        </span>
                                        <button disabled={enroll.isPending} onClick={() => enroll.mutate(c.childId)}
                                            className="px-3 py-1.5 rounded-lg text-xs font-bold flex items-center gap-1 disabled:opacity-50"
                                            style={{ background: 'var(--accent)', color: '#fff' }}>
                                            <UserPlus size={13} /> Add
                                        </button>
                                    </div>
                                ))}
                            </div>
                        )}
                    </>
                )}
            </div>
        </div>
    );
};
