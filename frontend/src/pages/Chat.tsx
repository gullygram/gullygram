import React, { useState, useEffect, useRef } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Send, Loader } from 'lucide-react';
import { format, isToday, isYesterday, isSameDay } from 'date-fns';
import { messageService } from '@/services/messageService';
import { useWebSocket } from '@/hooks/useWebSocket';
import { useMessageStore } from '@/store/messageStore';
import { useThemeStore } from '@/store/themeStore';

export const Chat: React.FC = () => {
    const { conversationId } = useParams<{ conversationId: string }>();
    const navigate = useNavigate();
    const messagesEndRef = useRef<HTMLDivElement>(null);
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';

    const [messageText, setMessageText] = useState('');
    const { sendMessage } = useWebSocket();
    const {
        activeMessages,
        setActiveMessages,
        setActiveConversation,
        markConversationAsRead,
    } = useMessageStore();

    const { data: conversation, isLoading } = useQuery({
        queryKey: ['conversation', conversationId],
        queryFn: async () => {
            const data = await messageService.getConversationDetails(conversationId!);
            const mappedMessages = data.messages.map(m => ({
                id: m.id,
                conversationId: m.conversationId,
                senderId: m.senderId,
                content: m.content,
                readAt: m.readAt,
                createdAt: m.createdAt,
                isMine: m.isMine,
            }));
            // Reverse: backend returns newest-first (DESC), chat needs oldest-first
            setActiveMessages([...mappedMessages].reverse());
            return data;
        },
        enabled: !!conversationId,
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
            const success = sendMessage('/app/chat.send', {
                recipientId: conversation.otherUser.userId,
                content,
            });
            if (success) setMessageText('');
            setIsSending(false);
        }
    };

    useEffect(() => {
        messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }, [activeMessages]);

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

    return (
        <div className="min-h-screen flex flex-col" style={{ backgroundColor: 'var(--bg-base)' }}>
            {/* ── Header ── */}
            <div
                className="sticky top-0 z-20"
                style={{ backgroundColor: 'var(--bg-surface)', borderBottom: '1px solid var(--border-subtle)' }}
            >
                <div className="max-w-2xl mx-auto px-4 pb-3 flex items-center gap-3" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.75rem)' }}>
                    <button
                        onClick={() => navigate('/messages')}
                        className="hover:opacity-70 transition-opacity shrink-0"
                        style={{ color: 'var(--text-muted)' }}
                    >
                        <ArrowLeft className="w-6 h-6" />
                    </button>

                    <div
                        className="flex items-center gap-3 cursor-pointer"
                        onClick={() => navigate(`/user/${conversation.otherUser.userId}`)}
                    >
                        {conversation.otherUser.avatarUrl ? (
                            <img
                                src={conversation.otherUser.avatarUrl}
                                alt={conversation.otherUser.alias}
                                className="w-10 h-10 rounded-full object-cover shrink-0"
                            />
                        ) : (
                            <div
                                className="w-10 h-10 rounded-full flex items-center justify-center font-bold text-base shrink-0"
                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                            >
                                {conversation.otherUser.alias[0]?.toUpperCase()}
                            </div>
                        )}
                        <div>
                            <h1 className="text-base font-bold leading-tight" style={{ color: 'var(--text-primary)' }}>
                                {conversation.otherUser.alias}
                            </h1>
                            {(() => {
                                const lastActive = (conversation.otherUser as any).lastActiveAt;
                                if (!lastActive) return (
                                    <span className="text-[10px]" style={{ color: 'var(--text-muted)' }}>tap to view profile</span>
                                );
                                const raw = lastActive as string;
                                const t = new Date(raw.includes('Z') || raw.includes('+') ? raw : raw + 'Z');
                                const diffMs = Date.now() - t.getTime();
                                const diffMin = Math.floor(diffMs / 60000);
                                const isOnline = diffMin < 2;
                                const label = isOnline ? 'Online' : diffMin < 60 ? `Active ${diffMin}m ago` : diffMin < 1440 ? `Active ${Math.floor(diffMin / 60)}h ago` : `Active ${Math.floor(diffMin / 1440)}d ago`;
                                return (
                                    <span className="text-[10px] font-semibold flex items-center gap-1" style={{ color: isOnline ? '#22c55e' : 'var(--text-muted)' }}>
                                        {isOnline && <span className="w-1.5 h-1.5 rounded-full bg-green-500 inline-block" />}
                                        {label}
                                    </span>
                                );
                            })()}
                        </div>
                    </div>
                </div>
            </div>

            {/* ── Messages ── */}
            <div className="flex-1 overflow-y-auto max-w-2xl mx-auto w-full px-4 py-4">
                {activeMessages.length > 0 ? (
                    activeMessages.map((message, index) => {
                        const prev = activeMessages[index - 1];
                        const showDateSep =
                            !prev || !isSameDay(new Date(message.createdAt), new Date(prev.createdAt));
                        return (
                            <React.Fragment key={message.id}>
                                {showDateSep && <DateSeparator date={message.createdAt} />}
                                <MessageBubble message={message} isDark={isDark} />
                            </React.Fragment>
                        );
                    })
                ) : (
                    <div
                        className="text-center py-12 rounded-xl mt-6"
                        style={{ border: '1px dashed var(--border-subtle)' }}
                    >
                        <p className="text-sm font-medium" style={{ color: 'var(--text-muted)' }}>
                            Say something nice 👋
                        </p>
                    </div>
                )}
                <div ref={messagesEndRef} className="h-4" />
            </div>

            {/* ── Input ── */}
            <div
                className="sticky bottom-0 z-20 pb-safe"
                style={{ backgroundColor: 'var(--bg-surface)', borderTop: '1px solid var(--border-subtle)' }}
            >
                <form onSubmit={handleSend} className="max-w-2xl mx-auto px-4 py-3">
                    <div className="flex gap-2 items-center">
                        <input
                            type="text"
                            value={messageText}
                            onChange={(e) => setMessageText(e.target.value)}
                            placeholder="Message..."
                            maxLength={2000}
                            className="flex-1 px-4 py-3 rounded-2xl text-sm focus:outline-none transition-all"
                            style={{
                                backgroundColor: isDark ? 'rgba(255,255,255,0.06)' : 'var(--bg-hover)',
                                color: 'var(--text-primary)',
                                border: '1px solid var(--border-subtle)',
                            }}
                        />
                        <button
                            type="submit"
                            disabled={!messageText.trim() || isSending}
                            className="w-11 h-11 rounded-full flex items-center justify-center transition-all disabled:opacity-40 shrink-0"
                            style={{ backgroundColor: 'var(--accent)', color: 'white' }}
                        >
                            <Send className="w-4 h-4 ml-0.5" />
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
};

