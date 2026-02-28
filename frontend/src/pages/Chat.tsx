import React, { useState, useEffect, useRef } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Send, Loader } from 'lucide-react';
import { messageService } from '@/services/messageService';
import { useWebSocket } from '@/hooks/useWebSocket';
import { useMessageStore } from '@/store/messageStore';
import { formatDistanceToNow } from 'date-fns';

export const Chat: React.FC = () => {
    const { conversationId } = useParams<{ conversationId: string }>();
    const navigate = useNavigate();
    const messagesEndRef = useRef<HTMLDivElement>(null);

    const [messageText, setMessageText] = useState('');

    const { sendMessage } = useWebSocket();
    const {
        activeMessages,
        setActiveMessages,
        setActiveConversation,
        markConversationAsRead
    } = useMessageStore();

    // Get conversation details once on mount to populate history
    const { data: conversation, isLoading } = useQuery({
        queryKey: ['conversation', conversationId],
        queryFn: async () => {
            const data = await messageService.getConversationDetails(conversationId!);

            // Map the REST API payload to the Zustand store format
            const mappedMessages = data.messages.map(m => ({
                id: m.id,
                conversationId: m.conversationId,
                senderId: m.senderId,
                content: m.content,
                readAt: m.readAt,
                createdAt: m.createdAt,
                isMine: m.isMine
            }));

            // Re-use activeMessages state for real-time rendering
            setActiveMessages(mappedMessages);
            return data;
        },
        enabled: !!conversationId,
        refetchOnWindowFocus: false, // Don't refetch on tab switch to avoid wiping WS messages
    });

    // Notify the global store what room we are in so it instantly reads incoming messages
    useEffect(() => {
        if (conversationId) {
            setActiveConversation(conversationId);
            markConversationAsRead(conversationId);
            messageService.markAsRead(conversationId);
        }
        return () => {
            setActiveConversation(null); // Cleanup on dismount
        }
    }, [conversationId, setActiveConversation, markConversationAsRead]);

    // Send message directly over WebSocket STOMP tunnel
    const [isSending, setIsSending] = useState(false);
    const handleSend = async (e: React.FormEvent) => {
        e.preventDefault();
        const content = messageText.trim();

        if (content && !isSending && conversation) {
            setIsSending(true);
            const success = sendMessage('/app/chat.send', {
                recipientId: conversation.otherUser.userId,
                content: content
            });

            // Instantly clear the text box 
            if (success) {
                setMessageText('');
            }
            setIsSending(false);
        }
    };

    // Auto-scroll to bottom whenever activeMessages array changes
    useEffect(() => {
        messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }, [activeMessages]);

    if (isLoading) {
        return (
            <div className="min-h-screen bg-dark-bg flex items-center justify-center">
                <Loader className="w-8 h-8 animate-spin text-neon-blue" />
            </div>
        );
    }

    if (!conversation) {
        return <div className="min-h-screen bg-dark-bg text-gray-500 flex items-center justify-center">Secure Channel Not Found</div>;
    }

    return (
        <div className="min-h-screen bg-dark-bg text-dark-text flex flex-col">
            {/* Header */}
            <div className="bg-dark-card border-b border-dark-border sticky top-0 z-20 shadow-md">
                <div className="max-w-2xl mx-auto px-4 py-4 flex items-center gap-4">
                    <button
                        onClick={() => navigate('/messages')}
                        className="text-gray-400 hover:text-neon-blue transition-colors"
                    >
                        <ArrowLeft className="w-6 h-6" />
                    </button>

                    {/* Other user info */}
                    <div className="flex items-center gap-3 cursor-pointer group" onClick={() => navigate(`/user/${conversation.otherUser.userId}`)}>
                        {conversation.otherUser.avatarUrl ? (
                            <img
                                src={conversation.otherUser.avatarUrl}
                                alt={conversation.otherUser.alias}
                                className="w-10 h-10 rounded-full object-cover ring-2 ring-dark-hover group-hover:ring-neon-blue/50 transition-all"
                            />
                        ) : (
                            <div className="w-10 h-10 rounded-full bg-dark-hover flex items-center justify-center text-gray-300 font-bold ring-2 ring-dark-border group-hover:ring-neon-blue/50 transition-all">
                                {conversation.otherUser.alias[0]?.toUpperCase()}
                            </div>
                        )}

                        <div className="flex flex-col">
                            <h1 className="text-lg font-bold text-gray-100 group-hover:text-neon-blue transition-colors">
                                {conversation.otherUser.alias}
                            </h1>
                            <span className="text-[10px] text-neon-blue/70 font-mono tracking-widest uppercase">SECURE LINK</span>
                        </div>
                    </div>
                </div>
            </div>

            {/* Messages */}
            <div className="flex-1 overflow-y-auto max-w-2xl mx-auto w-full px-4 py-6 bg-dark-bg/50">
                {activeMessages.length > 0 ? (
                    <div className="space-y-4">
                        {activeMessages.map((message) => (
                            <MessageBubble key={message.id} message={message} />
                        ))}
                    </div>
                ) : (
                    <div className="text-center py-12 border border-dashed border-dark-border rounded-xl mt-10">
                        <p className="text-gray-400 font-mono text-sm">TRANSMISSION LINK ESTABLISHED</p>
                        <p className="text-gray-600 text-xs mt-2">Awaiting first payload...</p>
                    </div>
                )}
                <div ref={messagesEndRef} className="h-4" />
            </div>

            {/* Input */}
            <div className="bg-dark-card border-t border-dark-border sticky bottom-0 z-20 pb-safe">
                <form onSubmit={handleSend} className="max-w-2xl mx-auto px-4 py-4">
                    <div className="flex gap-3">
                        <input
                            type="text"
                            value={messageText}
                            onChange={(e) => setMessageText(e.target.value)}
                            placeholder="Type payload..."
                            className="flex-1 px-5 py-3 bg-dark-bg border border-dark-border rounded-xl text-gray-100 focus:outline-none focus:border-neon-blue focus:ring-1 focus:ring-neon-blue transition-all placeholder-gray-600"
                            maxLength={2000}
                        />
                        <button
                            type="submit"
                            disabled={!messageText.trim() || isSending}
                            className="bg-neon-blue text-dark-bg rounded-xl w-12 h-12 flex items-center justify-center disabled:opacity-50 hover:bg-neon-blue/80 transition-colors shadow-[0_0_15px_rgba(0,195,255,0.3)] disabled:shadow-none"
                        >
                            <Send className="w-5 h-5 ml-0.5" />
                        </button>
                    </div>
                </form>
            </div>
        </div>
    );
};

interface MessageBubbleProps {
    message: any;
}

const MessageBubble: React.FC<MessageBubbleProps> = ({ message }) => {
    const timeAgo = formatDistanceToNow(new Date(message.createdAt), { addSuffix: true });

    return (
        <div className={`flex w-full ${message.isMine ? 'justify-end' : 'justify-start'}`}>
            <div
                className={`max-w-[75%] rounded-2xl px-4 py-2 flex flex-col ${message.isMine
                    ? 'bg-neon-blue text-dark-bg rounded-br-sm'
                    : 'bg-dark-card border border-dark-border text-gray-200 rounded-bl-sm'
                    }`}
            >
                <p className="break-words text-[15px] leading-relaxed">{message.content}</p>
                <div className={`flex items-center justify-end gap-1.5 text-[10px] mt-1 font-medium ${message.isMine ? 'text-black/60' : 'text-gray-500'
                    }`}>
                    <span>{timeAgo}</span>
                    {message.isMine && (
                        <span className="font-bold tracking-tighter">{message.isRead ? '✓✓' : '✓'}</span>
                    )}
                </div>
            </div>
        </div>
    );
};
