// ARCHIVED 2026-05-18: chat surface removed in favor of WhatsApp.
// Backend still live; revive routes in App.tsx + Messages tab in BottomNav.tsx to bring back.
import React, { useState, useEffect, useRef } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Send, Loader } from 'lucide-react';
import { format, isToday, isYesterday, isSameDay } from 'date-fns';
import { messageService } from '@/services/messageService';
import { useWebSocket } from '@/hooks/useWebSocket';
import { useMessageStore } from '@/store/messageStore';
import { useThemeStore } from '@/store/themeStore';
import { useAuthStore } from '@/store/authStore';

// ── Helpers ───────────────────────────────────────────────────────────────────
function toUTC(raw: string): Date {
    return new Date(raw.includes('Z') || raw.includes('+') ? raw : raw + 'Z');
}

function presenceLabel(lastActiveAt: string | undefined): { isOnline: boolean; label: string } {
    if (!lastActiveAt) return { isOnline: false, label: '' };
    const diffMin = Math.floor((Date.now() - toUTC(lastActiveAt).getTime()) / 60000);
    if (diffMin < 2)    return { isOnline: true,  label: 'Online' };
    if (diffMin < 60)   return { isOnline: false, label: `Active ${diffMin}m ago` };
    if (diffMin < 1440) return { isOnline: false, label: `Active ${Math.floor(diffMin / 60)}h ago` };
    return { isOnline: false, label: `Active ${Math.floor(diffMin / 1440)}d ago` };
}

