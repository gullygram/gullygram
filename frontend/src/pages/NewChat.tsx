// ARCHIVED 2026-05-18: chat surface removed in favor of WhatsApp.
// Backend still live; revive routes in App.tsx + Messages tab in BottomNav.tsx to bring back.
import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Send, Loader } from 'lucide-react';
import { peopleService } from '@/services/relationshipService';
import { messageService } from '@/services/messageService';
import { useWebSocket } from '@/hooks/useWebSocket';
import { useThemeStore } from '@/store/themeStore';

export const NewChat: React.FC = () => {
    const { userId } = useParams<{ userId: string }>();
    const navigate = useNavigate();
    const { theme } = useThemeStore();
    const isDark = theme === 'dark';
    const [messageText, setMessageText] = useState('');
    const { sendMessage } = useWebSocket();
    const [isSending, setIsSending] = useState(false);
    const [sendError, setSendError] = useState<string | null>(null);

    // Check for existing conversation — if found, redirect immediately
    const { data: conversations } = useQuery({
        queryKey: ['conversations'],
        queryFn: () => messageService.getConversations(),
        staleTime: 0,
    });

    useEffect(() => {
        if (conversations && userId) {
            const existing = conversations.find(c => c.otherUser?.userId === userId);
            if (existing) {
                navigate(`/messages/${existing.id}`, { replace: true });
            }
        }
    }, [conversations, userId, navigate]);

    // Load the recipient's profile
    const { data: user, isLoading } = useQuery({
        queryKey: ['user-profile', userId],
        queryFn: () => peopleService.getUserProfile(userId!),
        enabled: !!userId,
    });

    const handleSend = async (e: React.FormEvent) => {
        e.preventDefault();
        const content = messageText.trim();
        if (content && !isSending) {
            setIsSending(true);
            setSendError(null);
            const success = sendMessage('/app/chat.send', {
                recipientId: userId,
                content,
            });
            if (success) {
                navigate('/messages', { replace: true });
            } else {
                setSendError('Connection dropped. Please make sure you are online.');
                setIsSending(false);
            }
        }
    };

    if (isLoading) {
        return (
            <div className="min-h-screen flex items-center justify-center" style={{ backgroundColor: 'var(--bg-base)' }}>
                <Loader className="w-8 h-8 animate-spin" style={{ color: 'var(--accent)' }} />
            </div>
        );
    }

    if (!user) {
        return (
            <div className="min-h-screen flex items-center justify-center" style={{ backgroundColor: 'var(--bg-base)', color: 'var(--text-muted)' }}>
                User not found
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
                <div className="max-w-2xl mx-auto px-4 py-3 flex items-center gap-3">
                    <button
                        onClick={() => navigate(-1)}
                        className="hover:opacity-70 transition-opacity shrink-0"
                        style={{ color: 'var(--text-muted)' }}
                    >
                        <ArrowLeft className="w-6 h-6" />
                    </button>

                    <div className="flex items-center gap-3">
                        {user.avatarUrl ? (
                            <img
                                src={user.avatarUrl}
                                alt={user.alias}
                                className="w-10 h-10 rounded-full object-cover shrink-0"
                            />
                        ) : (
                            <div
                                className="w-10 h-10 rounded-full flex items-center justify-center font-bold text-base shrink-0"
                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)' }}
                            >
                                {user.alias[0]?.toUpperCase()}
                            </div>
                        )}
                        <div>
                            <h1 className="text-base font-bold" style={{ color: 'var(--text-primary)' }}>
                                {user.alias}
                            </h1>
                            <span className="text-[10px]" style={{ color: 'var(--text-muted)' }}>
                                New conversation
                            </span>
                        </div>
                    </div>
                </div>
            </div>

            {/* ── Empty State ── */}
            <div className="flex-1 flex flex-col items-center justify-center max-w-2xl mx-auto w-full px-4 py-12">
                <div
                    className="text-center p-8 rounded-xl w-full max-w-sm"
                    style={{ border: '1px dashed var(--border-subtle)' }}
                >
                    <p className="text-base font-semibold mb-1" style={{ color: 'var(--text-primary)' }}>
                        Start a conversation with {user.alias}
                    </p>
                    <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
                        Send your first message below.
                    </p>
                </div>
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
                            autoFocus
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
                    {sendError && (
                        <p className="mt-2 text-sm text-center" style={{ color: '#f87171' }}>
                            {sendError}
                        </p>
                    )}
                </form>
            </div>
        </div>
    );
};
