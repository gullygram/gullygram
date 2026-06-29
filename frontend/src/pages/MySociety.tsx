import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate, useParams } from 'react-router-dom';
import {
    MapPin, Users, CalendarClock, ChevronRight, Ticket, Baby, Dumbbell,
    CalendarDays, Plus, Crown, Gift,
} from 'lucide-react';
import { societyService, type ClassCard } from '@/services/societyService';
import { FacilitiesModal } from '@/components/circles/FacilitiesModal';
import { HomeSwitch } from '@/components/HomeSwitch';
import { formatNextSession, fmtTimeIST } from '@/utils/time';
import { useToastStore } from '@/store/toastStore';

const ACCENT = '#2da8ff';

export const MySociety: React.FC = () => {
    const { id = '' } = useParams();
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const [showFacilities, setShowFacilities] = useState(false);

    const [switchOpen, setSwitchOpen] = useState(false);

    const { data: s, isLoading } = useQuery({
        queryKey: ['society', id],
        queryFn: () => societyService.home(id),
        enabled: !!id,
    });
    const { data: mine = [] } = useQuery({
        queryKey: ['mySocieties'],
        queryFn: () => societyService.mine(),
        staleTime: 5 * 60 * 1000,
    });

    if (isLoading || !s) {
        return (
            <div className="min-h-screen pb-24" style={{ background: 'var(--bg-base)' }}>
                <div className="max-w-2xl mx-auto px-4 pt-6 space-y-3">
                    <div className="rounded-3xl animate-pulse" style={{ height: 220, background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }} />
                    {[0, 1].map((i) => <div key={i} className="rounded-2xl animate-pulse" style={{ height: 120, background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }} />)}
                </div>
            </div>
        );
    }

    const ClassRow: React.FC<{ title: string; icon: React.ReactNode; items: ClassCard[]; emptyOp: string; emptyRes: string }> = ({ title, icon, items, emptyOp, emptyRes }) => (
        <section style={{ padding: '20px 0 2px' }}>
            <div className="flex items-center justify-between px-4 mb-3">
                <h2 className="text-base font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}>{icon} {title}</h2>
                <span className="text-xs font-bold" style={{ color: 'var(--text-muted)' }}>{items.length}</span>
            </div>
            {items.length === 0 ? (
                <div className="mx-4 rounded-2xl p-6 text-center text-sm" style={{ background: 'var(--bg-card)', border: '1px dashed var(--border-subtle)', color: 'var(--text-muted)' }}>
                    {s.isOperator ? emptyOp : emptyRes}
                </div>
            ) : (
                <div className="flex gap-3 overflow-x-auto px-4 pb-2" style={{ scrollbarWidth: 'none' }}>
                    {items.map((c) => (
                        <button key={c.circleId} onClick={() => navigate(`/circles/${c.circleId}`)}
                            className="text-left rounded-2xl p-3.5 flex-shrink-0 transition-transform active:scale-[0.98]"
                            style={{ width: 220, background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                            <div className="flex items-center gap-2 mb-2">
                                <div className="w-9 h-9 rounded-xl grid place-items-center font-black text-white text-sm" style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)' }}>{c.name.charAt(0)}</div>
                                <div className="flex-1 min-w-0">
                                    <div className="font-bold text-sm truncate" style={{ color: 'var(--text-primary)' }}>{c.name}</div>
                                    <div className="text-[11px] truncate" style={{ color: 'var(--text-muted)' }}>{c.coach}</div>
                                </div>
                            </div>
                            <div className="flex items-center gap-3 text-[11px] font-semibold" style={{ color: 'var(--text-secondary)' }}>
                                <span className="flex items-center gap-1"><Users size={12} style={{ color: ACCENT }} /> {c.members}</span>
                                {c.nextSession && <span className="flex items-center gap-1"><CalendarClock size={12} style={{ color: ACCENT }} /> {formatNextSession(c.nextSession)}</span>}
                            </div>
                            <div className="mt-2.5 w-full text-center py-2 rounded-lg text-xs font-bold"
                                style={{ background: s.isOperator ? 'var(--bg-input)' : ACCENT, color: s.isOperator ? 'var(--text-secondary)' : '#04111f' }}>
                                {s.isOperator ? 'Manage' : (c.pricePerMonth > 0 ? `Enroll · ₹${c.pricePerMonth}/mo` : 'Enroll · Free')}
                            </div>
                        </button>
                    ))}
                </div>
            )}
        </section>
    );

    return (
        <div className="min-h-screen pb-24" style={{ background: 'var(--bg-base)' }}>
            <div className="max-w-2xl mx-auto">

                {/* HERO */}
                <div className="relative" style={{ minHeight: 230 }}>
                    <div className="absolute inset-0" style={{
                        background: s.bannerUrl
                            ? `linear-gradient(180deg,rgba(5,9,18,.35),rgba(5,9,18,.96)),url(${s.bannerUrl}) center/cover`
                            : 'radial-gradient(120% 90% at 20% 0%, #14233f, #070c16 60%)',
                    }} />
                    <div className="relative px-5 pt-5 pb-5">
                        <div className="mb-4"><HomeSwitch current="society" /></div>
                        <div className="text-[10px] font-extrabold tracking-[0.28em] uppercase mb-2" style={{ color: '#63c2ff' }}>● My Society</div>
                        <div className="relative inline-block">
                            <button onClick={() => mine.length > 1 && setSwitchOpen(o => !o)} className="flex items-center gap-2 text-left">
                                <h1 className="font-black leading-none" style={{ fontSize: 34, color: 'var(--text-primary)', letterSpacing: '-0.01em' }}>{s.name}</h1>
                                {mine.length > 1 && <ChevronRight size={20} style={{ color: '#63c2ff', transform: switchOpen ? 'rotate(90deg)' : 'rotate(90deg)', marginTop: 4 }} />}
                            </button>
                            {switchOpen && mine.length > 1 && (
                                <div className="absolute left-0 mt-2 z-30 rounded-2xl p-1.5 w-64" style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', boxShadow: '0 18px 40px -18px rgba(0,0,0,.8)' }}>
                                    {mine.map((soc) => (
                                        <button key={soc.id} onClick={() => { setSwitchOpen(false); navigate(`/my-society/${soc.id}`); }}
                                            className="w-full text-left px-3 py-2.5 rounded-xl text-sm font-semibold flex items-center gap-2"
                                            style={{ color: 'var(--text-primary)', background: soc.id === id ? 'var(--bg-input)' : 'transparent' }}>
                                            <MapPin size={14} style={{ color: ACCENT }} /> {soc.name}
                                        </button>
                                    ))}
                                </div>
                            )}
                        </div>
                        {s.programName && s.programName !== s.name && (
                            <div className="mt-2 inline-flex items-center gap-1.5 text-[11px] font-semibold px-2.5 py-1 rounded-full" style={{ color: '#cdddf0', background: 'rgba(255,255,255,.06)', border: '1px solid var(--border-subtle)' }}>
                                <Crown size={12} style={{ color: '#f4c95d' }} /> Sports by {s.programName}
                            </div>
                        )}
                        <div className="mt-2 text-sm italic" style={{ color: '#cdddf0' }}>Your neighbourhood. Your sport.</div>
                        <div className="flex gap-2 mt-4">
                            {[
                                { n: s.activePlayers, l: 'Active players' },
                                { n: s.childClasses.length + s.adultClasses.length, l: 'Classes' },
                                { n: s.facilities.length, l: 'Facilities' },
                            ].map((p, i) => (
                                <div key={i} className="flex-1 rounded-2xl px-3 py-2.5" style={{ background: 'rgba(255,255,255,.06)', border: '1px solid var(--border-subtle)', backdropFilter: 'blur(8px)' }}>
                                    <div className="font-black" style={{ fontSize: 22, color: 'var(--text-primary)' }}>{p.n}</div>
                                    <div className="text-[10px] uppercase tracking-wide font-semibold" style={{ color: 'var(--text-muted)' }}>{p.l}</div>
                                </div>
                            ))}
                        </div>
                    </div>
                </div>

                {/* QUICK ACTIONS */}
                <div className="grid grid-cols-4 gap-2.5 px-4 -mt-1 pt-4">
                    {(s.isOperator
                        ? [
                            { ic: <CalendarDays size={18} />, t: 'Today', go: () => navigate('/coach/today') },
                            { ic: <Plus size={18} />, t: 'Add class', go: () => navigate(`/academy/${id}`) },
                            { ic: <MapPin size={18} />, t: 'Facilities', go: () => setShowFacilities(true) },
                            { ic: <Crown size={18} />, t: 'Academy', go: () => navigate(`/academy/${id}`) },
                        ]
                        : [
                            { ic: <Ticket size={18} />, t: 'Book Court', go: () => setShowFacilities(true) },
                            { ic: <Dumbbell size={18} />, t: 'Classes', go: () => document.getElementById('adult-classes')?.scrollIntoView({ behavior: 'smooth' }) },
                            { ic: <Baby size={18} />, t: 'My Kids', go: () => navigate('/my-kids') },
                            { ic: <Gift size={18} />, t: 'Family Plan', go: () => addToast({ type: 'info', message: 'Family membership — coming soon' }) },
                        ]
                    ).map((a, i) => (
                        <button key={i} onClick={a.go}
                            className="flex flex-col items-center gap-2 py-3 rounded-2xl transition-transform active:scale-95"
                            style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                            <div className="w-10 h-10 rounded-xl grid place-items-center" style={{ background: 'linear-gradient(150deg,#0e1626,#0a1422)', border: '1px solid var(--border-accent)', color: ACCENT }}>{a.ic}</div>
                            <span className="text-[10.5px] font-bold" style={{ color: 'var(--text-secondary)' }}>{a.t}</span>
                        </button>
                    ))}
                </div>

                {/* TODAY'S SESSIONS (coach roster entry) */}
                {s.todaySessions.length > 0 && (
                    <section style={{ padding: '22px 0 2px' }}>
                        <div className="flex items-center justify-between px-4 mb-3">
                            <h2 className="text-base font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}><CalendarDays size={17} style={{ color: ACCENT }} /> Today at your society</h2>
                        </div>
                        <div className="px-4 space-y-2.5">
                            {s.todaySessions.map((t) => {
                                const allIn = t.total > 0 && t.present === t.total;
                                return (
                                    <button key={t.huddleId} onClick={() => navigate(`/huddles/${t.huddleId}`)}
                                        className="w-full text-left rounded-2xl p-3.5 flex items-center gap-3 transition-transform active:scale-[0.99]"
                                        style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                        <div className="w-12 h-12 rounded-xl grid place-items-center flex-shrink-0" style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)' }}>
                                            <span className="text-[11px] font-black text-white text-center leading-tight">{fmtTimeIST(t.startTime)}</span>
                                        </div>
                                        <div className="flex-1 min-w-0">
                                            <div className="font-bold text-sm truncate" style={{ color: 'var(--text-primary)' }}>{t.title}</div>
                                            <div className="text-[11px] truncate" style={{ color: 'var(--text-muted)' }}>{t.batchName}</div>
                                        </div>
                                        <div className="flex items-center gap-1 text-xs font-bold px-2.5 py-1 rounded-full"
                                            style={allIn ? { background: 'rgba(52,211,153,.15)', color: '#34d399' } : { background: 'var(--bg-input)', color: 'var(--text-secondary)' }}>
                                            <Users size={12} /> {t.present}/{t.total}
                                        </div>
                                        <ChevronRight size={18} style={{ color: 'var(--text-muted)' }} />
                                    </button>
                                );
                            })}
                        </div>
                    </section>
                )}

                {/* FACILITIES */}
                <section style={{ padding: '22px 0 2px' }}>
                    <div className="flex items-center justify-between px-4 mb-3">
                        <h2 className="text-base font-black flex items-center gap-2" style={{ color: 'var(--text-primary)' }}><MapPin size={17} style={{ color: ACCENT }} /> Book a Facility</h2>
                        <button onClick={() => setShowFacilities(true)} className="text-xs font-bold flex items-center gap-1" style={{ color: 'var(--text-muted)' }}>All <ChevronRight size={13} /></button>
                    </div>
                    {s.facilities.length === 0 ? (
                        <div className="mx-4 rounded-2xl p-6 text-center text-sm" style={{ background: 'var(--bg-card)', border: '1px dashed var(--border-subtle)', color: 'var(--text-muted)' }}>
                            {s.isOperator ? 'No facilities yet — add your courts, pool or turf.' : 'No bookable facilities here yet.'}
                        </div>
                    ) : (
                        <div className="flex gap-3 overflow-x-auto px-4 pb-2" style={{ scrollbarWidth: 'none' }}>
                            {s.facilities.map((f) => (
                                <button key={f.id} onClick={() => setShowFacilities(true)}
                                    className="text-left rounded-2xl p-3.5 flex-shrink-0 transition-transform active:scale-[0.98]"
                                    style={{ width: 190, background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                    <div className="text-[10px] font-extrabold uppercase tracking-wide mb-1" style={{ color: f.availableNow ? '#34d399' : '#f4c95d' }}>
                                        {f.availableNow ? '● Available now' : f.nextSlot ? `Next ${fmtTimeIST(f.nextSlot)}` : 'View slots'}
                                    </div>
                                    <div className="font-black text-base" style={{ color: 'var(--text-primary)' }}>{f.name}</div>
                                    <div className="text-[11px] mb-2.5" style={{ color: 'var(--text-muted)' }}>{f.type || 'Facility'}</div>
                                    <div className="w-full text-center py-2 rounded-lg text-xs font-bold" style={{ background: ACCENT, color: '#04111f' }}>Book</div>
                                </button>
                            ))}
                        </div>
                    )}
                </section>

                {/* CHILD CLASSES */}
                <ClassRow title="Child Classes" icon={<Baby size={17} style={{ color: ACCENT }} />} items={s.childClasses}
                    emptyOp="Add a kids batch — swimming, badminton, karate…" emptyRes="No kids classes yet." />

                {/* ADULT CLASSES */}
                <div id="adult-classes">
                    <ClassRow title="Adult Classes" icon={<Dumbbell size={17} style={{ color: ACCENT }} />} items={s.adultClasses}
                        emptyOp="Add an adults batch — yoga, zumba, fitness…" emptyRes="No adult classes yet." />
                </div>

                {/* FAMILY MEMBERSHIP (poster offer) */}
                <section style={{ padding: '22px 0 6px' }}>
                    <div className="mx-4 rounded-3xl p-[1.4px]" style={{ background: 'linear-gradient(150deg,rgba(244,201,93,.85),rgba(244,201,93,.1) 40%,rgba(45,168,255,.5))' }}>
                        <div className="rounded-3xl p-5" style={{ background: 'radial-gradient(130% 120% at 80% 0%, #182338, #0a1019 60%)' }}>
                            <span className="inline-flex items-center gap-1.5 text-[10px] font-extrabold uppercase tracking-wider px-2.5 py-1.5 rounded-full" style={{ color: '#f4c95d', background: 'rgba(244,201,93,.12)', border: '1px solid rgba(244,201,93,.4)' }}>🎁 Free Family Trial</span>
                            <h2 className="font-black mt-3 leading-none" style={{ fontSize: 26, color: 'var(--text-primary)' }}>One Membership.<br /><span style={{ color: '#f4c95d' }}>Whole family.</span></h2>
                            <p className="text-xs mt-2" style={{ color: '#c7d6e8' }}>Kid picks up to 4 · Mum up to 2 · Dad up to 2 — all inside your society.</p>
                            <div className="flex items-end gap-2.5 mt-4">
                                <span className="font-black" style={{ fontSize: 34, color: '#f4c95d', lineHeight: .9 }}>₹7,999</span>
                                <span className="text-sm line-through mb-1.5" style={{ color: 'var(--text-muted)' }}>₹10,000</span>
                                <span className="text-[10px] font-extrabold mb-2 px-2 py-1 rounded" style={{ color: '#34d399', background: 'rgba(52,211,153,.14)', border: '1px solid rgba(52,211,153,.4)' }}>SAVE ₹2,001</span>
                            </div>
                            <button onClick={() => addToast({ type: 'info', message: 'Family membership — launching soon' })}
                                className="w-full mt-4 py-3 rounded-xl font-black text-sm" style={{ background: 'linear-gradient(135deg,#ffdf8e,#f4c95d)', color: '#2a2104' }}>
                                🎁 Start Free Family Trial
                            </button>
                        </div>
                    </div>
                </section>

                <div className="text-center pt-4 pb-2">
                    <div className="italic text-sm" style={{ color: '#cfe0f2' }}>Your neighbourhood. Your sport.</div>
                    <div className="text-[10px] tracking-[0.22em] uppercase mt-1.5 font-bold" style={{ color: 'var(--text-muted)' }}>Gullygram · Society Sports</div>
                </div>
            </div>

            {showFacilities && <FacilitiesModal circleId={s.homeCircleId} isOperator={s.isOperator} onClose={() => setShowFacilities(false)} />}
        </div>
    );
};
