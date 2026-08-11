import React, { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { X, Landmark, QrCode } from 'lucide-react';
import { academyService } from '@/services/academyService';
import { useToastStore } from '@/store/toastStore';

interface Props {
    academyId: string;
    hasBankAccount?: boolean;
    upiId?: string;
    onClose: () => void;
}

export const PayoutDetailsModal: React.FC<Props> = ({ academyId, hasBankAccount, upiId: currentUpiId, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [upiId, setUpiId] = useState(currentUpiId || '');
    const [bankAccountHolder, setBankAccountHolder] = useState('');
    const [bankAccountNumber, setBankAccountNumber] = useState('');
    const [bankIfsc, setBankIfsc] = useState('');

    const invalidate = () => {
        qc.invalidateQueries({ queryKey: ['academy', academyId] });
    };

    const saveUpi = useMutation({
        mutationFn: () => academyService.updateBankDetails(academyId, { upiId: upiId.trim() }),
        onSuccess: () => { addToast({ type: 'success', message: 'UPI ID saved' }); invalidate(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not save UPI ID' }),
    });

    const saveBank = useMutation({
        mutationFn: () => academyService.updateBankDetails(academyId, {
            bankAccountHolder: bankAccountHolder.trim(),
            bankAccountNumber: bankAccountNumber.trim(),
            bankIfsc: bankIfsc.trim(),
        }),
        onSuccess: () => { addToast({ type: 'success', message: 'Payout bank details saved' }); invalidate(); },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not save bank details' }),
    });

    const canSaveBank = bankAccountHolder.trim().length > 0 && bankAccountNumber.trim().length > 0 && bankIfsc.trim().length > 0;

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5 max-h-[90vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    <Landmark size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Payment settings</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>

                {/* UPI — how parents pay the coach directly */}
                <div className="rounded-xl p-3 mb-3" style={{ background: 'var(--badge-bg)', border: '1px solid var(--border-subtle)' }}>
                    <p className="text-xs font-semibold mb-2 flex items-center gap-1.5" style={{ color: 'var(--text-primary)' }}>
                        <QrCode size={13} /> UPI ID — parents pay you directly by scanning a QR
                    </p>
                    <input value={upiId} onChange={(e) => setUpiId(e.target.value)} placeholder="yourname@okhdfcbank"
                        className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-2"
                        style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    <button disabled={!upiId.trim() || saveUpi.isPending} onClick={() => saveUpi.mutate()}
                        className="w-full rounded-xl py-2.5 font-bold text-sm disabled:opacity-50"
                        style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                        {saveUpi.isPending ? 'Saving…' : 'Save UPI ID'}
                    </button>
                </div>

                {/* Bank — how GullyGram pays out revenue share for Razorpay-collected fees */}
                <div className="rounded-xl p-3" style={{ background: 'var(--badge-bg)', border: '1px solid var(--border-subtle)' }}>
                    <p className="text-xs font-semibold mb-2" style={{ color: 'var(--text-primary)' }}>
                        Bank payout details
                    </p>
                    <p className="text-xs mb-2" style={{ color: 'var(--text-muted)' }}>
                        {hasBankAccount
                            ? 'On file — update below if your bank details changed. We pay out 70% of Razorpay-collected fees here monthly.'
                            : 'Only needed if you use in-app card/UPI checkout (Razorpay) instead of your own QR — we pay out 70% of collected fees here monthly.'}
                    </p>
                    <div className="space-y-2 mb-2">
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
                    <button disabled={!canSaveBank || saveBank.isPending} onClick={() => saveBank.mutate()}
                        className="w-full rounded-xl py-2.5 font-bold text-sm disabled:opacity-50"
                        style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}>
                        {saveBank.isPending ? 'Saving…' : 'Save bank details'}
                    </button>
                </div>
            </div>
        </div>
    );
};
