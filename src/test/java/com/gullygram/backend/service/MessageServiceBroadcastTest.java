package com.gullygram.backend.service;

import com.gullygram.backend.entity.Conversation;
import com.gullygram.backend.entity.Message;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.ConversationRepository;
import com.gullygram.backend.repository.MessageRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MessageServiceBroadcastTest {

    @Mock
    private MessageRepository messageRepository;
    @Mock
    private ConversationRepository conversationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RelationshipService relationshipService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private UserProfileRepository userProfileRepository;
    @Mock
    private AuthorViewService authorViewService;

    @InjectMocks
    private MessageService messageService;

    private User sender;
    private User recipient;
    private UUID senderId;
    private UUID recipientId;

    @BeforeEach
    void setUp() {
        senderId = UUID.randomUUID();
        recipientId = UUID.randomUUID();
        sender = User.builder().id(senderId).build();
        recipient = User.builder().id(recipientId).build();
    }

    @Test
    void sendMessageImplicit_doesNotCheckFriendship() {
        // Arrange
        Conversation conversation = Conversation.builder().id(UUID.randomUUID()).user1(sender).user2(recipient).build();
        Message message = Message.builder().id(UUID.randomUUID()).sender(sender).conversation(conversation).content("Hi").createdAt(LocalDateTime.now()).build();

        when(userRepository.findById(senderId)).thenReturn(Optional.of(sender));
        when(userRepository.findById(recipientId)).thenReturn(Optional.of(recipient));
        // getOrCreateConversation is private, so we mock the repository calls it makes
        when(conversationRepository.findByUsers(any(), any())).thenReturn(Optional.of(conversation));
        when(messageRepository.save(any())).thenReturn(message);
        when(userProfileRepository.findByUserId(any())).thenReturn(Optional.empty());

        // Act
        messageService.sendMessageImplicit(senderId, recipientId, "Hi");

        // Assert
        verify(relationshipService, never()).areFriends(any(), any());
        verify(messageRepository, times(1)).save(any());
        verify(notificationService, times(1)).createNotification(any(), any(), any(), any(), any(), any());
    }
}
