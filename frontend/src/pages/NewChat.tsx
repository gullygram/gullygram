import React, { useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Send, Loader } from 'lucide-react';
import { peopleService } from '@/services/relationshipService';
import { useWebSocket } from '@/hooks/useWebSocket';

export const NewChat: React.FC = () => {
    const { userId } = useParams<{ userId: string }>();
    const navigate = useNavigate();
    const [messageText, setMessageText] = useState('');
    const { sendMessage } = useWebSocket();
    const [isSending, setIsSending] = useState(false);
    const [sendError, setSendError] = useState<string | null>(null);

    // Get user info
    const { data: user, isLoading } = useQuery({
        queryKey: ['user-profile', userId],
        queryFn: () => peopleService.getUserProfile(userId!),
        enabled: !!userId
    });

    const handleSend = async (e: React.FormEvent) => {
        e.preventDefault();
        const content = messageText.trim();
        if (content && !isSending) {
            setIsSending(true);
            setSendError(null);

            // Try publishing over the WebSocket
            const success = sendMessage('/app/chat.send', {
                recipientId: userId,
                content: content
            });

            if (success) {
                // Because we are relying on the WebSocket to bounce the message back and 
                // create the Inbox item, just redirect the user to the Inbox 
                // so they can see the new generic room creation propagate smoothly.
                navigate('/messages', { replace: true });
            } else {
                setSendError("Connection dropped. Please make sure you are online to start a chat.");
                setIsSending(false);
            }
        }
    };

    if (isLoading) {
        return (
            <div className="min-h-screen bg-dark-bg flex items-center justify-center">
                <Loader className="w-8 h-8 animate-spin text-neon-blue" />
            </div>
        );
    }

    if (!user) {
        return <div className="min-h-screen bg-dark-bg text-gray-500 flex items-center justify-center">Operator not found</div>;
    }

    return (
        <div className="min-h-screen bg-dark-bg text-dark-text flex flex-col">
            {/* Header */}
            <div className="bg-dark-card border-b border-dark-border sticky top-0 z-20 shadow-md">
                <div className="max-w-2xl mx-auto px-4 py-4 flex items-center gap-4">
                    <button
                        onClick={() => navigate(-1)}
                        className="text-gray-400 hover:text-neon-blue transition-colors"
                    >
                        <ArrowLeft className="w-6 h-6" />
                    </button>

                    {/* Other user info */}
                    <div className="flex items-center gap-3">
                        {user.avatarUrl ? (
                            <img
                                src={user.avatarUrl}
                                alt={user.alias}
                                className="w-10 h-10 rounded-full object-cover ring-2 ring-dark-hover"
                            />
                        ) : (
                            <div className="w-10 h-10 rounded-full bg-dark-hover flex items-center justify-center text-gray-300 font-bold ring-2 ring-dark-border">
                                {user.alias[0]?.toUpperCase()}
                            </div>
                        )}

                        <div className="flex flex-col">
                            <h1 className="text-lg font-bold text-gray-100">
                                {user.alias}
                            </h1>
                            <span className="text-[10px] text-neon-blue/70 font-mono tracking-widest uppercase">INITIATING SECURE LINK</span>
                        </div>
                    </div>
                </div>
            </div>

            {/* Empty messages area */}
            <div className="flex-1 flex flex-col items-center justify-center max-w-2xl mx-auto w-full px-4 py-12 bg-dark-bg/50">
                <div className="text-center p-8 border border-dashed border-dark-border rounded-xl">
                    <p className="text-gray-300 font-mono text-sm mb-2">TARGET: {user.alias.toUpperCase()}</p>
                    <p className="text-gray-500 text-xs">Establish a new secure transmission channel.</p>
                </div>
            </div>

            {/* Input */}
            <div className="bg-dark-card border-t border-dark-border sticky bottom-0 z-20 pb-safe">
                <form onSubmit={handleSend} className="max-w-2xl mx-auto px-4 py-4">
                    <div className="flex gap-3">
                        <input
                            type="text"
                            value={messageText}
                            onChange={(e) => setMessageText(e.target.value)}
                            placeholder="Type opening payload..."
                            className="flex-1 px-5 py-3 bg-dark-bg border border-dark-border rounded-xl text-gray-100 focus:outline-none focus:border-neon-blue focus:ring-1 focus:ring-neon-blue transition-all placeholder-gray-600"
                            maxLength={2000}
                            autoFocus
                        />
                        <button
                            type="submit"
                            disabled={!messageText.trim() || isSending}
                            className="bg-neon-blue text-dark-bg rounded-xl w-12 h-12 flex items-center justify-center disabled:opacity-50 hover:bg-neon-blue/80 transition-colors shadow-[0_0_15px_rgba(0,195,255,0.3)] disabled:shadow-none"
                        >
                            <Send className="w-5 h-5 ml-0.5" />
                        </button>
                    </div>
                    {sendError && (
                        <div className="mt-3 text-neon-pink text-sm bg-neon-pink/10 p-3 rounded-lg border border-neon-pink/20">
                            <p className="font-semibold">Transmission Failed</p>
                            <p>{sendError}</p>
                        </div>
                    )}
                </form>
            </div>
        </div>
    );
};
