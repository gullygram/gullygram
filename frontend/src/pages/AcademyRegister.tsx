import React, { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Building2, MapPin } from 'lucide-react';
import { academyService } from '@/services/academyService';
import type { CreateAcademyRequest } from '@/types/academy';
import { useToastStore } from '@/store/toastStore';

export const AcademyRegister: React.FC = () => {
    const navigate = useNavigate();
    const { addToast } = useToastStore();

    const [form, setForm] = useState<CreateAcademyRequest>({
        name: '',
        description: '',
        category: 'Swimming',
        defaultWhatsappNumber: '',
        bankAccountHolder: '',
        bankAccountNumber: '',
        bankIfsc: '',
    });
    const [located, setLocated] = useState(false);

    React.useEffect(() => {
        if (navigator.geolocation) {
            navigator.geolocation.getCurrentPosition(
                (pos) => {
                    setForm((f) => ({ ...f, lat: pos.coords.latitude, lon: pos.coords.longitude }));
                    setLocated(true);
                },
                () => setLocated(false)
            );
        }
    }, []);

    const mutation = useMutation({
        mutationFn: (data: CreateAcademyRequest) => academyService.create(data),
        onSuccess: (academy) => {
            addToast({ type: 'success', message: 'Academy created — you\'re live!' });
            navigate(`/academy/${academy.id}`);
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Failed to create academy' }),
    });

    const field = (label: string, key: keyof CreateAcademyRequest, placeholder = '', optional = false) => (
        <div className="mb-4">
            <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>
                {label} {optional && <span style={{ color: 'var(--text-muted)' }}>· optional</span>}
            </label>
            <input
                value={(form[key] as string) || ''}
                placeholder={placeholder}
                onChange={(e) => setForm({ ...form, [key]: e.target.value })}
                className="w-full rounded-xl px-3 py-3 text-sm outline-none"
                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
            />
        </div>
    );

    return (
        <div className="min-h-screen pb-24" style={{ backgroundColor: 'var(--bg-base)' }}>
            <div className="max-w-xl mx-auto px-4 pt-6">
                <div className="flex items-center gap-3 mb-5">
                    <button onClick={() => navigate(-1)} aria-label="Back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <h1 className="text-xl font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>
                        <Building2 size={20} style={{ color: 'var(--accent)' }} /> Register academy
                    </h1>
                </div>

                <p className="text-sm mb-5" style={{ color: 'var(--text-muted)' }}>
                    Bank details are optional — add them later when you create your first paid batch.
                </p>

                {field('Academy name', 'name', 'AquaForce Swim Academy')}
                {field('Short description', 'description', 'Learn-to-swim & competitive coaching', true)}
                {field('Category', 'category', 'Swimming')}

                <div
                    className="flex items-center gap-2 rounded-xl px-3 py-3 mb-4 text-sm"
                    style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}
                >
                    <MapPin size={16} style={{ color: 'var(--green, #22c55e)' }} />
                    {located ? 'Location auto-detected' : 'Detecting location…'}
                </div>

                {field('Your WhatsApp number', 'defaultWhatsappNumber', '+91…', true)}
                {field('Bank account holder', 'bankAccountHolder', '', true)}
                {field('Bank account number', 'bankAccountNumber', '', true)}
                {field('IFSC', 'bankIfsc', '', true)}

                <button
                    disabled={!form.name || mutation.isPending}
                    onClick={() => mutation.mutate(form)}
                    className="w-full rounded-xl py-4 font-bold text-base disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}
                >
                    {mutation.isPending ? 'Creating…' : 'Create academy →'}
                </button>
            </div>
        </div>
    );
};
