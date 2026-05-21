import React, { useRef, useState } from 'react';
import { Share } from '@capacitor/share';
import { Capacitor } from '@capacitor/core';

interface EvidencePostProps {
    circleName: string;
    location: string;
    sessionNumber: number;
    memberCount: number;
    streakDays: number;
    time?: string;
    date?: string;
    members?: string[];
    onClose?: () => void;
}

export const EvidencePost: React.FC<EvidencePostProps> = ({
    circleName,
    location,
    sessionNumber,
    memberCount,
    streakDays,
    time,
    date,
    members = [],
    onClose,
}) => {
    const cardRef = useRef<HTMLDivElement>(null);
    const [sharing, setSharing] = useState(false);
    const [copied, setCopied] = useState(false);

    const now = new Date();
    const displayTime = time || now.toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit', hour12: true });
    const displayDate = date || now.toLocaleDateString('en-IN', { timeZone: 'Asia/Kolkata', day: 'numeric', month: 'short', year: 'numeric' });

    const shareText = `🔥 ${circleName}\n📍 ${location} • ${displayTime}\n👟 Session #${sessionNumber} — ${memberCount} warriors showed up\n🔥 Streak: Day ${streakDays}\n\nJoin us on GullyGram 💪\n#GullyGram #${circleName.replace(/\s/g, '')}`;

    const handleShare = async () => {
        setSharing(true);
        try {
            if (Capacitor.isNativePlatform()) {
                await Share.share({ text: shareText, dialogTitle: 'Share your session' });
            } else {
                await navigator.clipboard.writeText(shareText);
                setCopied(true);
                setTimeout(() => setCopied(false), 2500);
            }
        } catch (e) {
            console.error(e);
        }
        setSharing(false);
    };

    const visibleMembers = members.slice(0, 3);
    const extraCount = memberCount - visibleMembers.length;

    return (
        <div style={styles.overlay}>
            <div style={styles.sheet}>

                {/* Close */}
                {onClose && (
                    <button onClick={onClose} style={styles.closeBtn}>✕</button>
                )}

                {/* THE CARD */}
                <div ref={cardRef} style={styles.card}>

                    {/* Noise grain overlay */}
                    <div style={styles.grain} />

                    {/* Top badge */}
                    <div style={styles.topRow}>
                        <div style={styles.gBadge}>
                            <span style={styles.gLetter}>G</span>
                            <span style={styles.gText}>GullyGram</span>
                        </div>
                        <div style={styles.sessionBadge}>
                            SESSION #{sessionNumber}
                        </div>
                    </div>

                    {/* Circle name — massive */}
                    <div style={styles.circleName}>{circleName}</div>

                    {/* Flame streak */}
                    <div style={styles.streakRow}>
                        {Array.from({ length: Math.min(streakDays, 7) }).map((_, i) => (
                            <span key={i} style={{ fontSize: 22, marginRight: 2 }}>🔥</span>
                        ))}
                        {streakDays > 7 && <span style={styles.streakExtra}>+{streakDays - 7}</span>}
                    </div>
                    <div style={styles.streakLabel}>DAY {streakDays} STREAK</div>

                    {/* Divider */}
                    <div style={styles.divider} />

                    {/* Stats row */}
                    <div style={styles.statsRow}>
                        <div style={styles.statBlock}>
                            <span style={styles.statIcon}>📍</span>
                            <span style={styles.statValue}>{location}</span>
                        </div>
                        <div style={styles.statBlock}>
                            <span style={styles.statIcon}>⏰</span>
                            <span style={styles.statValue}>{displayTime}</span>
                        </div>
                        <div style={styles.statBlock}>
                            <span style={styles.statIcon}>👟</span>
                            <span style={styles.statValue}>{memberCount} warriors</span>
                        </div>
                        <div style={styles.statBlock}>
                            <span style={styles.statIcon}>📅</span>
                            <span style={styles.statValue}>{displayDate}</span>
                        </div>
                    </div>

                    {/* Divider */}
                    <div style={styles.divider} />

                    {/* Members */}
                    {visibleMembers.length > 0 && (
                        <div style={styles.membersRow}>
                            {visibleMembers.map((m, i) => (
                                <div key={i} style={{ ...styles.memberChip, animationDelay: `${i * 0.1}s` }}>
                                    {m}
                                </div>
                            ))}
                            {extraCount > 0 && (
                                <div style={styles.memberChipExtra}>+{extraCount} more</div>
                            )}
                        </div>
                    )}

                    {/* Bottom tagline */}
                    <div style={styles.tagline}>STILL GOING. STILL SHOWING UP.</div>

                    {/* Hash tags */}
                    <div style={styles.hashtags}>
                        #{circleName.replace(/\s/g, '')} &nbsp;#GullyGram &nbsp;#Whitefield
                    </div>
                </div>

                {/* Share buttons */}
                <div style={styles.actions}>
                    <button onClick={handleShare} style={styles.shareBtn} disabled={sharing}>
                        {sharing ? '...' : copied ? '✅ Copied!' : '📤 Share to WhatsApp / Insta'}
                    </button>
                    <p style={styles.hint}>
                        {Capacitor.isNativePlatform()
                            ? 'Opens native share sheet'
                            : 'Copies text — paste in WhatsApp or Instagram'}
                    </p>
                </div>

            </div>
        </div>
    );
};

