// ARCHIVED 2026-05-18: chat surface removed in favor of WhatsApp.
// Backend still live; revive routes in App.tsx + Messages tab in BottomNav.tsx to bring back.
import React, { useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { MessageCircle, Loader } from 'lucide-react';
import { messageService } from '@/services/messageService';
import { Conversation } from '@/store/messageStore';
import { formatDistanceToNow } from 'date-fns';
import { useMessageStore } from '@/store/messageStore';

export const Messages: React.FC = () => {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const userId = searchParams.get('userId');
    const { conversations, setConversations } = useMessageStore();

    const { isLoading } = useQuery({
        queryKey: ['conversations'],
        queryFn: async () => {
            const data = await messageService.getConversations();
            // Map ConversationResponse -> Zustand Conversation format
            const mapped = data.map(conv => ({
                id: conv.id,
                user1Id: userId || '', // We don't have the exact IDs from the view, just use the current user
                user2Id: conv.otherUser.userId,
                lastMessageAt: conv.lastMessageAt,
                createdAt: conv.createdAt,
                otherUserAlias: conv.otherUser.alias,
                otherUserAvatar: conv.otherUser.avatarUrl,
                unreadCount: conv.unreadCount,
                lastMessagePreview: conv.lastMessagePreview || undefined
            }));
            setConversations(mapped);
            return mapped;
        }
    });

    // Handle starting new conversation from user profile
    useEffect(() => {
        if (userId && conversations) {
            // Check if conversation with this user exists
            const existingConv = conversations.find(
                (conv) => conv.user1Id === userId || conv.user2Id === userId
            );

            if (existingConv) {
                // Navigate to existing conversation
                navigate(`/messages/${existingConv.id}`, { replace: true });
            } else {
                // For new conversation, navigate to new chat page
                navigate(`/messages/new/${userId}`, { replace: true });
            }
        }
    }, [userId, conversations, navigate]);

    if (isLoading) {
        return (
            <div className="min-h-screen theme-bg flex items-center justify-center">
                <Loader className="w-8 h-8 animate-spin" style={{ color: 'var(--accent)' }} />
            </div>
        );
    }

    return (
        <div className="min-h-screen theme-bg theme-text pb-20">
            {/* Main Content Area */}
            <main className="max-w-2xl mx-auto px-4 pb-10" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.5rem)' }}>
                {/* Header */}
                <div className="mb-6">
                    <h1 className="text-2xl font-extrabold text-transparent bg-clip-text bg-gradient-to-r from-blue-400 to-purple-500 tracking-tight">Messages</h1>
                </div>

                {/* Conversation List */}
                <div className="space-y-3">
                    {conversations && conversations.length > 0 ? (
                        conversations.map((conv) => (
                            <ConversationCard
                                key={conv.id}
                                conversation={conv}
                                onClick={() => navigate(`/messages/${conv.id}`)}
                            />
                        ))
                    ) : (
                        <div className="text-center py-12 border border-dashed rounded-xl mt-4 theme-border" style={{ borderColor: 'var(--border-subtle)' }}>
                            <MessageCircle className="w-16 h-16 mx-auto mb-4 theme-text-mut" />
                            <p className="theme-text font-semibold mb-2">No Comm Channels Open</p>
                            <p className="text-sm theme-text-sec max-w-xs mx-auto">
                                Send a secure transmission to another operator to coordinate.
                            </p>
                        </div>
                    )}
                </div>
            </main>
        </div>
    );
};

interface ConversationCardProps {
    conversation: Conversation;
    onClick: () => void;
}

const ConversationCard: React.FC<ConversationCardProps> = ({ conversation, onClick }) => {
    const timeAgo = conversation.lastMessageAt
        ? formatDistanceToNow(new Date(conversation.lastMessageAt), { addSuffix: true })
        : '';

    return (
        <div
            onClick={onClick}
            className="rounded-xl theme-card theme-hover transition-all cursor-pointer p-4 group"
            style={{ border: '1px solid var(--border-subtle)' }}
        >
            <div className="flex items-center gap-4">
                {/* Avatar */}
                {conversation.otherUserAvatar ? (
                    <img
                        src={conversation.otherUserAvatar}
                        alt={conversation.otherUserAlias}
                        className="w-12 h-12 rounded-full object-cover transition-all"
                    />
                ) : (
                    <div
                        className="w-12 h-12 rounded-full flex items-center justify-center font-bold text-lg"
                        style={{ background: 'var(--badge-bg)', color: 'var(--text-primary)' }}
                    >
                        {conversation.otherUserAlias[0]?.toUpperCase()}
                    </div>
                )}

                {/* Content */}
                <div className="flex-1 min-w-0">
                    <div className="flex items-baseline justify-between mb-1">
                        <h3 className="font-bold theme-text group-hover:opacity-70 transition-colors">
                            {conversation.otherUserAlias}
                        </h3>
                        {conversation.unreadCount > 0 && (
                            <span
                                className="ml-2 text-white text-[10px] font-extrabold rounded-md px-1.5 py-0.5"
                                style={{ backgroundColor: 'var(--accent)' }}
                            >
                                {conversation.unreadCount} NEW
                            </span>
                        )}
                    </div>

                    <p className={`text-sm truncate ${conversation.unreadCount > 0 ? 'theme-text font-medium' : 'theme-text-mut'}`}>
                        {conversation.lastMessagePreview || 'New Transmission Line Opened'}
                    </p>

                    {timeAgo && (
                        <p className="text-xs theme-text-mut mt-1 font-mono uppercase tracking-wider">{timeAgo}</p>
                    )}
                </div>
            </div>
        </div>
    );
};
