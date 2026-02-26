export interface AuthorView {
    userId: string;
    name: string;
    alias: string;
    avatarUrl: string;
    reputationScore?: number;
    verified?: boolean;
}

export interface MessageResponse {
    id: string;
    conversationId: string;
    senderId: string;
    content: string;
    isRead: boolean;
    readAt: string | null;
    createdAt: string;
    isMine: boolean;
}

export interface ConversationResponse {
    id: string;
    otherUser: AuthorView;
    lastMessagePreview: string | null;
    lastMessageAt: string | null;
    unreadCount: number;
    createdAt: string;
}

export interface ConversationDetailResponse {
    id: string;
    otherUser: AuthorView;
    messages: MessageResponse[];
    totalMessages: number;
    currentPage: number;
    totalPages: number;
}

export interface SendMessageRequest {
    recipientId: string;
    content: string;
}