// ── Chat page ─────────────────────────────────────────────────────────────────
export const Chat: React.FC = () => {
    const { conversationId } = useParams<{ conversationId: string }>();
    const navigate = useNavigate();
    const messagesEndRef = useRef<HTMLDivElement>(null);
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';
    const { userId: currentUserId } = useAuthStore();

    const [messageText, setMessageText] = useState('');
    const { sendMessage } = useWebSocket();
    const { activeMessages, setActiveMessages, setActiveConversation, markConversationAsRead } = useMessageStore();

    const { data: conversation, isLoading } = useQuery({
        // Include currentUserId in key — if auth loads after mount, this re-runs with correct userId
        queryKey: ['conversation', conversationId, currentUserId],
        queryFn: async () => {
            const data = await messageService.getConversationDetails(conversationId!);
            const mapped = data.messages.map(m => ({
                id: m.id,
                conversationId: m.conversationId,
                senderId: m.senderId,
                content: m.content,
                readAt: m.readAt,
                createdAt: m.createdAt,
                // Store both the backend flag AND senderId so render-time can recompute if needed
                isMine: (m.isMine != null ? m.isMine : (m as any).mine != null ? (m as any).mine : false)
                    || String(m.senderId) === String(currentUserId),
            }));
            setActiveMessages([...mapped].reverse());
            return data;
        },
        enabled: !!conversationId && !!currentUserId,
        refetchOnWindowFocus: false,
    });

    useEffect(() => {
        if (conversationId) {
            setActiveConversation(conversationId);
            markConversationAsRead(conversationId);
            messageService.markAsRead(conversationId);
        }
        return () => { setActiveConversation(null); };
    }, [conversationId, setActiveConversation, markConversationAsRead]);

    const [isSending, setIsSending] = useState(false);
    const handleSend = async (e: React.FormEvent) => {
        e.preventDefault();
        const content = messageText.trim();
        if (content && !isSending && conversation) {
            setIsSending(true);
            const ok = sendMessage('/app/chat.send', { recipientId: conversation.otherUser.userId, content });
            if (ok) setMessageText('');
            setIsSending(false);
        }
    };

    useEffect(() => {
        messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }, [activeMessages]);

    // ── presence ──
    const otherUser = conversation?.otherUser as any;
    const { isOnline, label: presenceTxt } = presenceLabel(otherUser?.lastActiveAt);

    if (isLoading) {
        return (
            <div className="min-h-screen flex items-center justify-center" style={{ backgroundColor: 'var(--bg-base)' }}>
                <Loader className="w-8 h-8 animate-spin" style={{ color: 'var(--accent)' }} />
            </div>
        );
    }

    if (!conversation) {
        return (
            <div className="min-h-screen flex items-center justify-center" style={{ backgroundColor: 'var(--bg-base)', color: 'var(--text-muted)' }}>
                Conversation not found
            </div>
        );
    }

    // Glass tints per theme
    const glassBg  = isDark ? 'rgba(10, 10, 18, 0.72)' : 'rgba(255, 255, 255, 0.82)';
    const inputBg  = isDark ? 'rgba(255,255,255,0.06)'  : 'rgba(59, 130, 246, 0.06)';
    const inputBorder = isDark ? '1px solid rgba(255,255,255,0.10)' : '1px solid rgba(59,130,246,0.18)';

    return (
        <div className="min-h-screen flex flex-col" style={{ backgroundColor: 'var(--bg-base)' }}>

            {/* ── Glassmorphism Header ── */}
            <div
                className="sticky top-0 z-20"
                style={{
                    backdropFilter: 'blur(20px) saturate(180%)',
                    WebkitBackdropFilter: 'blur(20px) saturate(180%)',
                    backgroundColor: glassBg,
                    borderBottom: isDark
                        ? '1px solid rgba(255,255,255,0.07)'
                        : '1px solid rgba(59,130,246,0.12)',
                    boxShadow: isDark
                        ? '0 4px 24px rgba(0,0,0,0.45)'
                        : '0 2px 16px rgba(59,130,246,0.08)',
                }}
            >
                <div
                    className="max-w-2xl mx-auto px-4 pb-3 flex items-center gap-3"
                    style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.75rem)' }}
                >
                    {/* Back button */}
                    <button
                        onClick={() => navigate('/messages')}
                        className="shrink-0 w-9 h-9 flex items-center justify-center rounded-full transition-all active:scale-90"
                        style={{
                            backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : 'rgba(59,130,246,0.08)',
                            color: 'var(--text-secondary)',
                        }}
                    >
                        <ArrowLeft className="w-[18px] h-[18px]" />
                    </button>

                    {/* Avatar + name row */}
                    <div
                        className="flex items-center gap-3 cursor-pointer flex-1 min-w-0"
                        onClick={() => navigate(`/user/${conversation.otherUser.userId}`)}
                    >
                        {/* Avatar with online ring */}
                        <div className="relative shrink-0">
                            <div
                                className="rounded-full p-[2px]"
                                style={{
                                    background: isOnline
                                        ? 'linear-gradient(135deg, #22c55e, #16a34a)'
                                        : isDark ? 'rgba(255,255,255,0.12)' : 'rgba(59,130,246,0.15)',
                                }}
                            >
                                {conversation.otherUser.avatarUrl ? (
                                    <img
                                        src={conversation.otherUser.avatarUrl}
                                        alt={conversation.otherUser.alias}
                                        className="w-9 h-9 rounded-full object-cover block"
                                        style={{ border: `2px solid ${isDark ? '#0a0a12' : '#fff'}` }}
                                    />
                                ) : (
                                    <div
                                        className="w-9 h-9 rounded-full flex items-center justify-center font-bold text-sm"
                                        style={{
                                            backgroundColor: 'var(--badge-bg)',
                                            color: 'var(--accent)',
                                            border: `2px solid ${isDark ? '#0a0a12' : '#fff'}`,
                                        }}
                                    >
                                        {conversation.otherUser.alias[0]?.toUpperCase()}
                                    </div>
                                )}
                            </div>
                        </div>

                        {/* Name + presence */}
                        <div className="min-w-0">
                            <h1 className="text-[15px] font-bold leading-tight truncate" style={{ color: 'var(--text-primary)' }}>
                                {conversation.otherUser.alias}
                            </h1>
                            <div className="flex items-center gap-1 mt-[1px]">
                                {isOnline && (
                                    <span className="w-1.5 h-1.5 rounded-full bg-green-500 inline-block" />
                                )}
                                <span
                                    className="text-[11px] font-medium"
                                    style={{ color: isOnline ? '#22c55e' : 'var(--text-muted)' }}
                                >
                                    {presenceTxt || 'tap to view profile'}
                                </span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            {/* ── Messages area ── */}
            <div className="flex-1 overflow-y-auto max-w-2xl mx-auto w-full px-4 py-4 scroll-smooth">
                {activeMessages.length > 0 ? (
                    activeMessages.map((message, index) => {
                        const prev = activeMessages[index - 1];
                        const showDateSep = !prev || !isSameDay(toUTC(message.createdAt), toUTC(prev.createdAt));
                        return (
                            <React.Fragment key={message.id}>
                                {showDateSep && <DateSeparator date={message.createdAt} isDark={isDark} />}
                                <MessageBubble message={message} isDark={isDark} currentUserId={currentUserId} />
                            </React.Fragment>
                        );
                    })
                ) : (
                    <div
                        className="flex flex-col items-center justify-center gap-2 py-16 mt-6 rounded-2xl"
                        style={{
                            border: `1px dashed ${isDark ? 'rgba(255,255,255,0.1)' : 'rgba(59,130,246,0.2)'}`,
                            backgroundColor: isDark ? 'rgba(255,255,255,0.02)' : 'rgba(59,130,246,0.03)',
                        }}
                    >
                        <span className="text-3xl">👋</span>
                        <p className="text-sm font-medium" style={{ color: 'var(--text-muted)' }}>
                            No messages yet. Say hello!
                        </p>
                    </div>
                )}
                <div ref={messagesEndRef} className="h-2" />
            </div>

            {/* ── Glassmorphism Input bar ── */}
            <div
                className="sticky bottom-0 z-20"
                style={{
                    backdropFilter: 'blur(20px) saturate(180%)',
                    WebkitBackdropFilter: 'blur(20px) saturate(180%)',
                    backgroundColor: glassBg,
                    borderTop: isDark
                        ? '1px solid rgba(255,255,255,0.07)'
                        : '1px solid rgba(59,130,246,0.12)',
                }}
            >
                <form onSubmit={handleSend} className="max-w-2xl mx-auto px-4 py-3 pb-[calc(0.75rem+env(safe-area-inset-bottom,0px))]">
                    <div
                        className="flex items-center gap-2 rounded-3xl px-2 py-1.5 transition-all"
                        style={{
                            backgroundColor: inputBg,
                            border: inputBorder,
                            boxShadow: isDark
                                ? '0 2px 12px rgba(0,0,0,0.3), inset 0 1px 0 rgba(255,255,255,0.04)'
                                : '0 2px 12px rgba(59,130,246,0.08), inset 0 1px 0 rgba(255,255,255,0.8)',
                        }}
                    >
                        <input
                            type="text"
                            value={messageText}
                            onChange={(e) => setMessageText(e.target.value)}
                            placeholder="Type a message…"
                            maxLength={2000}
                            className="flex-1 px-3 py-2 bg-transparent text-[14px] focus:outline-none placeholder:opacity-50"
                            style={{ color: 'var(--text-primary)' }}
                        />
                        <button
                            type="submit"
                            disabled={!messageText.trim() || isSending}
                            className="shrink-0 w-9 h-9 rounded-full flex items-center justify-center transition-all active:scale-90 disabled:opacity-40"
                            style={{
                                background: messageText.trim()
                                    ? `linear-gradient(135deg, var(--accent), var(--accent-hover))`
                                    : isDark ? 'rgba(255,255,255,0.07)' : 'rgba(59,130,246,0.08)',
                                color: messageText.trim() ? '#fff' : 'var(--text-muted)',
                                boxShadow: messageText.trim()
                                    ? '0 4px 12px rgba(var(--accent-rgb, 139,92,246), 0.4)'
                                    : 'none',
                            }}
                        >
                            <Send className="w-[15px] h-[15px]" />
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
};

