import React, { useRef, useState } from 'react';
import { X, Loader2, Link as LinkIcon } from 'lucide-react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { huddleService } from '@/services/huddleService';
import { useToastStore } from '@/store/toastStore';

interface LogRunModalProps {
    isOpen: boolean;
    onClose: () => void;
    huddleId: string;
    circleId?: string;
}

export const LogRunModal: React.FC<LogRunModalProps> = ({ isOpen, onClose, huddleId, circleId }) => {
    const queryClient = useQueryClient();
    const { addToast } = useToastStore();
    const formRef = useRef<HTMLFormElement>(null);
    const [stravaUrl, setStravaUrl] = useState('');
    const [distanceKm, setDistanceKm] = useState('');
    const [minutes, setMinutes] = useState('');
    const [seconds, setSeconds] = useState('');
    const [formError, setFormError] = useState<string | null>(null);

    const submitMutation = useMutation({
        mutationFn: () => {
            const mins = parseInt(minutes || '0', 10);
            const secs = parseInt(seconds || '0', 10);
            return huddleService.submitRun(huddleId, {
                stravaUrl: stravaUrl.trim() || undefined,
                distanceKm: parseFloat(distanceKm),
                durationSeconds: mins * 60 + secs,
            });
        },
        onSuccess: () => {
            addToast({ type: 'success', message: 'Run logged 🔥' });
            queryClient.invalidateQueries({ queryKey: ['huddle', huddleId] });
            if (circleId) {
                queryClient.invalidateQueries({ queryKey: ['circle-leaderboard', circleId] });
            }
            queryClient.invalidateQueries({ queryKey: ['profile'] });
            onClose();
        },
        onError: (err: any) => {
            const msg = err?.message || err?.response?.data?.message || 'Failed to log run';
            setFormError(msg);
        },
    });

    if (!isOpen) return null;

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        setFormError(null);

        const dist = parseFloat(distanceKm);
        if (!isFinite(dist) || dist < 0.1 || dist > 300) {
            setFormError('Distance must be between 0.1 and 300 km.');
            return;
        }
        const mins = parseInt(minutes || '0', 10);
        const secs = parseInt(seconds || '0', 10);
        if (mins < 0 || mins > 1440 || secs < 0 || secs > 59) {
            setFormError('Duration must be valid (0-1440 min, 0-59 sec).');
            return;
        }
        const total = mins * 60 + secs;
        if (total <= 0) {
            setFormError('Duration is required.');
            return;
        }
        if (stravaUrl.trim() && !/^https?:\/\/(www\.)?strava\.com\/activities\//i.test(stravaUrl.trim())) {
            setFormError('Strava URL must look like https://www.strava.com/activities/...');
            return;
        }
        submitMutation.mutate();
    };

    return (
        <div className="fixed inset-0 z-[60] flex items-end sm:items-center justify-center p-0 sm:p-4 bg-black/60 animate-fade-in">
            <div
                className="rounded-t-2xl sm:rounded-2xl theme-surface theme-shadow w-full max-w-md relative flex flex-col"
                style={{ border: '1px solid var(--border-subtle)', maxHeight: 'min(90dvh, 90vh)' }}
            >
                {/* Header */}
                <div className="px-6 pt-6 pb-2 flex-shrink-0">
                    <button
                        onClick={onClose}
                        className="absolute top-4 right-4 theme-text-sec hover:opacity-70"
                        aria-label="Close"
                    >
                        <X size={22} />
                    </button>
                    <h2 className="text-xl font-extrabold theme-text mb-1">Log your run</h2>
                    <p className="text-sm theme-text-sec">
                        Drop your distance and time. Strava link optional but recommended.
                    </p>
                </div>

                {/* Scrollable form fields */}
                <form ref={formRef} onSubmit={handleSubmit} className="overflow-y-auto flex-1 px-6 py-4 space-y-4">
                    {/* Strava URL */}
                    <div>
                        <label className="block text-xs font-bold uppercase tracking-wide theme-text-mut mb-2">
                            Strava URL (optional)
                        </label>
                        <div
                            className="flex items-center gap-2 px-3 py-2 rounded-xl"
                            style={{ backgroundColor: 'var(--bg-input)', border: '1px solid var(--border-subtle)' }}
                        >
                            <LinkIcon size={14} style={{ color: 'var(--accent)', flexShrink: 0 }} />
                            <input
                                type="url"
                                value={stravaUrl}
                                onChange={(e) => setStravaUrl(e.target.value)}
                                placeholder="https://www.strava.com/activities/..."
                                className="w-full bg-transparent border-none focus:outline-none text-sm theme-text"
                            />
                        </div>
                    </div>

                    {/* Distance */}
                    <div>
                        <label className="block text-xs font-bold uppercase tracking-wide theme-text-mut mb-2">
                            Distance (km) *
                        </label>
                        <input
                            type="number"
                            value={distanceKm}
                            onChange={(e) => setDistanceKm(e.target.value)}
                            placeholder="6.2"
                            min={0.1}
                            max={300}
                            step={0.1}
                            required
                            className="w-full px-3 py-2 rounded-xl text-sm theme-text focus:outline-none focus:ring-2"
                            style={{
                                backgroundColor: 'var(--bg-input)',
                                border: '1px solid var(--border-subtle)',
                                ['--tw-ring-color' as any]: 'var(--accent)',
                            }}
                        />
                    </div>

                    {/* Duration */}
                    <div>
                        <label className="block text-xs font-bold uppercase tracking-wide theme-text-mut mb-2">
                            Duration *
                        </label>
                        <div className="grid grid-cols-2 gap-3">
                            <div>
                                <input
                                    type="number"
                                    value={minutes}
                                    onChange={(e) => setMinutes(e.target.value)}
                                    placeholder="31"
                                    min={0}
                                    max={1440}
                                    className="w-full px-3 py-2 rounded-xl text-sm theme-text focus:outline-none focus:ring-2"
                                    style={{
                                        backgroundColor: 'var(--bg-input)',
                                        border: '1px solid var(--border-subtle)',
                                        ['--tw-ring-color' as any]: 'var(--accent)',
                                    }}
                                />
                                <p className="text-[10px] theme-text-mut mt-1 uppercase tracking-wider">Minutes</p>
                            </div>
                            <div>
                                <input
                                    type="number"
                                    value={seconds}
                                    onChange={(e) => setSeconds(e.target.value)}
                                    placeholder="0"
                                    min={0}
                                    max={59}
                                    className="w-full px-3 py-2 rounded-xl text-sm theme-text focus:outline-none focus:ring-2"
                                    style={{
                                        backgroundColor: 'var(--bg-input)',
                                        border: '1px solid var(--border-subtle)',
                                        ['--tw-ring-color' as any]: 'var(--accent)',
                                    }}
                                />
                                <p className="text-[10px] theme-text-mut mt-1 uppercase tracking-wider">Seconds</p>
                            </div>
                        </div>
                    </div>

                    {formError && (
                        <div
                            className="text-xs font-medium px-3 py-2 rounded-lg"
                            style={{
                                backgroundColor: 'rgba(239,68,68,0.1)',
                                color: '#EF4444',
                                border: '1px solid rgba(239,68,68,0.3)',
                            }}
                        >
                            {formError}
                        </div>
                    )}
                </form>

                {/* Sticky submit — always visible */}
                <div className="px-6 pt-3 flex-shrink-0" style={{ borderTop: '1px solid var(--border-subtle)', paddingBottom: 'max(1.5rem, env(safe-area-inset-bottom))' }}>
                    <button
                        type="button"
                        onClick={() => formRef.current?.requestSubmit()}
                        disabled={submitMutation.isPending}
                        className="w-full py-3.5 rounded-xl font-extrabold text-sm uppercase tracking-widest text-white transition-all disabled:opacity-60 flex items-center justify-center gap-2"
                        style={{ backgroundColor: 'var(--accent)' }}
                    >
                        {submitMutation.isPending ? (
                            <>
                                <Loader2 size={16} className="animate-spin" /> Logging...
                            </>
                        ) : (
                            '🔥 Log Run'
                        )}
                    </button>
                </div>
            </div>
        </div>
    );
};
