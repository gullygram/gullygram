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

export const Chat: React.FC = () => {
    const { conversationId } = useParams<{ conversationId: string }>();
    const navigate = useNavigate();
    const messagesEndRef = useRef<HTMLDivElement>(null);
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';
    const { userId: currentUserId } = useAuthStore();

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
                // Use backend flag if present; fallback to senderId comparison
                isMine: m.isMine != null ? m.isMine : String(m.senderId) === String(currentUserId),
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
                className="sticky top-0 z-20 backdrop-blur-md"
                style={{ backgroundColor: 'var(--bg-surface)', borderBottom: '1px solid var(--border-subtle)', opacity: 0.98 }}
            >
                <div className="max-w-2xl mx-auto px-4 pb-3 flex items-center gap-3" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.75rem)' }}>
                    <button
                        onClick={() => navigate('/messages')}
                        className="hover:opacity-70 transition-opacity shrink-0 w-10 h-10 flex items-center justify-center rounded-full"
                        style={{ color: 'var(--text-muted)', backgroundColor: 'var(--bg-input)' }}
                    >
                        <ArrowLeft className="w-5 h-5" />
                    </button>

                    <div
                        className="flex items-center gap-3 cursor-pointer flex-1"
                        onClick={() => navigate(`/user/${conversation.otherUser.userId}`)}
                    >
                        <div className="relative">
                            {conversation.otherUser.avatarUrl ? (
                                <img
                                    src={conversation.otherUser.avatarUrl}
                                    alt={conversation.otherUser.alias}
                                    className="w-10 h-10 rounded-full object-cover border border-white/10"
                                />
                            ) : (
                                <div
                                    className="w-10 h-10 rounded-full flex items-center justify-center font-bold text-base"
                                    style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                                >
                                    {conversation.otherUser.alias[0]?.toUpperCase()}
                                </div>
                            )}
                            {(() => {
                                const lastActive = (conversation.otherUser as any).lastActiveAt;
                                if (!lastActive) return null;
                                const t = new Date(lastActive.includes('Z') || lastActive.includes('+') ? lastActive : lastActive + 'Z');
                                const isOnline = (Date.now() - t.getTime()) < 120000;
                                if (isOnline) return <div className="absolute -bottom-0.5 -right-0.5 w-3 h-3 bg-green-500 rounded-full border-2" style={{ borderColor: 'var(--bg-surface)' }} />;
                                return null;
                            })()}
                        </div>
                        <div>
                            <h1 className="text-base font-bold leading-tight" style={{ color: 'var(--text-primary)' }}>
                                {conversation.otherUser.alias}
                            </h1>
                            {(() => {
                                const lastActive = (conversation.otherUser as any).lastActiveAt;
                                if (!lastActive) return (
                                    <span className="text-[10px]" style={{ color: 'var(--text-muted)' }}>tap to view profile</span>
                                );
                                const t = new Date(lastActive.includes('Z') || lastActive.includes('+') ? lastActive : lastActive + 'Z');
                                const diffMs = Date.now() - t.getTime();
                                const diffMin = Math.floor(diffMs / 60000);
                                if (diffMin < 2) return <span className="text-[10px] font-bold text-green-500">Online</span>;
                                const label = diffMin < 60 ? `${diffMin}m ago` : diffMin < 1440 ? `${Math.floor(diffMin / 60)}h ago` : `${Math.floor(diffMin / 1440)}d ago`;
                                return <span className="text-[10px]" style={{ color: 'var(--text-muted)' }}>Active {label}</span>;
                            })()}
                        </div>
                    </div>
                </div>
            </div>

            {/* ── Messages ── */}
            <div className="flex-1 overflow-y-auto max-w-2xl mx-auto w-full px-4 py-6 scroll-smooth">
                {activeMessages.length > 0 ? (
                    activeMessages.map((message, index) => {
                        const prev = activeMessages[index - 1];
                        const showDateSep =
                            !prev || !isSameDay(new Date(message.createdAt.includes('Z') || message.createdAt.includes('+') ? message.createdAt : message.createdAt + 'Z'), 
                                              new Date(prev.createdAt.includes('Z') || prev.createdAt.includes('+') ? prev.createdAt : prev.createdAt + 'Z'));
                        return (
                            <React.Fragment key={message.id}>
                                {showDateSep && <DateSeparator date={message.createdAt} />}
                                <MessageBubble message={message} isDark={isDark} />
                            </React.Fragment>
                        );
                    })
                ) : (
                    <div
                        className="text-center py-12 rounded-xl mt-6 backdrop-blur-sm"
                        style={{ border: '1px dashed var(--border-subtle)', backgroundColor: 'var(--bg-input)' }}
                    >
                        <p className="text-sm font-medium" style={{ color: 'var(--text-muted)' }}>
                            No messages yet. Send a wave! 👋
                        </p>
                    </div>
                )}
                <div ref={messagesEndRef} className="h-4" />
            </div>

            {/* ── Input ── */}
            <div
                className="sticky bottom-0 z-20 pb-safe shadow-2xl"
                style={{ backgroundColor: 'var(--bg-surface)', borderTop: '1px solid var(--border-subtle)' }}
            >
                <form onSubmit={handleSend} className="max-w-2xl mx-auto px-4 py-4">
                    <div className="flex gap-2 items-center bg-input p-1 rounded-3xl" style={{ backgroundColor: isDark ? 'rgba(255,255,255,0.05)' : 'var(--bg-input)' }}>
                        <input
                            type="text"
                            value={messageText}
                            onChange={(e) => setMessageText(e.target.value)}
                            placeholder="Type a message..."
                            maxLength={2000}
                            className="flex-1 px-4 py-2.5 bg-transparent text-sm focus:outline-none"
                            style={{ color: 'var(--text-primary)' }}
                        />
                        <button
                            type="submit"
                            disabled={!messageText.trim() || isSending}
                            className="w-10 h-10 rounded-full flex items-center justify-center transition-all button-press shrink-0 shadow-lg"
                            style={{ 
                                backgroundColor: messageText.trim() ? 'var(--accent)' : 'var(--bg-hover)', 
                                color: messageText.trim() ? 'white' : 'var(--text-muted)' 
                            }}
                        >
                            <Send className="w-4 h-4" />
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
    // Backend returns naive LocalDateTime (UTC). Append 'Z' so browser treats as UTC → displays in local IST.
    const raw = message.createdAt as string;
    const dateObj = new Date(raw.includes('Z') || raw.includes('+') ? raw : raw + 'Z');
    const time = format(dateObj, 'h:mm a');

    const isMine = message.isMine === true;

    return (
        <div className={`flex w-full mb-1 ${isMine ? 'justify-end' : 'justify-start'}`}>
            <div
                className="max-w-[75%] rounded-2xl px-3.5 py-2 shadow-sm"
                style={
                    isMine
                        ? {
                            backgroundColor: 'var(--accent)',
                            color: 'white',
                            borderBottomRightRadius: '4px',
                        }
                        : {
                            backgroundColor: isDark ? 'rgba(255,255,255,0.1)' : 'var(--bg-surface)',
                            color: 'var(--text-primary)',
                            border: '1px solid var(--border-subtle)',
                            borderBottomLeftRadius: '4px',
                        }
                }
            >
                <p className="text-[15px] leading-snug break-words whitespace-pre-wrap">{message.content}</p>
                {/* Timestamp sits naturally below the text — never clipped */}
                <div className={`flex items-center gap-1 mt-0.5 ${isMine ? 'justify-end' : 'justify-start'}`}>
                    <span
                        className="text-[10px]"
                        style={{ color: isMine ? 'rgba(255,255,255,0.75)' : (isDark ? 'rgba(255,255,255,0.45)' : 'rgba(0,0,0,0.4)') }}
                    >
                        {time}
                    </span>
                    {isMine && (
                        <span
                            className="text-[10px]"
                            style={{ color: message.readAt ? 'rgba(255,255,255,0.9)' : 'rgba(255,255,255,0.55)' }}
                        >
                            {message.readAt ? '✓✓' : '✓'}
                        </span>
                    )}
                </div>
            </div>
        </div>
    );
};