// ── Date Separator ────────────────────────────────────────────────────────────
const DateSeparator: React.FC<{ date: string; isDark: boolean }> = ({ date, isDark }) => {
    const d = toUTC(date);
    const label = isToday(d) ? 'Today' : isYesterday(d) ? 'Yesterday' : format(d, 'MMM d, yyyy');
    return (
        <div className="flex items-center gap-3 py-4">
            <div className="flex-1 h-px" style={{ backgroundColor: isDark ? 'rgba(255,255,255,0.07)' : 'rgba(59,130,246,0.12)' }} />
            <span
                className="text-[10px] font-semibold tracking-wider uppercase px-2 py-0.5 rounded-full"
                style={{
                    color: 'var(--text-muted)',
                    backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(59,130,246,0.07)',
                }}
            >
                {label}
            </span>
            <div className="flex-1 h-px" style={{ backgroundColor: isDark ? 'rgba(255,255,255,0.07)' : 'rgba(59,130,246,0.12)' }} />
        </div>
    );
};

// ── Message Bubble ────────────────────────────────────────────────────────────
const MessageBubble: React.FC<{ message: any; isDark: boolean; currentUserId: string | null }> = ({ message, isDark, currentUserId }) => {
    const dateObj = toUTC(message.createdAt as string);
    const time    = format(dateObj, 'h:mm a');
    // Triple-guard: backend flag → senderId comparison → stored isMine
    // This ensures old cached messages never mis-align even if isMine was stored as null
    const isMine  = message.isMine === true
        || (currentUserId != null && String(message.senderId) === String(currentUserId));

    return (
        <div className={`flex w-full mb-1.5 ${isMine ? 'justify-end' : 'justify-start'}`}>
            <div
                className="max-w-[78%] min-w-[60px] rounded-2xl px-3.5 py-2.5"
                style={
                    isMine
                        ? {
                            background: `linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%)`,
                            color: '#fff',
                            borderBottomRightRadius: '5px',
                            boxShadow: isDark
                                ? '0 2px 12px rgba(139,92,246,0.35)'
                                : '0 2px 12px rgba(59,130,246,0.30)',
                        }
                        : {
                            backgroundColor: isDark ? 'rgba(255,255,255,0.08)' : '#fff',
                            color: 'var(--text-primary)',
                            border: isDark
                                ? '1px solid rgba(255,255,255,0.09)'
                                : '1px solid rgba(59,130,246,0.13)',
                            borderBottomLeftRadius: '5px',
                            boxShadow: isDark
                                ? '0 1px 6px rgba(0,0,0,0.3)'
                                : '0 1px 6px rgba(59,130,246,0.07)',
                        }
                }
            >
                {/* Message text */}
                <p className="text-[15px] leading-snug break-words whitespace-pre-wrap">{message.content}</p>

                {/* Timestamp + read receipt — flows below text, never clips */}
                <div className={`flex items-center gap-1 mt-1 ${isMine ? 'justify-end' : 'justify-start'}`}>
                    <span
                        className="text-[10px] leading-none"
                        style={{
                            color: isMine
                                ? 'rgba(255,255,255,0.65)'
                                : isDark ? 'rgba(255,255,255,0.35)' : 'rgba(0,0,0,0.35)',
                        }}
                    >
                        {time}
                    </span>
                    {isMine && (
                        <span
                            className="text-[11px] leading-none font-bold"
                            style={{
                                color: message.readAt
                                    ? (isDark ? '#a78bfa' : '#3b82f6')
                                    : 'rgba(255,255,255,0.5)',
                            }}
                        >
                            {message.readAt ? '✓✓' : '✓'}
                        </span>
                    )}
                </div>
            </div>
        </div>
    );
};
