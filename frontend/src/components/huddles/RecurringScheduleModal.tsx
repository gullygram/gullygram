import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { X, Repeat, CalendarClock } from 'lucide-react';
import { huddleService } from '@/services/huddleService';
import { routeService } from '@/services/routeService';
import { facilityService } from '@/services/facilityService';
import { useToastStore } from '@/store/toastStore';

const DAYS = ['M', 'T', 'W', 'T', 'F', 'S', 'S']; // Mon..Sun
const todayISO = () => new Date().toISOString().slice(0, 10);
const monthEndISO = () => {
    const d = new Date();
    return new Date(d.getFullYear(), d.getMonth() + 1, 0).toISOString().slice(0, 10);
};
const addDaysISO = (n: number) => {
    const d = new Date();
    d.setDate(d.getDate() + n);
    return d.toISOString().slice(0, 10);
};

interface Props {
    circleId: string;
    circleName: string;
    lat: number;
    lon: number;
    onClose: () => void;
}

export const RecurringScheduleModal: React.FC<Props> = ({ circleId, circleName, lat, lon, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();

    const [title, setTitle] = useState('Group Run');
    const [days, setDays] = useState<boolean[]>([true, false, true, false, true, false, false]); // MWF
    const [time, setTime] = useState('06:00');
    const [duration, setDuration] = useState('60');
    const [startDate, setStartDate] = useState(todayISO());
    const [endDate, setEndDate] = useState(monthEndISO());
    const maxParticipants = '30';
    const [routeId, setRouteId] = useState('');
    const [facilityId, setFacilityId] = useState('');

    const { data: routes = [] } = useQuery({
        queryKey: ['routes', circleId],
        queryFn: () => routeService.list(circleId),
    });
    const { data: facilities = [] } = useQuery({
        queryKey: ['facilities', circleId],
        queryFn: () => facilityService.list(circleId),
    });

    const bitmask = days.map((d) => (d ? '1' : '0')).join('');

    // estimate how many sessions this generates over the date range
    const estimate = useMemo(() => {
        const start = new Date(startDate);
        const end = new Date(endDate);
        if (isNaN(+start) || isNaN(+end) || end < start) return 0;
        let count = 0;
        for (const d = new Date(start); d <= end; d.setDate(d.getDate() + 1)) {
            const idx = (d.getDay() + 6) % 7; // JS Sun=0 → Mon=0 index
            if (days[idx]) count++;
        }
        return count;
    }, [days, startDate, endDate]);

    const mutation = useMutation({
        mutationFn: () => huddleService.createSeries({
            circleId, title: title.trim(), lat, lon, locationName: circleName,
            startTimeLocal: time, durationMinutes: Number(duration) || 60,
            daysOfWeek: bitmask, startDate, endDate,
            maxParticipants: Number(maxParticipants) || 30, genderFilter: 'EVERYONE',
            routeId: routeId || undefined,
            facilityId: facilityId || undefined,
        }),
        onSuccess: (r) => {
            addToast({ type: 'success', message: `Scheduled — ${r.generatedSessions} session(s) created, more roll out automatically` });
            qc.invalidateQueries({ queryKey: ['circleHuddles', circleId] });
            onClose();
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not schedule' }),
    });

    const noDays = !days.some(Boolean);
    const preset = (label: string, set: () => void) => (
        <button onClick={set} className="text-[11px] font-semibold px-2.5 py-1 rounded-full"
            style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
            {label}
        </button>
    );

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-md rounded-2xl p-5 max-h-[90vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-1">
                    <Repeat size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>Auto-schedule sessions</h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>
                <p className="text-xs mb-4" style={{ color: 'var(--text-muted)' }}>
                    Set it once — sessions are created automatically on a rolling basis. No re-scheduling.
                </p>

                <div className="mb-3">
                    <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Session title</label>
                    <input value={title} onChange={(e) => setTitle(e.target.value)}
                        className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                        style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                </div>

                <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Repeats on</label>
                <div className="flex gap-1.5 mb-2">
                    {DAYS.map((d, i) => (
                        <button key={i} onClick={() => setDays(days.map((v, idx) => (idx === i ? !v : v)))}
                            className="w-9 h-9 rounded-xl text-sm font-bold"
                            style={days[i]
                                ? { background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }
                                : { background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                            {d}
                        </button>
                    ))}
                </div>
                <div className="flex gap-1.5 mb-4">
                    {preset('Mon/Wed/Fri', () => setDays([true, false, true, false, true, false, false]))}
                    {preset('Tue/Thu', () => setDays([false, true, false, true, false, false, false]))}
                    {preset('Sundays', () => setDays([false, false, false, false, false, false, true]))}
                    {preset('Daily', () => setDays([true, true, true, true, true, true, true]))}
                </div>

                <div className="grid grid-cols-2 gap-2.5 mb-3">
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Time</label>
                        <input type="time" value={time} onChange={(e) => setTime(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Duration (min)</label>
                        <input type="number" value={duration} onChange={(e) => setDuration(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>From</label>
                        <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                    <div>
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Until</label>
                        <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                    </div>
                </div>
                <div className="flex gap-1.5 mb-4">
                    {preset('This month', () => { setStartDate(todayISO()); setEndDate(monthEndISO()); })}
                    {preset('Next 2 weeks', () => { setStartDate(todayISO()); setEndDate(addDaysISO(14)); })}
                    {preset('3 months', () => { setStartDate(todayISO()); setEndDate(addDaysISO(90)); })}
                </div>

                {routes.length > 0 && (
                    <div className="mb-4">
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>
                            Route <span style={{ color: 'var(--text-muted)' }}>· auto-credits distance to attendees</span>
                        </label>
                        <select value={routeId} onChange={(e) => setRouteId(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}>
                            <option value="">No route (members self-log)</option>
                            {routes.map((r) => <option key={r.id} value={r.id}>{r.name} · {r.distanceKm} km</option>)}
                        </select>
                    </div>
                )}

                {facilities.length > 0 && (
                    <div className="mb-4">
                        <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>
                            Facility <span style={{ color: 'var(--text-muted)' }}>· reserves the court for each session</span>
                        </label>
                        <select value={facilityId} onChange={(e) => setFacilityId(e.target.value)}
                            className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                            style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}>
                            <option value="">No facility</option>
                            {facilities.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                        </select>
                    </div>
                )}

                <div className="flex items-center gap-2 rounded-xl px-3 py-2.5 mb-4 text-xs"
                    style={{ background: 'rgba(34,197,94,0.08)', border: '1px solid rgba(34,197,94,0.22)', color: '#86efac' }}>
                    <CalendarClock size={15} />
                    Generates <b>~{estimate}</b> session{estimate === 1 ? '' : 's'} · reminders auto-sent before each
                </div>

                <button disabled={noDays || !title || mutation.isPending} onClick={() => mutation.mutate()}
                    className="w-full rounded-xl py-3.5 font-bold text-sm disabled:opacity-50"
                    style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                    {mutation.isPending ? 'Scheduling…' : 'Create recurring schedule'}
                </button>
            </div>
        </div>
    );
};