const styles: Record<string, React.CSSProperties> = {
    overlay: {
        position: 'fixed', inset: 0,
        background: 'rgba(0,0,0,0.85)',
        display: 'flex', alignItems: 'flex-end', justifyContent: 'center',
        zIndex: 1000,
        backdropFilter: 'blur(6px)',
    },
    sheet: {
        width: '100%', maxWidth: 480,
        background: '#0f0f0f',
        borderRadius: '24px 24px 0 0',
        padding: '24px 20px 40px',
        position: 'relative',
    },
    closeBtn: {
        position: 'absolute', top: 16, right: 20,
        background: 'rgba(255,255,255,0.1)',
        border: 'none', color: '#fff',
        width: 32, height: 32, borderRadius: '50%',
        cursor: 'pointer', fontSize: 14,
        display: 'flex', alignItems: 'center', justifyContent: 'center',
    },

    // CARD
    card: {
        background: 'linear-gradient(145deg, #0d0020 0%, #1a0533 40%, #0a0a0a 100%)',
        borderRadius: 20,
        padding: '28px 24px 24px',
        position: 'relative',
        overflow: 'hidden',
        border: '1px solid rgba(255,100,0,0.2)',
        boxShadow: '0 0 60px rgba(255,80,0,0.15), inset 0 1px 0 rgba(255,255,255,0.05)',
    },
    grain: {
        position: 'absolute', inset: 0,
        backgroundImage: `url("data:image/svg+xml,%3Csvg viewBox='0 0 256 256' xmlns='http://www.w3.org/2000/svg'%3E%3Cfilter id='noise'%3E%3CfeTurbulence type='fractalNoise' baseFrequency='0.9' numOctaves='4' stitchTiles='stitch'/%3E%3C/filter%3E%3Crect width='100%25' height='100%25' filter='url(%23noise)' opacity='0.04'/%3E%3C/svg%3E")`,
        opacity: 0.4, pointerEvents: 'none', zIndex: 0,
    },

    topRow: {
        display: 'flex', justifyContent: 'space-between', alignItems: 'center',
        marginBottom: 20, position: 'relative', zIndex: 1,
    },
    gBadge: {
        display: 'flex', alignItems: 'center', gap: 6,
    },
    gLetter: {
        background: 'linear-gradient(135deg, #FF6B00, #FF3D00)',
        color: '#fff',
        width: 28, height: 28, borderRadius: 8,
        display: 'flex', alignItems: 'center', justifyContent: 'center',
        fontWeight: 900, fontSize: 14,
        fontFamily: 'Georgia, serif',
    },
    gText: {
        color: 'rgba(255,255,255,0.5)',
        fontSize: 12, fontWeight: 600,
        letterSpacing: 1,
        textTransform: 'uppercase',
    },
    sessionBadge: {
        background: 'rgba(255,107,0,0.15)',
        border: '1px solid rgba(255,107,0,0.4)',
        color: '#FF6B00',
        fontSize: 10, fontWeight: 800,
        letterSpacing: 2,
        padding: '4px 10px', borderRadius: 20,
        textTransform: 'uppercase',
    },

    circleName: {
        fontSize: 32, fontWeight: 900,
        color: '#ffffff',
        lineHeight: 1.1,
        marginBottom: 16,
        fontFamily: 'Georgia, "Times New Roman", serif',
        letterSpacing: -0.5,
        position: 'relative', zIndex: 1,
        textShadow: '0 0 40px rgba(255,107,0,0.3)',
    },

    streakRow: {
        display: 'flex', alignItems: 'center',
        marginBottom: 4, position: 'relative', zIndex: 1,
    },
    streakExtra: {
        color: '#FF6B00', fontWeight: 800, fontSize: 16, marginLeft: 4,
    },
    streakLabel: {
        color: '#FF6B00',
        fontSize: 11, fontWeight: 800,
        letterSpacing: 3,
        textTransform: 'uppercase',
        marginBottom: 20,
        position: 'relative', zIndex: 1,
    },

    divider: {
        height: 1,
        background: 'linear-gradient(90deg, transparent, rgba(255,107,0,0.3), transparent)',
        marginBottom: 20,
        position: 'relative', zIndex: 1,
    },

    statsRow: {
        display: 'grid', gridTemplateColumns: '1fr 1fr',
        gap: 12, marginBottom: 20,
        position: 'relative', zIndex: 1,
    },
    statBlock: {
        background: 'rgba(255,255,255,0.04)',
        border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 12,
        padding: '10px 12px',
        display: 'flex', alignItems: 'center', gap: 8,
    },
    statIcon: { fontSize: 16 },
    statValue: {
        color: '#fff', fontSize: 12, fontWeight: 600,
        lineHeight: 1.3,
    },

    membersRow: {
        display: 'flex', flexWrap: 'wrap', gap: 8,
        marginBottom: 20, position: 'relative', zIndex: 1,
    },
    memberChip: {
        background: 'rgba(255,107,0,0.12)',
        border: '1px solid rgba(255,107,0,0.25)',
        color: '#FFB380',
        fontSize: 12, fontWeight: 600,
        padding: '5px 12px', borderRadius: 20,
    },
    memberChipExtra: {
        background: 'rgba(255,255,255,0.06)',
        color: 'rgba(255,255,255,0.4)',
        fontSize: 12, fontWeight: 600,
        padding: '5px 12px', borderRadius: 20,
    },

    tagline: {
        color: 'rgba(255,255,255,0.2)',
        fontSize: 9, fontWeight: 800,
        letterSpacing: 4,
        textTransform: 'uppercase',
        marginBottom: 8,
        position: 'relative', zIndex: 1,
    },
    hashtags: {
        color: 'rgba(255,107,0,0.5)',
        fontSize: 11,
        position: 'relative', zIndex: 1,
    },

    // ACTIONS
    actions: {
        marginTop: 20,
        display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8,
    },
    shareBtn: {
        width: '100%',
        background: 'linear-gradient(135deg, #FF6B00, #FF3D00)',
        border: 'none', borderRadius: 14,
        color: '#fff', fontSize: 16, fontWeight: 700,
        padding: '16px',
        cursor: 'pointer',
        letterSpacing: 0.5,
        boxShadow: '0 8px 24px rgba(255,80,0,0.35)',
    },
    hint: {
        color: 'rgba(255,255,255,0.3)',
        fontSize: 11, textAlign: 'center', margin: 0,
    },
};
