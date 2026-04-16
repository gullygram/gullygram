import React, { useState } from 'react';
import { createPortal } from 'react-dom';
import { X, MapPin, Clock, Zap, Loader2 } from 'lucide-react';
import { huddleService, Huddle } from '@/services/huddleService';
import { useMutation, useQueryClient } from '@tanstack/react-query';

interface EditHuddleModalProps {
    isOpen: boolean;
    onClose: () => void;
    huddle: Huddle;
}

export const EditHuddleModal: React.FC<EditHuddleModalProps> = ({ isOpen, onClose, huddle }) => {
    const queryClient = useQueryClient();

    const getLocalDatetimePattern = (d: Date | string) => {
        const date = new Date(d);
        const offset = date.getTimezoneOffset() * 60000;
        return new Date(date.getTime() - offset).toISOString().slice(0, 16);
    };

    const [title, setTitle] = useState(huddle.title);
    const [customLocationName, setCustomLocationName] = useState(huddle.locationName || '');
    const [startTimeState, setStartTimeState] = useState<string>(getLocalDatetimePattern(huddle.startTime));
    const [endTimeState, setEndTimeState] = useState<string>(getLocalDatetimePattern(huddle.endTime));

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
                lat: huddle.lat,
                lon: huddle.lon,
                locationName: customLocationName.trim() || 'Current Location',
                startTime: finalStart,
                endTime: finalEnd,
                maxParticipants: huddle.maxParticipants,
                genderFilter: huddle.genderFilter,
                photoUrl: huddle.photoUrl,
                externalLink: huddle.externalLink,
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

                            {/* Right column — Edit Location Name */}
                            <div className="space-y-6">
                                <div>
                                    <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                        <MapPin className="w-4 h-4" /> Edit Display Name
                                    </label>
                                    <div
                                        className="flex items-center px-4 py-3 rounded-xl"
                                        style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                                    >
                                        <div className="flex items-center gap-3 min-w-0 w-full">
                                            <div
                                                className="w-9 h-9 rounded-lg flex items-center justify-center flex-shrink-0"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                                            >
                                                <MapPin className="w-4 h-4" />
                                            </div>
                                            <input
                                                type="text"
                                                value={customLocationName}
                                                onChange={(e) => setCustomLocationName(e.target.value)}
                                                placeholder="Location Name"
                                                className="w-full bg-transparent border-none focus:outline-none text-sm font-semibold theme-text truncate cursor-text"
                                            />
                                        </div>
                                    </div>
                                    <p className="text-xs theme-text-mut mt-2">
                                        GPS coordinates remain unchanged. Only the display name will be updated.
                                    </p>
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
                            disabled={updateMutation.isPending}
                            className="flex-1 max-w-xs bg-gradient-to-r from-purple-600 to-indigo-600 text-white font-bold py-3 rounded-xl shadow-lg flex items-center justify-center gap-2"
                        >
                            {updateMutation.isPending ? (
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
