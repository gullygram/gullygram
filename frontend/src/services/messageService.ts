import { api } from './api';
import { ConversationResponse, ConversationDetailResponse, MessageResponse, SendMessageRequest } from '../types/Message';

export const messageService = {
    // Get all conversations for the current user
    getConversations: async (): Promise<ConversationResponse[]> => {
        const response = await api.get('/messages/conversations');
        return response.data.data;
    },

    // Get conversation details with messages
    getConversationDetails: async (conversationId: string, page: number = 0): Promise<ConversationDetailResponse> => {
        const response = await api.get(`/messages/conversations/${conversationId}?page=${page}`);
        return response.data.data;
    },

    // Send a message
    sendMessage: async (request: SendMessageRequest): Promise<MessageResponse> => {
        const response = await api.post('/messages/send', request);
        return response.data.data;
    },

    // Mark messages as read
    markAsRead: async (conversationId: string): Promise<void> => {
        await api.post(`/messages/conversations/${conversationId}/read`);
    },

    // Delete a message
    deleteMessage: async (messageId: string): Promise<void> => {
        await api.delete(`/messages/${messageId}`);
    }
};
