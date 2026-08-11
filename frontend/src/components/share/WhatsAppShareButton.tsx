import React from 'react';
import { MessageCircle } from 'lucide-react';

export type ShareSource =
    | 'broadcast'        // Owner forwarding a Circle broadcast to their WhatsApp group
    | 'rsvp_invite'      // RSVP'd user inviting a friend to a Huddle
    | 'reminder'         // T-2h owner reminder forwarded to the group
    | 'circle_invite';   // Generic Circle invite

/**
 * Build the canonical OG-preview URL for a shared entity. The backend's
 * {@code ShareController} serves this path, returns the OG-preview HTML for
 * WhatsApp's scraper, logs a share_click, then redirects into the SPA.
 *
 * Lives on the API host (Render), not the frontend host (Cloudflare/Vercel),
 * so we strip `/api` off the configured API URL to get the bare host root.
 */
export const buildShareEntityUrl = (entityType: 'circle' | 'huddle', entityId: string): string => {
    const webBase = import.meta.env.VITE_WEB_BASE_URL || window.location.origin;
    const segment = entityType === 'circle' ? 'c' : 'h';
    return `${webBase}/${segment}/${entityId}`;
};

interface Props {
    /** Pre-filled message body. The deeplink URL is appended automatically. */
    text: string;
    /** Canonical URL to share — UTM/ref params get appended before sending. */
    url: string;
    /** Where this share fires from. Survives as `?src=<source>` for attribution. */
    source: ShareSource;
    /** Optional sharer's user id — appended as `?u=` for sharer-level attribution. */
    sharerId?: string;
    /** Visual size. Default 'md'. */
    size?: 'sm' | 'md';
    /** Visible label. Default 'Share to WhatsApp'. */
    label?: string;
    /** Full-width vs auto. Default false. */
    fullWidth?: boolean;
}

// Purple accent matches the app theme (var(--accent) = #8B5CF6). We keep the
// WhatsApp icon for recognition but the colour is the app's, not WhatsApp's,
// so the button reads as a Gullygram action that uses WhatsApp as the channel.

export const WhatsAppShareButton: React.FC<Props> = ({
    text,
    url,
    size = 'md',
    label = 'Share to WhatsApp',
    fullWidth = false,
}) => {
    const handleClick = () => {
        // Use the clean URL (no tracking params) in the visible message text.
        // WhatsApp's bot scrapes this URL to fetch og:image/title/description.
        const message = `${text}\n\n${url}`;
        const waUrl = `https://wa.me/?text=${encodeURIComponent(message)}`;
        window.open(waUrl, '_blank', 'noopener,noreferrer');
    };

    const padding = size === 'sm' ? 'py-2 px-3' : 'py-3 px-4';
    const fontSize = size === 'sm' ? 'text-xs' : 'text-sm';
    const iconSize = size === 'sm' ? 14 : 16;

    return (
        <button
            type="button"
            onClick={handleClick}
            className={`${fullWidth ? 'w-full' : ''} inline-flex items-center justify-center gap-2 ${padding} rounded-xl font-bold ${fontSize} text-white transition-transform hover:scale-[1.02] active:scale-100`}
            style={{
                backgroundColor: 'var(--accent)',
                boxShadow: '0 2px 8px rgba(139, 92, 246, 0.25)',
            }}
        >
            <MessageCircle size={iconSize} />
            <span>{label}</span>
        </button>
    );
};
