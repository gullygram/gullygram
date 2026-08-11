import React, { useState, useEffect, useRef } from 'react';
import { createPortal } from 'react-dom';
import { X, MapPin, Users, Clock, Zap, Camera, Loader2, Link as LinkIcon, Search } from 'lucide-react';
import { useLocationStore } from '@/store/locationStore';
import { huddleService } from '@/services/huddleService';
import { geocodingService } from '@/services/geocodingService';
import { api } from '@/services/api';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { LocationSettings } from '@/components/LocationSettings';
import { useAuthStore } from '@/store/authStore';
import { Crown, Shield } from 'lucide-react';
import type { CircleMemberSummary } from '@/services/circleService';

interface CreateHuddleModalProps {
    isOpen: boolean;
    onClose: () => void;
    circleId?: string;
    circleName?: string;
}


export const CreateHuddleModal: React.FC<CreateHuddleModalProps> = ({ isOpen, onClose, circleId, circleName }) => {
    const { coords, addressLabel } = useLocationStore();
    const queryClient = useQueryClient();
    const { userId: currentUserId } = useAuthStore();

    // Per-huddle host — only meaningful for circle huddles. Defaults to the
    // creator; OWNER/ADMIN can pick any other circle member to run the Saturday.
    const [hostUserId, setHostUserId] = useState<string>('');
    const [routeId, setRouteId] = useState<string>('');

    // Fetch circle members so the host picker can render avatars + aliases.
    const { data: circleMembers = [] } = useQuery({
        queryKey: ['circleMembers', circleId],
        queryFn: async () => {
            const res = await api.get(`/circles/${circleId}/members`);
            return res.data as CircleMemberSummary[];
        },
        enabled: !!circleId && isOpen,
    });

    // Saved routes for this circle — optional, auto-credits distance on completion.
    const { data: circleRoutes = [] } = useQuery({
        queryKey: ['routes', circleId],
        queryFn: async () => (await api.get(`/circles/${circleId}/routes`)).data as { id: string; name: string; distanceKm: number }[],
        enabled: !!circleId && isOpen,
    });

    // Reset host selection when the modal opens or the circle changes.
    React.useEffect(() => {
        if (!isOpen) setHostUserId('');
    }, [isOpen, circleId]);

    const [title, setTitle] = useState('');
    const [customLocationName, setCustomLocationName] = useState('');
    const [locationNameEdited, setLocationNameEdited] = useState(false);

    React.useEffect(() => {
        // Only auto-fill from GPS if the user hasn't manually typed anything
        if (addressLabel && !locationNameEdited) setCustomLocationName(addressLabel);
    }, [addressLabel, locationNameEdited]);

    const getLocalDatetimePattern = (d: Date) => {
        const date = new Date(d);
        const offset = date.getTimezoneOffset() * 60000;
        return new Date(date.getTime() - offset).toISOString().slice(0, 16);
    };

    const [startTimeState, setStartTimeState] = useState<string>(getLocalDatetimePattern(new Date()));
    const [endTimeState, setEndTimeState] = useState<string>(getLocalDatetimePattern(new Date(Date.now() + 2 * 60 * 60 * 1000)));

    // When start time changes, push end time to start + 2h if end is now before start
    const handleStartChange = (value: string) => {
        setStartTimeState(value);
        const startMs = new Date(value).getTime();
        const endMs   = new Date(endTimeState).getTime();
        if (isNaN(startMs)) return;
        if (isNaN(endMs) || endMs <= startMs) {
            setEndTimeState(getLocalDatetimePattern(new Date(startMs + 2 * 60 * 60 * 1000)));
        }
    };
    const [squadSize, setSquadSize] = useState(5);
    const [womenOnly, setWomenOnly] = useState(false);
    const [friendsOfFriends, setFriendsOfFriends] = useState(true);
    const [isLocationSettingsOpen, setIsLocationSettingsOpen] = useState(false);
    const [photoPreview, setPhotoPreview] = useState<string | null>(null);
    const [photoUrl, setPhotoUrl] = useState<string | null>(null);
    const [isUploading, setIsUploading] = useState(false);
    const [description, setDescription] = useState('');
    const [externalLink, setExternalLink] = useState('');
    const [locationSuggestions, setLocationSuggestions] = useState<{ label: string; sublabel: string; lat: number; lon: number }[]>([]);
    const [isSearchingLocation, setIsSearchingLocation] = useState(false);
    const [showSuggestions, setShowSuggestions] = useState(false);
    const locationSearchTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
    const suggestionBoxRef = useRef<HTMLDivElement>(null);

    const { setLocation } = useLocationStore();

    // Debounced search — fires 400ms after user stops typing
    const handleLocationInput = (value: string) => {
        setCustomLocationName(value);
        setLocationNameEdited(true);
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
        setLocation({ lat: s.lat, lon: s.lon }, s.label, 'MANUAL');
        setCustomLocationName(s.label);
        setLocationNameEdited(true);
        setLocationSuggestions([]);
        setShowSuggestions(false);
    };

    // Close suggestions when clicking outside
    useEffect(() => {
        const handler = (e: MouseEvent) => {
            if (suggestionBoxRef.current && !suggestionBoxRef.current.contains(e.target as Node)) {
                setShowSuggestions(false);
            }
        };
        document.addEventListener('mousedown', handler);
        return () => document.removeEventListener('mousedown', handler);
    }, []);

    const handlePhotoSelect = async (e: React.ChangeEvent<HTMLInputElement>) => {
        const file = e.target.files?.[0];
        if (!file) return;

        const MAX_MB = 15;
        if (file.size > MAX_MB * 1024 * 1024) {
            alert(`Photo is too large (${(file.size / 1024 / 1024).toFixed(1)} MB). Maximum allowed size is ${MAX_MB} MB.`);
            e.target.value = '';
            return;
        }

        // Show preview immediately
        const reader = new FileReader();
        reader.onload = () => setPhotoPreview(reader.result as string);
        reader.readAsDataURL(file);

        // Upload to server
        setIsUploading(true);
        try {
            const formData = new FormData();
            formData.append('file', file);
            formData.append('folder', 'huddles');
            const res = await api.post('/media/upload', formData, {
                headers: { 'Content-Type': 'multipart/form-data' },
            });
            setPhotoUrl(res.data?.data?.url || res.data?.url);
        } catch (err) {
            console.error('Photo upload failed', err);
            alert('Failed to upload photo. Please try again.');
            setPhotoPreview(null);
        } finally {
            setIsUploading(false);
        }
    };

    const createMutation = useMutation({
        mutationFn: async () => {
            if (!coords) throw new Error("Location not found");

            const finalStart = startTimeState.length === 16 ? startTimeState + ':00' : startTimeState;
            const finalEnd = endTimeState.length === 16 ? endTimeState + ':00' : endTimeState;

            return huddleService.createHuddle({
                title,
                description: description.trim() || '',
                lat: coords.lat,
                lon: coords.lon,
                locationName: customLocationName.trim() || addressLabel || 'Current Location',
                startTime: finalStart,
                endTime: finalEnd,
                maxParticipants: squadSize,
                genderFilter: womenOnly ? 'WOMEN_ONLY' : 'EVERYONE',
                ...(circleId ? { circleId } : {}),
                ...(circleId && hostUserId && hostUserId !== currentUserId ? { hostUserId } : {}),
                ...(circleId && routeId ? { routeId } : {}),
                ...(photoUrl ? { photoUrl } : {}),
                ...(externalLink.trim() ? { externalLink: externalLink.trim() } : {}),
            } as any);
        },
        onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ['huddles'] });
            onClose();
            setTitle('');
        },
        onError: (err: any) => {
            const msg = err?.message || 'Failed to create Huddle. Please try again.';
            alert(`Error: ${msg}`);
            console.error(err);
        }
    });

    const handleSubmit = () => {
        if (!title.trim()) {
            alert('Please tell us what we are doing!');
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

        createMutation.mutate();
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
                                <h2 className="text-xl font-bold theme-text">Start a Huddle</h2>
                                {circleName && (
                                    <p className="text-xs font-semibold" style={{ color: 'var(--accent)' }}>In {circleName}</p>
                                )}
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
                    <div className="p-5 sm:p-8 space-y-6 sm:space-y-8 overflow-y-auto flex-1">

                        {/* Title Input — full width prominent field */}
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider">
                                What are we doing?
                            </label>
                            <input
                                type="text"
                                value={title}
                                onChange={(e) => setTitle(e.target.value)}
                                placeholder="e.g., Badminton Match, Late Night Coffee, Study Session..."
                                className="w-full px-5 py-4 rounded-xl text-lg font-medium theme-text transition-all focus:outline-none focus:ring-2"
                                style={{
                                    backgroundColor: 'var(--bg-input)',
                                    border: '1px solid var(--border-subtle)',
                                    '--tw-ring-color': 'var(--accent)',
                                } as React.CSSProperties}
                                autoFocus
                            />
                        </div>

                        {/* Photo Upload — Proof of Place / Work / Skill */}
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider flex items-center gap-2">
                                <Camera className="w-4 h-4" /> Proof Photo
                                <span className="text-xs font-normal normal-case theme-text-mut">(optional)</span>
                            </label>
                            <p className="text-xs theme-text-mut mb-3">
                                Show where it's happening, your work, or your skill level.
                            </p>
                            {photoPreview ? (
                                <div className="relative rounded-xl overflow-hidden" style={{ border: '1px solid var(--border-subtle)' }}>
                                    <img src={photoPreview} alt="Proof" className="w-full h-40 object-cover" />
                                    {isUploading && (
                                        <div className="absolute inset-0 bg-black/50 flex items-center justify-center">
                                            <Loader2 className="w-6 h-6 animate-spin text-white" />
                                        </div>
                                    )}
                                    <button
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

                        {/* ─── About (optional) ─── */}
                        <div>
                            <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider">
                                About <span className="text-xs font-normal normal-case theme-text-mut">(optional)</span>
                            </label>
                            <div className="space-y-3">
                                <textarea
                                    value={description}
                                    onChange={(e) => setDescription(e.target.value)}
                                    placeholder="What to bring, pace, skill level, rules..."
                                    rows={2}
                                    className="w-full px-4 py-3 rounded-xl text-sm theme-text resize-none focus:outline-none focus:ring-2"
                                    style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', '--tw-ring-color': 'var(--accent)' } as React.CSSProperties}
                                />
                                <div className="flex items-center gap-2 px-4 py-3 rounded-xl" style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}>
                                    <LinkIcon size={14} style={{ color: 'var(--accent)', flexShrink: 0 }} />
                                    <input
                                        type="url"
                                        value={externalLink}
                                        onChange={(e) => setExternalLink(e.target.value)}
                                        placeholder="Attach a link (WhatsApp group, Strava, form...)"
                                        className="w-full bg-transparent border-none focus:outline-none text-sm theme-text"
                                    />
                                </div>
                            </div>
                        </div>

                        {/* ─── Two-column grid for Time + Location ─── */}
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">

                            {/* Time Selector — card with radio-style buttons */}
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                    <Clock className="w-4 h-4" /> When
                                </label>
                                <div className="space-y-4">
                                    {/* Start Time Input */}
                                    <div>
                                        <label className="block text-xs font-semibold theme-text-mut mb-1">Start Time</label>
                                        <input
                                            type="datetime-local"
                                            className="w-full px-4 py-3 rounded-xl text-sm font-medium transition-all"
                                            style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                            value={startTimeState}
                                            min={getLocalDatetimePattern(new Date())}
                                            onChange={(e) => handleStartChange(e.target.value)}
                                        />
                                    </div>
                                    {/* End Time Input */}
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

                            {/* Right column — Location + Squad Size */}
                            <div className="space-y-6">
                                {/* Location Card */}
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
                                            placeholder={addressLabel || 'Search a place...'}
                                            className="flex-1 min-w-0 bg-transparent border-none focus:outline-none text-sm font-semibold theme-text"
                                        />
                                        {customLocationName && (
                                            <button onClick={() => { setCustomLocationName(''); setLocationSuggestions([]); setShowSuggestions(false); setLocationNameEdited(false); }}>
                                                <X className="w-3 h-3 theme-text-mut" />
                                            </button>
                                        )}
                                        <button
                                            onClick={() => setIsLocationSettingsOpen(true)}
                                            className="flex-shrink-0 text-xs font-bold px-2 py-1 rounded-lg theme-text-sec"
                                            style={{ border: '1px solid var(--border-subtle)' }}
                                            title="Use GPS"
                                        >
                                            GPS
                                        </button>
                                    </div>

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

                                {/* Squad Size */}
                                <div>
                                    <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                        <Users className="w-4 h-4" /> Squad Size
                                    </label>
                                    <div
                                        className="px-4 py-3 rounded-xl"
                                        style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                                    >
                                        <div className="flex justify-between items-center mb-2">
                                            <span className="text-sm theme-text-sec">Max participants</span>
                                            <span className="text-2xl font-black" style={{ color: 'var(--accent)' }}>{squadSize}</span>
                                        </div>
                                        <input
                                            type="range"
                                            min="2"
                                            max="20"
                                            step="1"
                                            value={squadSize}
                                            onChange={(e) => setSquadSize(parseInt(e.target.value))}
                                            className="w-full h-2 rounded-lg appearance-none cursor-pointer accent-purple-500 bg-gray-200 dark:bg-gray-700"
                                        />
                                        <div className="flex justify-between text-[10px] theme-text-mut mt-1">
                                            <span>2</span>
                                            <span>20</span>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>

                        {/* ─── Host picker (circle huddles only) ─── */}
                        {circleId && circleMembers.length > 1 && (
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                    <Crown className="w-4 h-4" /> Saturday host
                                    <span className="ml-auto normal-case tracking-normal text-[10px] font-medium theme-text-mut">
                                        Optional — defaults to you
                                    </span>
                                </label>
                                <div
                                    className="px-3 py-3 rounded-xl flex gap-2 overflow-x-auto no-scrollbar"
                                    style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                                >
                                    {/* "You (default)" pill */}
                                    <button
                                        type="button"
                                        onClick={() => setHostUserId('')}
                                        className="flex-shrink-0 flex items-center gap-2 px-3 py-2 rounded-full text-xs font-bold transition-all"
                                        style={hostUserId === '' ? {
                                            background: 'linear-gradient(135deg, #6B46C1 0%, #3B82F6 100%)',
                                            color: '#FFFFFF',
                                            boxShadow: '0 0 15px rgba(168,85,247,0.5)',
                                        } : {
                                            backgroundColor: 'var(--badge-bg)',
                                            color: 'var(--text-muted)',
                                            border: '1px solid var(--badge-border)',
                                        }}
                                    >
                                        <Crown className="w-3.5 h-3.5" />
                                        You
                                    </button>
                                    {circleMembers
                                        .filter(m => m.userId !== currentUserId && m.role !== 'OWNER')
                                        // Promote ADMINs to the front of the strip — they're already
                                        // recognised operators, so most likely to be picked as host.
                                        .sort((a, b) => (a.role === 'ADMIN' ? -1 : 1) - (b.role === 'ADMIN' ? -1 : 1))
                                        .map(m => {
                                            const selected = hostUserId === m.userId;
                                            return (
                                                <button
                                                    key={m.userId}
                                                    type="button"
                                                    onClick={() => setHostUserId(m.userId)}
                                                    title={m.realName || m.alias || ''}
                                                    className="flex-shrink-0 flex items-center gap-1.5 px-3 py-2 rounded-full text-xs font-bold transition-all"
                                                    style={selected ? {
                                                        background: 'linear-gradient(135deg, #6B46C1 0%, #3B82F6 100%)',
                                                        color: '#FFFFFF',
                                                        boxShadow: '0 0 15px rgba(168,85,247,0.5)',
                                                    } : {
                                                        backgroundColor: 'var(--badge-bg)',
                                                        color: 'var(--text-primary)',
                                                        border: '1px solid var(--badge-border)',
                                                    }}
                                                >
                                                    {m.role === 'ADMIN' && (
                                                        <Shield
                                                            className="w-3 h-3"
                                                            style={{ color: selected ? '#FFFFFF' : '#8B5CF6' }}
                                                        />
                                                    )}
                                                    {m.alias || 'member'}
                                                </button>
                                            );
                                        })}
                                </div>
                                {hostUserId && (
                                    <p className="mt-2 text-[11px] theme-text-mut px-1">
                                        Selected host gets QR rights and the recap-approval prompt for this huddle.
                                    </p>
                                )}
                            </div>
                        )}

                        {/* ─── Route picker (circle huddles only) ─── */}
                        {circleId && circleRoutes.length > 0 && (
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-2 uppercase tracking-wider">
                                    Route
                                    <span className="ml-2 normal-case tracking-normal text-[10px] font-medium theme-text-mut">
                                        Optional — auto-credits distance to attendees
                                    </span>
                                </label>
                                <select
                                    value={routeId}
                                    onChange={(e) => setRouteId(e.target.value)}
                                    className="w-full px-3 py-3 rounded-xl text-sm"
                                    style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)', color: 'var(--text-primary)' }}
                                >
                                    <option value="">No route (members self-log)</option>
                                    {circleRoutes.map((r) => (
                                        <option key={r.id} value={r.id}>{r.name} · {r.distanceKm} km</option>
                                    ))}
                                </select>
                            </div>
                        )}

                        {/* ─── Filters row ─── */}
                        <div className="flex gap-4">
                            {/* Women Only */}
                            <div
                                onClick={() => setWomenOnly(!womenOnly)}
                                className="flex-1 flex items-center justify-between px-4 py-3 rounded-xl transition-all cursor-pointer"
                                style={{
                                    backgroundColor: womenOnly ? 'rgba(236, 72, 153, 0.08)' : 'var(--bg-input)',
                                    border: womenOnly ? '2px solid rgba(236, 72, 153, 0.4)' : '1px solid var(--border-subtle)',
                                }}
                            >
                                <div className="flex items-center gap-2 text-pink-500">
                                    <span className="text-lg">♀</span>
                                    <span className="text-sm font-bold">Women Only</span>
                                </div>
                                <div
                                    className={`w-11 h-6 rounded-full p-0.5 transition-colors ${womenOnly ? 'bg-pink-500' : ''}`}
                                    style={!womenOnly ? { backgroundColor: 'var(--bg-hover)' } : {}}
                                >
                                    <div className={`w-5 h-5 rounded-full bg-white shadow-sm transition-transform ${womenOnly ? 'translate-x-5' : ''}`} />
                                </div>
                            </div>

                            {/* Friends of Friends */}
                            <div
                                onClick={() => setFriendsOfFriends(!friendsOfFriends)}
                                className="flex-1 flex items-center justify-between px-4 py-3 rounded-xl transition-all cursor-pointer"
                                style={{
                                    backgroundColor: friendsOfFriends ? 'rgba(99, 102, 241, 0.08)' : 'var(--bg-input)',
                                    border: friendsOfFriends ? '2px solid rgba(99, 102, 241, 0.4)' : '1px solid var(--border-subtle)',
                                }}
                            >
                                <div className="flex items-center gap-2 text-indigo-500">
                                    <Users className="w-4 h-4" />
                                    <span className="text-sm font-bold">Friends of Friends</span>
                                </div>
                                <div
                                    className={`w-11 h-6 rounded-full p-0.5 transition-colors ${friendsOfFriends ? 'bg-indigo-500' : ''}`}
                                    style={!friendsOfFriends ? { backgroundColor: 'var(--bg-hover)' } : {}}
                                >
                                    <div className={`w-5 h-5 rounded-full bg-white shadow-sm transition-transform ${friendsOfFriends ? 'translate-x-5' : ''}`} />
                                </div>
                            </div>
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
                            disabled={createMutation.isPending || isUploading}
                            className="flex-1 max-w-xs bg-gradient-to-r from-purple-600 to-indigo-600 text-white font-bold py-3 rounded-xl shadow-lg transform transition-all hover:scale-[1.01] hover:shadow-xl active:scale-[0.99] disabled:opacity-70 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                        >
                            {isUploading ? (
                                <>
                                    <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                                    Uploading photo...
                                </>
                            ) : createMutation.isPending ? (
                                <>
                                    <div className="w-4 h-4 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                                    Creating...
                                </>
                            ) : (
                                'Light the Signal 🚀'
                            )}
                        </button>
                    </div>
                </div>
            </div>

            {/* Location Settings Overlay */}
            {isLocationSettingsOpen && (
                <div className="fixed inset-0 z-[110] flex items-center justify-center p-4 bg-black/50 backdrop-blur-sm animate-in fade-in duration-200">
                    <div className="w-full max-w-md animate-in slide-in-from-bottom-10 sm:zoom-in-95 duration-200">
                        <LocationSettings onClose={() => setIsLocationSettingsOpen(false)} />
                    </div>
                </div>
            )}
        </>,
        document.body
    );
};
