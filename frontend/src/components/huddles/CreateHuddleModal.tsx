import React, { useState } from 'react';
import { createPortal } from 'react-dom';
import { X, MapPin, Users, Clock, Zap } from 'lucide-react';
import { format, addHours, addMinutes } from 'date-fns';
import { useLocationStore } from '@/store/locationStore';
import { huddleService } from '@/services/huddleService';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { LocationSettings } from '@/components/LocationSettings';

interface CreateHuddleModalProps {
    isOpen: boolean;
    onClose: () => void;
    circleId?: string;
    circleName?: string;
}

type TimeOption = 'NOW' | '1H' | 'TONIGHT' | 'TOMORROW';

export const CreateHuddleModal: React.FC<CreateHuddleModalProps> = ({ isOpen, onClose, circleId, circleName }) => {
    const { coords, addressLabel } = useLocationStore();
    const queryClient = useQueryClient();

    const [title, setTitle] = useState('');
    const [selectedTime, setSelectedTime] = useState<TimeOption>('NOW');
    const [squadSize, setSquadSize] = useState(5);
    const [womenOnly, setWomenOnly] = useState(false);
    const [friendsOfFriends, setFriendsOfFriends] = useState(true);
    const [isLocationSettingsOpen, setIsLocationSettingsOpen] = useState(false);

    const createMutation = useMutation({
        mutationFn: async () => {
            if (!coords) throw new Error("Location not found");

            const now = new Date();
            let startTime = new Date(now);
            let endTime = new Date(now);

            switch (selectedTime) {
                case 'NOW':
                    startTime = new Date(now.getTime() + 2 * 60000);
                    endTime.setHours(startTime.getHours() + 2);
                    break;
                case '1H':
                    startTime.setHours(now.getHours() + 1);
                    endTime.setHours(startTime.getHours() + 2);
                    break;
                case 'TONIGHT':
                    startTime.setHours(20, 0, 0, 0);
                    if (now.getHours() >= 20) startTime.setDate(now.getDate() + 1);
                    endTime = new Date(startTime);
                    endTime.setHours(startTime.getHours() + 3);
                    break;
                case 'TOMORROW':
                    startTime.setDate(now.getDate() + 1);
                    startTime.setHours(10, 0, 0, 0);
                    endTime = new Date(startTime);
                    endTime.setHours(startTime.getHours() + 2);
                    break;
            }

            const toLocalISOString = (date: Date) => {
                const offset = date.getTimezoneOffset() * 60000;
                return new Date(date.getTime() - offset).toISOString().split('.')[0];
            };

            return huddleService.createHuddle({
                title,
                description: `Huddle created via Quick Start`,
                lat: coords.lat,
                lon: coords.lon,
                locationName: addressLabel || 'Current Location',
                startTime: toLocalISOString(startTime),
                endTime: toLocalISOString(endTime),
                maxParticipants: squadSize,
                genderFilter: womenOnly ? 'WOMEN_ONLY' : 'EVERYONE',
                ...(circleId ? { circleId } : {}),
            });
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
        createMutation.mutate();
    };

    if (!isOpen) return null;

    const _now = new Date();
    const _tonightStart = new Date(_now);
    _tonightStart.setHours(20, 0, 0, 0);
    if (_now.getHours() >= 20) _tonightStart.setDate(_now.getDate() + 1);
    const _tomorrowStart = new Date(_now);
    _tomorrowStart.setDate(_now.getDate() + 1);
    _tomorrowStart.setHours(10, 0, 0, 0);

    const timeLabels: Record<TimeOption, { label: string; sub: string }> = {
        NOW: {
            label: '⚡ Now',
            sub: `${format(addMinutes(_now, 2), 'h:mm')} – ${format(addHours(addMinutes(_now, 2), 2), 'h:mm a')} · 2 hrs`,
        },
        '1H': {
            label: '🕐 In 1 Hour',
            sub: `${format(addHours(_now, 1), 'h:mm')} – ${format(addHours(_now, 3), 'h:mm a')} · 2 hrs`,
        },
        TONIGHT: {
            label: '🌙 Tonight',
            sub: `${format(_tonightStart, 'h:mm a')} – ${format(addHours(_tonightStart, 3), 'h:mm a')} · 3 hrs`,
        },
        TOMORROW: {
            label: '☀️ Tomorrow',
            sub: `${format(_tomorrowStart, 'h:mm a')} – ${format(addHours(_tomorrowStart, 2), 'h:mm a')} · 2 hrs`,
        },
    };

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

                        {/* ─── Two-column grid for Time + Location ─── */}
                        <div className="grid grid-cols-1 sm:grid-cols-2 gap-6">

                            {/* Time Selector — card with radio-style buttons */}
                            <div>
                                <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                    <Clock className="w-4 h-4" /> When
                                </label>
                                <div className="space-y-2">
                                    {(['NOW', '1H', 'TONIGHT', 'TOMORROW'] as TimeOption[]).map((opt) => (
                                        <button
                                            key={opt}
                                            onClick={() => setSelectedTime(opt)}
                                            className="w-full flex items-center justify-between px-4 py-3 rounded-xl text-sm font-medium transition-all text-left"
                                            style={{
                                                backgroundColor: selectedTime === opt ? 'var(--badge-bg)' : 'var(--bg-input)',
                                                border: selectedTime === opt ? '2px solid var(--accent)' : '1px solid var(--border-subtle)',
                                                color: selectedTime === opt ? 'var(--accent)' : 'var(--text-primary)',
                                            }}
                                        >
                                            <span className="font-bold">{timeLabels[opt].label}</span>
                                            <span className="theme-text-mut text-xs">{timeLabels[opt].sub}</span>
                                        </button>
                                    ))}
                                </div>
                            </div>

                            {/* Right column — Location + Squad Size */}
                            <div className="space-y-6">
                                {/* Location Card */}
                                <div>
                                    <label className="block text-sm font-semibold theme-text-sec mb-3 uppercase tracking-wider flex items-center gap-2">
                                        <MapPin className="w-4 h-4" /> Location
                                    </label>
                                    <div
                                        className="flex items-center justify-between px-4 py-3 rounded-xl"
                                        style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                                    >
                                        <div className="flex items-center gap-3 min-w-0">
                                            <div
                                                className="w-9 h-9 rounded-lg flex items-center justify-center flex-shrink-0"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                                            >
                                                <MapPin className="w-4 h-4" />
                                            </div>
                                            <span className="text-sm font-semibold theme-text truncate">
                                                {addressLabel || 'Current Location'}
                                            </span>
                                        </div>
                                        <button
                                            onClick={() => setIsLocationSettingsOpen(true)}
                                            className="text-xs font-bold px-3 py-1.5 rounded-lg flex-shrink-0 text-white"
                                            style={{ backgroundColor: 'var(--accent)' }}
                                        >
                                            Change
                                        </button>
                                    </div>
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
                            disabled={createMutation.isPending}
                            className="flex-1 max-w-xs bg-gradient-to-r from-purple-600 to-indigo-600 text-white font-bold py-3 rounded-xl shadow-lg transform transition-all hover:scale-[1.01] hover:shadow-xl active:scale-[0.99] disabled:opacity-70 disabled:cursor-not-allowed flex items-center justify-center gap-2"
                        >
                            {createMutation.isPending ? (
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
