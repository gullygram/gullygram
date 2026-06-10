import React, { useMemo, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { MapContainer, TileLayer, Polyline, Marker, useMapEvents } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import { X, Route as RouteIcon, Plus, Undo2, MapPin, ArrowLeft, ChevronRight } from 'lucide-react';
import { routeService } from '@/services/routeService';
import type { Route } from '@/types/route';
import { RouteMap, InvalidateSize } from './RouteMap';
import { useToastStore } from '@/store/toastStore';

const haversineKm = (a: number[], b: number[]) => {
    const R = 6371, dLat = (b[0] - a[0]) * Math.PI / 180, dLon = (b[1] - a[1]) * Math.PI / 180;
    const x = Math.sin(dLat / 2) ** 2 + Math.cos(a[0] * Math.PI / 180) * Math.cos(b[0] * Math.PI / 180) * Math.sin(dLon / 2) ** 2;
    return R * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
};
const pathKm = (pts: number[][]) => pts.reduce((s, p, i) => (i ? s + haversineKm(pts[i - 1], p) : 0), 0);

const ClickCapture: React.FC<{ onAdd: (p: number[]) => void }> = ({ onAdd }) => {
    useMapEvents({ click: (e) => onAdd([e.latlng.lat, e.latlng.lng]) });
    return null;
};

interface Props { circleId: string; lat: number; lon: number; onClose: () => void; }

export const RoutesModal: React.FC<Props> = ({ circleId, lat, lon, onClose }) => {
    const qc = useQueryClient();
    const { addToast } = useToastStore();
    const [creating, setCreating] = useState(false);
    const [viewing, setViewing] = useState<Route | null>(null);
    const [name, setName] = useState('');
    const [points, setPoints] = useState<number[][]>([]);
    const [manualKm, setManualKm] = useState('');

    const { data: routes = [] } = useQuery({
        queryKey: ['routes', circleId],
        queryFn: () => routeService.list(circleId),
    });

    const computedKm = useMemo(() => (points.length >= 2 ? pathKm(points) : 0), [points]);
    const effectiveKm = manualKm ? Number(manualKm) : computedKm;

    const createMut = useMutation({
        mutationFn: () => routeService.create(circleId, {
            name: name.trim(),
            path: points.length >= 2 ? points : null,
            distanceKm: manualKm ? Number(manualKm) : null,
        }),
        onSuccess: () => {
            addToast({ type: 'success', message: 'Route saved' });
            qc.invalidateQueries({ queryKey: ['routes', circleId] });
            setCreating(false); setName(''); setPoints([]); setManualKm('');
        },
        onError: (e: any) => addToast({ type: 'error', message: e.message || 'Could not save route' }),
    });

    const canSave = name.trim() && (points.length >= 2 || Number(manualKm) > 0);

    return (
        <div className="fixed inset-0 z-[120] flex items-end sm:items-center justify-center p-4"
            style={{ background: 'rgba(0,0,0,0.6)' }} onClick={onClose}>
            <div className="w-full max-w-md rounded-2xl p-5 max-h-[92vh] overflow-y-auto" onClick={(e) => e.stopPropagation()}
                style={{ background: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}>
                <div className="flex items-center gap-2 mb-4">
                    {viewing && <button onClick={() => setViewing(null)}><ArrowLeft size={18} style={{ color: 'var(--text-secondary)' }} /></button>}
                    <RouteIcon size={18} style={{ color: 'var(--accent)' }} />
                    <h3 className="font-black flex-1" style={{ color: 'var(--text-primary)' }}>
                        {viewing ? viewing.name : 'Saved routes'}
                    </h3>
                    <button onClick={onClose}><X size={20} style={{ color: 'var(--text-muted)' }} /></button>
                </div>

                {/* View a saved route on the map with "you are here" */}
                {viewing && (
                    <>
                        <div className="flex items-center gap-2 mb-2 text-sm">
                            <MapPin size={15} style={{ color: 'var(--accent)' }} />
                            <span className="font-semibold" style={{ color: 'var(--text-primary)' }}>{viewing.distanceKm} km</span>
                            <span style={{ color: 'var(--text-muted)' }}>· auto-credited to attendees on completion</span>
                        </div>
                        {viewing.path && viewing.path.length >= 2 ? (
                            <RouteMap path={viewing.path} height={300} />
                        ) : (
                            <p className="text-xs py-6 text-center" style={{ color: 'var(--text-muted)' }}>
                                This route has a distance but no drawn path to show on the map.
                            </p>
                        )}
                    </>
                )}

                {!creating && !viewing && (
                    <>
                        <div className="space-y-2 mb-3">
                            {routes.length === 0 && <p className="text-xs" style={{ color: 'var(--text-muted)' }}>No routes yet. Create one to attach to sessions.</p>}
                            {routes.map((r) => (
                                <button key={r.id} onClick={() => setViewing(r)}
                                    className="w-full flex items-center gap-2 rounded-xl p-3 text-left"
                                    style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)' }}>
                                    <MapPin size={15} style={{ color: 'var(--accent)' }} />
                                    <span className="flex-1 font-semibold text-sm" style={{ color: 'var(--text-primary)' }}>{r.name}</span>
                                    <span className="text-sm font-bold" style={{ color: 'var(--accent)' }}>{r.distanceKm} km</span>
                                    <ChevronRight size={15} style={{ color: 'var(--text-muted)' }} />
                                </button>
                            ))}
                        </div>
                        <button onClick={() => setCreating(true)}
                            className="w-full flex items-center justify-center gap-2 py-3 rounded-xl font-bold text-sm"
                            style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                            <Plus size={16} /> New route
                        </button>
                    </>
                )}

                {creating && (
                    <>
                        <div className="mb-2">
                            <input value={name} onChange={(e) => setName(e.target.value)} placeholder="Route name (e.g. Lakeside Loop)"
                                className="w-full rounded-xl px-3 py-2.5 text-sm outline-none mb-2"
                                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                            <p className="text-xs mb-2" style={{ color: 'var(--text-muted)' }}>Tap the map to trace your route — distance is computed automatically.</p>
                            <div style={{ height: 260, borderRadius: 12, overflow: 'hidden' }}>
                                <MapContainer center={[lat || 12.97, lon || 77.59]} zoom={14} style={{ height: '100%', width: '100%' }}>
                                    <TileLayer url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
                                    <InvalidateSize />
                                    <ClickCapture onAdd={(p) => setPoints((prev) => [...prev, p])} />
                                    {points.length > 0 && <Marker position={points[0] as any} />}
                                    {points.length >= 2 && <Polyline positions={points as any} pathOptions={{ color: '#8b5cf6', weight: 4 }} />}
                                </MapContainer>
                            </div>
                        </div>

                        <div className="flex items-center gap-2 mb-3 text-sm">
                            <span style={{ color: 'var(--text-secondary)' }}>Distance:</span>
                            <span className="font-bold" style={{ color: 'var(--accent)' }}>{effectiveKm ? effectiveKm.toFixed(2) : '0'} km</span>
                            <button onClick={() => setPoints((p) => p.slice(0, -1))} disabled={!points.length}
                                className="ml-auto flex items-center gap-1 text-xs font-semibold disabled:opacity-40" style={{ color: 'var(--text-muted)' }}>
                                <Undo2 size={13} /> Undo point
                            </button>
                        </div>

                        <div className="mb-3">
                            <label className="block text-xs font-semibold mb-1.5" style={{ color: 'var(--input-label)' }}>Or set distance manually (km)</label>
                            <input type="number" value={manualKm} onChange={(e) => setManualKm(e.target.value)} placeholder="e.g. 5"
                                className="w-full rounded-xl px-3 py-2.5 text-sm outline-none"
                                style={{ background: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }} />
                        </div>

                        <div className="flex gap-2">
                            <button onClick={() => { setCreating(false); setPoints([]); setName(''); setManualKm(''); }}
                                className="flex-1 py-3 rounded-xl font-bold text-sm"
                                style={{ background: 'var(--bg-card)', border: '1px solid var(--border-subtle)', color: 'var(--text-secondary)' }}>
                                Cancel
                            </button>
                            <button disabled={!canSave || createMut.isPending} onClick={() => createMut.mutate()}
                                className="flex-1 py-3 rounded-xl font-bold text-sm disabled:opacity-50"
                                style={{ background: 'linear-gradient(135deg,#8b5cf6,#6d28d9)', color: '#fff' }}>
                                {createMut.isPending ? 'Saving…' : 'Save route'}
                            </button>
                        </div>
                    </>
                )}
            </div>
        </div>
    );
};
