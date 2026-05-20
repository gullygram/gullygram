import React, { useState, useRef, useEffect } from 'react';
import { createPortal } from 'react-dom';
import { X, MapPin, Clock, Zap, Loader2, Search, IndianRupee, Camera } from 'lucide-react';
import { huddleService, Huddle } from '@/services/huddleService';
import { geocodingService } from '@/services/geocodingService';
import { api } from '@/services/api';
import { useMutation, useQueryClient } from '@tanstack/react-query';

interface EditHuddleModalProps {
    isOpen: boolean;
    onClose: () => void;
    huddle: Huddle;
    isCircleOwner?: boolean;
}

export const EditHuddleModal: React.FC<EditHuddleModalProps> = ({ isOpen, onClose, huddle, isCircleOwner = false }) => {
    const queryClient = useQueryClient();

    const getLocalDatetimePattern = (d: Date | string) => {
        const date = new Date(d);
        const offset = date.getTimezoneOffset() * 60000;
        return new Date(date.getTime() - offset).toISOString().slice(0, 16);
    };

    const [title, setTitle] = useState(huddle.title);
    const [entryFee, setEntryFee] = useState<string>((huddle.entryFee ?? 0).toString());
    const [customLocationName, setCustomLocationName] = useState(huddle.locationName || '');
    const [editLat, setEditLat] = useState(huddle.lat);
    const [editLon, setEditLon] = useState(huddle.lon);
    const [startTimeState, setStartTimeState] = useState<string>(getLocalDatetimePattern(huddle.startTime));
    const [endTimeState, setEndTimeState] = useState<string>(getLocalDatetimePattern(huddle.endTime));

    const [locationSuggestions, setLocationSuggestions] = useState<{ label: string; sublabel: string; lat: number; lon: number }[]>([]);
    const [isSearchingLocation, setIsSearchingLocation] = useState(false);
    const [showSuggestions, setShowSuggestions] = useState(false);
    const locationSearchTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
    const suggestionBoxRef = useRef<HTMLDivElement>(null);

    const [photoPreview, setPhotoPreview] = useState<string | null>(huddle.photoUrl || null);
    const [photoUrl, setPhotoUrl] = useState<string | null>(huddle.photoUrl || null);
    const [isUploading, setIsUploading] = useState(false);

    const handlePhotoSelect = async (e: React.ChangeEvent<HTMLInputElement>) => {
        const file = e.target.files?.[0];
        if (!file) return;

        const MAX_MB = 15;
        if (file.size > MAX_MB * 1024 * 1024) {
            alert(`Photo is too large (${(file.size / 1024 / 1024).toFixed(1)} MB). Maximum allowed size is ${MAX_MB} MB.`);
            e.target.value = '';
            return;
        }

        const reader = new FileReader();
        reader.onload = () => setPhotoPreview(reader.result as string);
        reader.readAsDataURL(file);
        setIsUploading(true);
        try {
            const formData = new FormData();
            formData.append('file', file);
            formData.append('folder', 'huddles');
            const res = await api.post('/media/upload', formData);
            setPhotoUrl(res.data?.data?.url || res.data?.url || null);
        } catch {
            alert('Failed to upload photo. Please try again.');
            setPhotoPreview(huddle.photoUrl || null);
            setPhotoUrl(huddle.photoUrl || null);
        } finally {
            setIsUploading(false);
        }
    };

    const handleLocationInput = (value: string) => {
        setCustomLocationName(value);
        setShowSuggestions(false);
        if (locationSearchTimer.current) clearTimeout(locationSearchTimer.current);
        if (value.trim().length < 3) { setLocationSuggestions([]); return; }
        locationSearchTimer.current = setTimeout(async () => {
            setIsSearchingLocation(true);
            try {
                const results = await geocodingService.searchAddresses(value.trim());
                setLocationSuggestions(results.map(r => ({
                    label: r.display_name.split(',')[0].trim(),
                    sublabel: r.display_name.split(',').slice(1, 3).join(',').trim(),
                    lat: r.lat,
                    lon: r.lon,
                })));
                setShowSuggestions(true);
            } catch { setLocationSuggestions([]); }
            finally { setIsSearchingLocation(false); }
        }, 400);
    };

    const selectSuggestion = (s: { label: string; sublabel: string; lat: number; lon: number }) => {
        setCustomLocationName(s.label);
        setEditLat(s.lat);
        setEditLon(s.lon);
        setLocationSuggestions([]);
        setShowSuggestions(false);
    };

    useEffect(() => {
        const handler = (e: MouseEvent) => {
            if (suggestionBoxRef.current && !suggestionBoxRef.current.contains(e.target as Node)) {
                setShowSuggestions(false);
            }
        };
        document.addEventListener('mousedown', handler);
        return () => document.removeEventListener('mousedown', handler);
    }, []);

    const handleStartChange = (value: string) => {
        setStartTimeState(value);
        const startMs = new Date(value).getTime();
        const endMs   = new Date(endTimeState).getTime();
        if (isNaN(startMs)) return;
        if (isNaN(endMs) || endMs <= startMs) {
            setEndTimeState(getLocalDatetimePattern(new Date(startMs + 2 * 60 * 60 * 1000)));
        }
    };

    const updateMutation = useMutation({
        mutationFn: async () => {
            const finalStart = startTimeState.length === 16 ? startTimeState + ':00' : startTimeState;
            const finalEnd = endTimeState.length === 16 ? endTimeState + ':00' : endTimeState;

            return huddleService.updateHuddle(huddle.id, {
                title,
                description: huddle.description,
                lat: editLat,
                lon: editLon,
                locationName: customLocationName.trim() || 'Current Location',
                startTime: finalStart,
                endTime: finalEnd,
                maxParticipants: huddle.maxParticipants,
                genderFilter: huddle.genderFilter,
                photoUrl: photoUrl ?? undefined,
                externalLink: huddle.externalLink,
                entryFee: Number(entryFee) || 0,
            } as any);
        },
        onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ['huddle', huddle.id] });
            queryClient.invalidateQueries({ queryKey: ['huddles'] });
            queryClient.invalidateQueries({ queryKey: ['feed'] });
            onClose();
        },
        onError: (err: any) => {
            const msg = err?.response?.data?.message || err?.message || 'Failed to update Huddle. Please try again.';
            alert(`Error: ${msg}`);
            console.error(err);
        }
    });

    const handleSubmit = () => {
        if (!title.trim()) {
            alert('Title is required!');
            return;
        }

        const start = new Date(startTimeState).getTime();
        const end = new Date(endTimeState).getTime();

        if (isNaN(start) || isNaN(end)) {
            alert('Please select valid start and end times.');
            return;
        }

        if (end <= start) {
            alert('Huddle end time must be after the start time!');
            return;
        }

        updateMutation.mutate();
    };

    if (!isOpen) return null;

    return createPortal(
        <>
            <div className="fixed inset-0 z-[100] flex items-center justify-center p-4 sm:p-8">
                {/* Backdrop */}
                <div
                    className="absolute inset-0 bg-black/50 backdrop-blur-sm transition-opacity"
                    onClick={onClose}
                />

                {/* ─── Web-optimized Modal ─── */}
                <div
                    className="relative flex flex-col max-h-[85vh] sm:max-h-[90vh] w-full max-w-2xl backdrop-blur-xl rounded-2xl shadow-2xl overflow-hidden animate-in zoom-in-95 duration-200"
                    style={{
                        backgroundColor: 'var(--bg-surface)',
                        border: '1px solid var(--border-subtle)',
                    }}
                >
                    {/* ─── Header ─── */}
                    <div
                        className="flex-shrink-0 flex items-center justify-between px-5 sm:px-8 py-4 sm:py-5"
                        style={{ borderBottom: '1px solid var(--border-subtle)' }}
                    >
                        <div className="flex items-center gap-3">
                            <div
                                className="w-10 h-10 rounded-xl flex items-center justify-center"
                                style={{ backgroundColor: 'var(--badge-bg)' }}
                            >
                                <Zap className="w-5 h-5" style={{ color: 'var(--accent)' }} />
                            </div>
                            <div>
                                <h2 className="text-xl font-bold theme-text">Edit Huddle</h2>
                            </div>
                        </div>
                        <button
                            onClick={onClose}
                            className="p-2 rounded-lg transition-colors theme-text-sec hover:opacity-80"
                            style={{ backgroundColor: 'var(--bg-hover)' }}
                        >
                            <X className="w-5 h-5" />
                        </button>
                    </div>

                    {/* ─── Body ─── */}
                    <div className="p-5 sm:p-8 space-y-6 overflow-y-auto flex-1">

                        {/* Title Input */}
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider">
                                What are we doing?
                            </label>
                            <input
                                type="text"
                                value={title}
                                onChange={(e) => setTitle(e.target.value)}
                                className="w-full px-5 py-4 rounded-xl text-lg font-medium theme-text transition-all focus:outline-none focus:ring-2"
                                style={{
                                    backgroundColor: 'var(--bg-input)',
                                    border: '1px solid var(--border-subtle)',
                                    '--tw-ring-color': 'var(--accent)',
                                } as React.CSSProperties}
                            />
                        </div>

                        {/* ─── Two-column grid for Time + Location ─── */}
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">

                            {/* Time Selector */}
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                    <Clock className="w-4 h-4" /> Edit Time
                                </label>
                                <div className="space-y-4">
                                    <div>
                                        <label className="block text-xs font-semibold theme-text-mut mb-1">Start Time</label>
                                        <input
                                            type="datetime-local"
                                            className="w-full px-4 py-3 rounded-xl text-sm font-medium transition-all"
                                            style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                            value={startTimeState}
                                            onChange={(e) => handleStartChange(e.target.value)}
                                        />
                                    </div>
                                    <div>
                                        <label className="block text-xs font-semibold theme-text-mut mb-1">End Time</label>
                                        <input
                                            type="datetime-local"
                                            className="w-full px-4 py-3 rounded-xl text-sm font-medium transition-all"
                                            style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                            value={endTimeState}
                                            min={startTimeState}
                                            onChange={(e) => setEndTimeState(e.target.value)}
                                        />
                                    </div>
                                </div>
                            </div>

                            {/* Right column — Edit Location */}
                            <div className="space-y-6">
                                <div ref={suggestionBoxRef} className="relative">
                                    <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                        <MapPin className="w-4 h-4" /> Location
                                    </label>
                                    <div
                                        className="flex items-center gap-2 px-4 py-3 rounded-xl"
                                        style={{ backgroundColor: 'var(--bg-input)', border: `1px solid ${showSuggestions ? 'var(--accent)' : 'var(--border-subtle)'}` }}
                                    >
                                        {isSearchingLocation
                                            ? <Loader2 className="w-4 h-4 flex-shrink-0 animate-spin" style={{ color: 'var(--accent)' }} />
                                            : <Search className="w-4 h-4 flex-shrink-0" style={{ color: 'var(--accent)' }} />}
                                        <input
                                            type="text"
                                            value={customLocationName}
                                            onChange={(e) => handleLocationInput(e.target.value)}
                                            onFocus={() => locationSuggestions.length > 0 && setShowSuggestions(true)}
                                            placeholder="Search a place..."
                                            className="flex-1 min-w-0 bg-transparent border-none focus:outline-none text-sm font-semibold theme-text"
                                        />
                                        {customLocationName && (
                                            <button onClick={() => { setCustomLocationName(''); setLocationSuggestions([]); setShowSuggestions(false); }}>
                                                <X className="w-3 h-3 theme-text-mut" />
                                            </button>
                                        )}
                                    </div>
                                    <p className="text-xs theme-text-mut mt-1">
                                        Search to update both name and pinpoint coordinates.
                                    </p>

                                    {/* Autocomplete dropdown */}
                                    {showSuggestions && locationSuggestions.length > 0 && (
                                        <div
                                            className="absolute left-0 right-0 z-50 mt-1 rounded-xl overflow-hidden shadow-2xl"
                                            style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                                        >
                                            {locationSuggestions.map((s, i) => (
                                                <button
                                                    key={i}
                                                    onMouseDown={(e) => { e.preventDefault(); selectSuggestion(s); }}
                                                    className="w-full flex items-start gap-3 px-4 py-3 text-left hover:opacity-80 transition-opacity"
                                                    style={{ borderBottom: i < locationSuggestions.length - 1 ? '1px solid var(--border-subtle)' : 'none' }}
                                                >
                                                    <MapPin className="w-4 h-4 flex-shrink-0 mt-0.5" style={{ color: 'var(--accent)' }} />
                                                    <div className="min-w-0">
                                                        <p className="text-sm font-semibold theme-text truncate">{s.label}</p>
                                                        {s.sublabel && <p className="text-xs theme-text-mut truncate">{s.sublabel}</p>}
                                                    </div>
                                                </button>
                                            ))}
                                        </div>
                                    )}
                                </div>
                            </div>
                        </div>

                        {/* Entry Fee — circle owners only */}
                        {isCircleOwner && (
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider flex items-center gap-2">
                                    <IndianRupee className="w-4 h-4" /> Entry Fee
                                </label>
                                <div
                                    className="flex items-center gap-2 px-4 py-3 rounded-xl"
                                    style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                                >
                                    <IndianRupee className="w-4 h-4 flex-shrink-0" style={{ color: 'var(--accent)' }} />
                                    <input
                                        type="number"
                                        min="0"
                                        value={entryFee}
                                        onChange={(e) => setEntryFee(e.target.value)}
                                        placeholder="0"
                                        className="flex-1 bg-transparent border-none focus:outline-none text-sm font-semibold theme-text"
                                    />
                                </div>
                                <p className="text-xs theme-text-mut mt-1">Set to 0 for a free huddle.</p>
                            </div>
                        )}

                        {/* ─── Proof Photo ─── */}
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider flex items-center gap-2">
                                <Camera className="w-4 h-4" /> Proof Photo
                                <span className="text-xs font-normal normal-case theme-text-mut">(optional)</span>
                            </label>
                            {photoPreview ? (
                                <div className="relative rounded-xl overflow-hidden" style={{ border: '1px solid var(--border-subtle)' }}>
                                    <img src={photoPreview} alt="Proof" className="w-full h-40 object-cover" />
                                    {isUploading && (
                                        <div className="absolute inset-0 bg-black/50 flex items-center justify-center">
                                            <Loader2 className="w-6 h-6 animate-spin text-white" />
                                        </div>
                                    )}
                                    <button
                                        type="button"
                                        onClick={() => { setPhotoPreview(null); setPhotoUrl(null); }}
                                        className="absolute top-2 right-2 p-1 rounded-full bg-black/60 text-white hover:bg-black/80 transition-colors"
                                    >
                                        <X className="w-4 h-4" />
                                    </button>
                                </div>
                            ) : (
                                <label
                                    className="flex flex-col items-center justify-center gap-2 py-6 rounded-xl cursor-pointer transition-all hover:opacity-80"
                                    style={{ backgroundColor: 'var(--bg-input)', border: '2px dashed var(--border-subtle)' }}
                                >
                                    <Camera className="w-8 h-8" style={{ color: 'var(--accent)' }} />
                                    <span className="text-xs font-semibold" style={{ color: 'var(--accent)' }}>Tap to add photo</span>
                                    <input
                                        type="file"
                                        accept="image/*"
                                        className="hidden"
                                        onChange={handlePhotoSelect}
                                    />
                                </label>
                            )}
                        </div>

                    </div>

                    {/* ─── Footer ─── */}
                    <div
                        className="flex-shrink-0 px-5 sm:px-8 py-4 sm:py-5 flex items-center justify-between gap-4"
                        style={{ borderTop: '1px solid var(--border-subtle)', backgroundColor: 'var(--bg-input)' }}
                    >
                        <button
                            onClick={onClose}
                            className="px-6 py-3 rounded-xl text-sm font-semibold theme-text-sec transition-all hover:opacity-80"
                            style={{ border: '1px solid var(--border-subtle)' }}
                        >
                            Cancel
                        </button>
                        <button
                            onClick={handleSubmit}
                            disabled={updateMutation.isPending || isUploading}
                            className="flex-1 max-w-xs bg-gradient-to-r from-purple-600 to-indigo-600 text-white font-bold py-3 rounded-xl shadow-lg flex items-center justify-center gap-2 disabled:opacity-70 disabled:cursor-not-allowed"
                        >
                            {isUploading ? (
                                <><Loader2 className="w-5 h-5 animate-spin" /> Uploading photo...</>
                            ) : updateMutation.isPending ? (
                                <Loader2 className="w-5 h-5 animate-spin" />
                            ) : (
                                'Save Changes'
                            )}
                        </button>
                    </div>
                </div>
            </div>
        </>,
        document.body
    );
};
