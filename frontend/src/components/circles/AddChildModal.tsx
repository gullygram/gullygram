import React, { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { X, Baby, Copy, Check } from 'lucide-react';
import { guardianService, type AddChildResult } from '@/services/guardianService';
import { useToastStore } from '@/store/toastStore';

export const AddChildModal: React.FC<{ circleId: string; onClose: () => void }> = ({ circleId, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [name, setName] = useState('');
    const [contact, setContact] = useState('');
    const [result, setResult] = useState<AddChildResult | null>(null);
    const [copied, setCopied] = useState(false);

    const mut = useMutation({
        mutationFn: () => guardianService.addChild(circleId, name.trim(), contact.trim() || undefined),
        onSuccess: (r) => {
            setResult(r);
            qc.invalidateQueries({ queryKey: ['circleMembers', circleId] });
            qc.invalidateQueries({ queryKey: ['academyStudents'] });
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not add child' }),
    });

    const copy = () => {
        if (result) { navigator.clipboard?.writeText(result.code); setCopied(true); setTimeout(() => setCopied(false), 1500); }
    };

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    <Baby size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Add a child</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>

                {!result ? (
                    <>
                        <p className="text-xs mb-3" style={{ color: 'var(--text-muted)' }}>
                            Adds the kid to this batch (no app for them) and gives you a code to share with the parent.
                        </p>
                        <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Child's name"
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-2"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        <input value={contact} onChange={(e) => setContact(e.target.value)} placeholder="Parent phone/email (optional)"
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
                        <p className="text-sm mb-2" style={{ color: 'var(--text-primary)' }}>
                            <b>{result.realName}</b> added. Share this code with the parent to link & track:
                        </p>
                        <button onClick={copy} className="w-full flex items-center justify-center gap-2 rounded-xl py-4 mb-3"
                            style={{ background: 'var(--bg-input)', border: '1px dashed var(--border-accent)' }}>
                            <span className="text-2xl font-black tracking-widest" style={{ color: 'var(--accent)' }}>{result.code}</span>
                            {copied ? <Check size={16} style={{ color: '#22c55e' }} /> : <Copy size={16} style={{ color: 'var(--text-muted)' }} />}
                        </button>
                        <button onClick={onClose} className="w-full rounded-xl py-3 font-bold text-sm"
                            style={{ background: 'var(--accent)', color: '#fff' }}>Done</button>
                    </>
                )}
            </div>
        </div>
    );
};
