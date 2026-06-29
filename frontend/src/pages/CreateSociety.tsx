import React, { useEffect, useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, MapPin, Check, Users, CalendarDays, Building2 } from 'lucide-react';
import { societyService } from '@/services/societyService';
import { useToastStore } from '@/store/toastStore';

const ACCENT = '#2da8ff';
const SPORTS: { label: string; emoji: string }[] = [
    { label: 'Multi-sport', emoji: '🏆' },
    { label: 'Swimming', emoji: '🏊' },
    { label: 'Badminton', emoji: '🏸' },
    { label: 'Football', emoji: '⚽' },
    { label: 'Cricket', emoji: '🏏' },
    { label: 'Tennis', emoji: '🎾' },
    { label: 'Skating', emoji: '🛼' },
    { label: 'Fitness', emoji: '🧘' },
];

export const CreateSociety: React.FC = () => {
    const navigate = useNavigate();
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [name, setName] = useState('');
    const [category, setCategory] = useState('Multi-sport');
    const [coords, setCoords] = useState<{ lat?: number; lon?: number }>({});
    const [locating, setLocating] = useState(true);

    useEffect(() => {
        if (!navigator.geolocation) { setLocating(false); return; }
        navigator.geolocation.getCurrentPosition(
            (p) => { setCoords({ lat: p.coords.latitude, lon: p.coords.longitude }); setLocating(false); },
            () => setLocating(false),
            { timeout: 6000 },
        );
    }, []);

    const mut = useMutation({
        mutationFn: () => societyService.create({ name: name.trim(), category, lat: coords.lat, lon: coords.lon }),
        onSuccess: (s) => {
            addToast({ type: 'success', message: `${s.name} is ready 🎉` });
            qc.invalidateQueries({ queryKey: ['mySocieties'] });
            navigate(`/my-society/${s.id}`);
        },
        onError: (e: any) => addToast({ type: 'error', message: e?.response?.data?.message || e.message || 'Could not create society' }),
    });

    const ready = !!name.trim();
    const sport = SPORTS.find((s) => s.label === category)!;

    return (
        <div className="cs-root min-h-screen pb-10" style={{ background: 'var(--bg-base)' }}>
            <style>{`
                .cs-rise { opacity: 0; transform: translateY(14px); animation: csRise .55s cubic-bezier(.2,.8,.2,1) forwards; }
                @keyframes csRise { to { opacity: 1; transform: none; } }
                .cs-input:focus { border-color: ${ACCENT}; box-shadow: 0 0 0 3px rgba(45,168,255,.18); }
                .cs-chip:focus-visible, .cs-cta:focus-visible, .cs-back:focus-visible { outline: 2px solid ${ACCENT}; outline-offset: 2px; }
                @media (prefers-reduced-motion: reduce) { .cs-rise { animation: none; opacity: 1; transform: none; } }
            `}</style>

            <div className="max-w-md mx-auto px-5 pt-6">
                <div className="flex items-center gap-3 mb-6">
                    <button className="cs-back" onClick={() => navigate(-1)} aria-label="Go back">
                        <ArrowLeft size={22} style={{ color: 'var(--text-secondary)' }} />
                    </button>
                    <div>
                        <div className="text-[10px] font-extrabold tracking-[0.24em] uppercase" style={{ color: '#63c2ff' }}>New society</div>
                        <h1 className="text-xl font-black leading-tight" style={{ color: 'var(--text-primary)' }}>Found your sports community</h1>
                    </div>
                </div>

                {/* SIGNATURE: live preview of the society home you're creating */}
                <div className="cs-rise relative rounded-3xl overflow-hidden mb-7" style={{ animationDelay: '.02s', border: '1px solid var(--border-subtle)' }}>
                    <div className="absolute inset-0" style={{ background: 'radial-gradient(130% 110% at 18% 0%, #16294a 0%, #0a1322 55%, #060b14 100%)' }} />
                    <div aria-hidden className="absolute -right-6 -top-6 text-[120px] leading-none opacity-[0.12] select-none">{sport.emoji}</div>
                    <div className="relative px-5 pt-5 pb-6">
                        <div className="text-[10px] font-extrabold tracking-[0.26em] uppercase mb-2" style={{ color: '#63c2ff' }}>● My Society</div>
                        <div className="font-black leading-none transition-colors" style={{ fontSize: 30, color: name.trim() ? 'var(--text-primary)' : 'rgba(234,242,251,.32)', letterSpacing: '-0.02em' }}>
                            {name.trim() || 'Your society name'}
                        </div>
                        <div className="mt-2.5 inline-flex items-center gap-1.5 text-[11px] font-bold px-2.5 py-1 rounded-full"
                            style={{ color: '#cdddf0', background: 'rgba(255,255,255,.06)', border: '1px solid var(--border-subtle)' }}>
                            {sport.emoji} {category}
                        </div>
                        <div className="flex gap-2 mt-4">
                            {[{ ic: <Users size={13} />, t: 'Residents' }, { ic: <MapPin size={13} />, t: 'Courts' }, { ic: <CalendarDays size={13} />, t: 'Classes' }].map((p, i) => (
                                <div key={i} className="flex-1 flex items-center gap-1.5 rounded-xl px-2.5 py-2 text-[11px] font-semibold"
                                    style={{ background: 'rgba(255,255,255,.05)', border: '1px solid var(--border-subtle)', color: 'var(--text-muted)' }}>
                                    <span style={{ color: ACCENT }}>{p.ic}</span> {p.t}
                                </div>
                            ))}
                        </div>
                    </div>
                </div>

                {/* Society name */}
                <div className="cs-rise mb-6" style={{ animationDelay: '.08s' }}>
                    <label htmlFor="cs-name" className="block text-xs font-bold mb-2" style={{ color: 'var(--input-label)' }}>Society name</label>
                    <div className="relative">
                        <Building2 size={18} className="absolute left-3.5 top-1/2 -translate-y-1/2" style={{ color: name.trim() ? ACCENT : 'var(--text-muted)' }} />
                        <input id="cs-name" value={name} onChange={(e) => setName(e.target.value)} autoFocus
                            placeholder="e.g. Green Valley Residency"
                            className="cs-input w-full rounded-2xl pl-11 pr-3.5 py-3.5 text-base font-semibold outline-none transition-all"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                </div>

                {/* Sport focus */}
                <div className="cs-rise mb-6" style={{ animationDelay: '.14s' }}>
                    <label className="block text-xs font-bold mb-2.5" style={{ color: 'var(--input-label)' }}>What will you run here?</label>
                    <div className="flex flex-wrap gap-2">
                        {SPORTS.map((s) => {
                            const on = category === s.label;
                            return (
                                <button key={s.label} className="cs-chip px-3 py-2 rounded-full text-xs font-bold flex items-center gap-1.5 transition-all"
                                    onClick={() => setCategory(s.label)} aria-pressed={on}
                                    style={on
                                        ? { background: ACCENT, color: '#04111f', boxShadow: '0 6px 16px -8px rgba(45,168,255,.7)' }
                                        : { background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                                    <span style={{ opacity: on ? 1 : .7 }}>{s.emoji}</span> {s.label}
                                </button>
                            );
                        })}
                    </div>
                    <p className="text-[11px] mt-2" style={{ color: 'var(--text-muted)' }}>Pick the main one — you can add every sport later.</p>
                </div>

                {/* Location */}
                <div className="cs-rise flex items-center gap-2 rounded-xl px-3.5 py-3 mb-6 text-xs font-semibold" style={{ animationDelay: '.2s', background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                    <MapPin size={15} style={{ color: ACCENT }} />
                    {locating ? 'Pinning your location…' : coords.lat
                        ? <span className="flex items-center gap-1.5">Location pinned <Check size={14} style={{ color: '#22c55e' }} /></span>
                        : 'Location skipped — you can set it later'}
                </div>

                {/* CTA */}
                <div className="cs-rise" style={{ animationDelay: '.24s' }}>
                    <button className="cs-cta w-full rounded-2xl py-4 font-black text-base transition-all active:scale-[0.99] disabled:cursor-not-allowed"
                        disabled={!ready || mut.isPending} onClick={() => mut.mutate()}
                        style={ready
                            ? { background: `linear-gradient(135deg,#63c2ff,${ACCENT})`, color: '#04111f', boxShadow: '0 10px 28px -10px rgba(45,168,255,.8)' }
                            : { background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-muted)' }}>
                        {mut.isPending ? 'Creating…' : ready ? `Create ${name.trim()}` : 'Enter a society name'}
                    </button>
                    <p className="text-[11px] text-center mt-2.5" style={{ color: 'var(--text-muted)' }}>
                        You'll be the admin · next, add courts, coaches & classes
                    </p>
                </div>
            </div>
        </div>
    );
};