// ── Date Separator ────────────────────────────────────────────────────────────
const DateSeparator: React.FC<{ date: string }> = ({ date }) => {
    const d = new Date(date);
    const label = isToday(d) ? 'Today' : isYesterday(d) ? 'Yesterday' : format(d, 'MMM d, yyyy');
    return (
        <div className="flex items-center gap-3 py-3">
            <div className="flex-1 h-px" style={{ backgroundColor: 'var(--border-subtle)' }} />
            <span className="text-[11px] font-semibold" style={{ color: 'var(--text-muted)' }}>
                {label}
            </span>
            <div className="flex-1 h-px" style={{ backgroundColor: 'var(--border-subtle)' }} />
        </div>
    );
};

// ── Message Bubble ────────────────────────────────────────────────────────────
const MessageBubble: React.FC<{ message: any; isDark: boolean }> = ({ message, isDark }) => {
    // Backend returns naive LocalDateTime (no timezone) stored in UTC on Render.com server
    // Append 'Z' so browser treats it as UTC, then date-fns formats in local IST
    const raw = message.createdAt as string;
    const dateObj = new Date(raw.includes('Z') || raw.includes('+') ? raw : raw + 'Z');
    const time = format(dateObj, 'h:mm a');

    return (
        <div className={`flex w-full mb-1 ${message.isMine ? 'justify-end' : 'justify-start'}`}>
            <div
                className="max-w-[78%] rounded-2xl px-4 py-2.5"
                style={
                    message.isMine
                        ? {
                            backgroundColor: 'var(--accent)',
                            color: 'white',
                            borderBottomRightRadius: '4px',
                        }
                        : {
                            backgroundColor: isDark ? 'rgba(255,255,255,0.07)' : 'var(--bg-surface)',
                            color: 'var(--text-primary)',
                            border: '1px solid var(--border-subtle)',
                            borderBottomLeftRadius: '4px',
                        }
                }
            >
                <p className="break-words text-[15px] leading-relaxed">{message.content}</p>
                <div
                    className="flex items-center justify-end gap-1 text-[10px] mt-1 font-medium"
                    style={{ color: message.isMine ? 'rgba(255,255,255,0.55)' : 'var(--text-muted)' }}
                >
                    <span>{time}</span>
                    {message.isMine && (
                        <span className="font-bold">{message.readAt ? '✓✓' : '✓'}</span>
                    )}
                </div>
            </div>
        </div>
    );
};
