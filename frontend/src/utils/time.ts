const IST_OFFSET_MS = 5.5 * 60 * 60 * 1000;

/** Ensure an ISO string is treated as UTC (backend omits Z). */
const asUTC = (iso: string) =>
    iso.endsWith('Z') || /[+-]\d{2}:\d{2}$/.test(iso) ? iso : iso + 'Z';

/** Shift a UTC ISO string into IST for use with date-fns format() */
export const toIST = (iso: string): Date =>
    new Date(new Date(iso).getTime() + IST_OFFSET_MS);

export const fmtTimeIST = (iso?: string): string => {
    if (!iso) return '';
    try {
        return new Date(asUTC(iso)).toLocaleTimeString('en-IN', {
            timeZone: 'Asia/Kolkata',
            hour: '2-digit',
            minute: '2-digit',
            hour12: true,
        });
    } catch {
        return '';
    }
};

export const fmtDateIST = (iso?: string, opts?: Intl.DateTimeFormatOptions): string => {
    if (!iso) return '';
    try {
        return new Date(asUTC(iso)).toLocaleDateString('en-IN', {
            timeZone: 'Asia/Kolkata',
            ...opts,
        });
    } catch {
        return '';
    }
};
