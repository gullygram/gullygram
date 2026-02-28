import { create } from 'zustand';

export interface ChatMessage {
    id: string;
    conversationId: string;
    senderId: string;
    content: string;
    readAt: string | null;
    createdAt: string;
    isMine?: boolean;
}

export interface Conversation {
    id: string;
    user1Id: string;
    user2Id: string;
    lastMessageAt: string | null;
    createdAt: string;

    // Joined from the backend for the frontend UI
    otherUserAlias: string;
    otherUserAvatar?: string;
    unreadCount: number;
    lastMessagePreview?: string;
}

interface MessageState {
    // Top-Level Inbox Data
    conversations: Conversation[];
    totalUnreadCount: number;

    // Active Chat Room Data
    activeConversationId: string | null;
    activeMessages: ChatMessage[];

    // Actions
    setConversations: (conversations: Conversation[]) => void;
    addConversation: (conversation: Conversation) => void;

    setActiveConversation: (id: string | null) => void;
    setActiveMessages: (messages: ChatMessage[]) => void;

    // Real-Time Socket Actions
    receiveNewMessage: (message: ChatMessage) => void;
    markConversationAsRead: (conversationId: string) => void;
}

export const useMessageStore = create<MessageState>((set) => ({
    conversations: [],
    totalUnreadCount: 0,

    activeConversationId: null,
    activeMessages: [],

    setConversations: (conversations) => set(() => {
        const totalUnreadCount = conversations.reduce((sum, conv) => sum + conv.unreadCount, 0);
        return { conversations, totalUnreadCount };
    }),

    addConversation: (conversation) => set((state) => {
        // Only add if it doesn't already exist
        if (!state.conversations.find(c => c.id === conversation.id)) {
            const newConversations = [conversation, ...state.conversations];
            return {
                conversations: newConversations,
                totalUnreadCount: state.totalUnreadCount + conversation.unreadCount
            };
        }
        return state;
    }),

    setActiveConversation: (activeConversationId) => set({ activeConversationId }),

    setActiveMessages: (activeMessages) => set({ activeMessages }),

    // Called when the WebSocket receives a message payload
    receiveNewMessage: (message) => set((state) => {

        let newActiveMessages = state.activeMessages;

        // 1. If we are currently inside the chat room for this message, append it to the screen instantly
        if (state.activeConversationId === message.conversationId) {

            // Prevent duplicate React StrictMode renders from adding the message twice
            if (!state.activeMessages.find(m => m.id === message.id)) {
                newActiveMessages = [...state.activeMessages, message];
            }
        }

        // 2. Update the Inbox (conversations array)
        let unreadDelta = 0;
        const mappedConversations = state.conversations.map(conv => {
            if (conv.id === message.conversationId) {
                // If we aren't inside the chat room viewing it right now, increment unread
                const isViewingRightNow = state.activeConversationId === message.conversationId;
                if (!isViewingRightNow) {
                    unreadDelta += 1;
                }

                return {
                    ...conv,
                    lastMessagePreview: message.content,
                    lastMessageAt: message.createdAt,
                    unreadCount: isViewingRightNow ? 0 : conv.unreadCount + 1
                };
            }
            return conv;
        });

        // Re-sort so conversations with new messages float to the top
        mappedConversations.sort((a, b) => {
            const timeA = a.lastMessageAt ? new Date(a.lastMessageAt).getTime() : 0;
            const timeB = b.lastMessageAt ? new Date(b.lastMessageAt).getTime() : 0;
            return timeB - timeA;
        });

        return {
            activeMessages: newActiveMessages,
            conversations: mappedConversations,
            totalUnreadCount: state.totalUnreadCount + unreadDelta
        };
    }),

    markConversationAsRead: (conversationId) => set((state) => {
        let unreadDelta = 0;
        const mappedConversations = state.conversations.map(conv => {
            if (conv.id === conversationId) {
                unreadDelta = conv.unreadCount;
                return { ...conv, unreadCount: 0 };
            }
            return conv;
        });

        return {
            conversations: mappedConversations,
            totalUnreadCount: Math.max(0, state.totalUnreadCount - unreadDelta)
        };
    })
}));
