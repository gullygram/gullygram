import React, { useEffect, useRef } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import QRCode from 'qrcode';
import { X, QrCode, Check } from 'lucide-react';
import { circleService } from '@/services/circleService';
import { useToastStore } from '@/store/toastStore';

interface Props {
    circleId: string;
    batchName: string;
    kidName: string;
    kidUserId: string;
    amount: number;
    upiId: string;
    payeeName: string;
    onClose: () => void;
}

export const CollectPaymentModal: React.FC<Props> = ({ circleId, batchName, kidName, kidUserId, amount, upiId, payeeName, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const canvasRef = useRef<HTMLCanvasElement>(null);

    const note = `${batchName} - ${kidName}`;
    const upiUrl = `upi://pay?pa=${encodeURIComponent(upiId)}&pn=${encodeURIComponent(payeeName)}&am=${amount}&cu=INR&tn=${encodeURIComponent(note)}`;

    useEffect(() => {
        if (canvasRef.current) {
            QRCode.toCanvas(canvasRef.current, upiUrl, { width: 220, margin: 1, color: { dark: '#111111', light: '#ffffff' } });
        }
    }, [upiUrl]);

    const markPaid = useMutation({
        mutationFn: () => circleService.markPaid(circleId, kidUserId),
        onSuccess: () => {
            addToast({ type: 'success', message: `${kidName}'s subscription is now active` });
            qc.invalidateQueries({ queryKey: ['circleMembers', circleId] });
            qc.invalidateQueries({ queryKey: ['academyStudents'] });
            onClose();
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not confirm payment' }),
    });

    return (
        <div className="fixed inset-0 z-[130] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-sm rounded-2xl p-5" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-1">
                    <QrCode size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Collect payment</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>
                <p className="text-xs mb-4" style={{ color: 'var(--text-muted)' }}>
                    {kidName} · {batchName} · ₹{amount}/mo
                </p>

                <div className="flex justify-center mb-4">
                    <div className="p-2 rounded-xl" style={{ background: '#fff' }}>
                        <canvas ref={canvasRef} style={{ display: 'block', borderRadius: 8 }} />
                    </div>
                </div>
                <p className="text-xs text-center mb-4" style={{ color: 'var(--text-muted)' }}>
                    Have the parent scan this with GPay, PhonePe or any UPI app to pay <b>₹{amount}</b> to <b>{upiId}</b>.
                </p>

                <button disabled={markPaid.isPending} onClick={() => markPaid.mutate()}
                    className="w-full flex items-center justify-center gap-2 rounded-xl py-3 font-bold text-sm disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#22c55e,#16a34a)', color: '#fff' }}>
                    <Check size={16} /> {markPaid.isPending ? 'Confirming…' : "I've received the payment"}
                </button>
                <p className="text-[10px] text-center mt-2" style={{ color: 'var(--text-muted)' }}>
                    Only tap this after you've confirmed the money actually landed in your account.
                </p>
            </div>
        </div>
    );
};
