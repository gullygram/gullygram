/**
 * UTC offset helper — call this ONLY for server-generated timestamps (createdAt,
 * checkedInAt, etc.) which the backend emits as UTC without the Z suffix.
 * Do NOT use for user-input startTime/endTime, which the frontend sends as IST.
 */
export const asServerUTC = (iso: string): string =>
    iso.endsWith('Z') || /[+-]\d{2}:\d{2}$/.test(iso) ? iso : iso + 'Z';

export const fmtTimeIST = (iso?: string): string => {
    if (!iso) return '';
    try {
        return new Date(iso).toLocaleTimeString('en-IN', {
            timeZone: 'Asia/Kolkata',
            hour: '2-digit',
            minute: '2-digit',
            hour12: true,
        });
    } catch {
        return '';
    }
};

/** "Today · 6:00 AM" / "Tomorrow · 6:00 AM" / "Wed, 17 Jun · 6:00 AM" for an IST start time. */
export const formatNextSession = (iso?: string | null): string => {
    if (!iso) return '';
    try {
        const d = new Date(iso);
        const now = new Date();
        const startOf = (x: Date) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();
        const diffDays = Math.round((startOf(d) - startOf(now)) / 86400000);
        const time = fmtTimeIST(iso);
        const day = diffDays === 0 ? 'Today'
            : diffDays === 1 ? 'Tomorrow'
            : d.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
        return `${day} · ${time}`;
    } catch {
        return '';
    }
};

export const fmtDateIST = (iso?: string, opts?: Intl.DateTimeFormatOptions): string => {
    if (!iso) return '';
    try {
        return new Date(iso).toLocaleDateString('en-IN', {
            timeZone: 'Asia/Kolkata',
            ...opts,
        });
    } catch {
        return '';
    }
};
