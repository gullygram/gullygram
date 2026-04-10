package com.gullygram.backend.service;

import com.gullygram.backend.dto.request.SendMessageRequest;
import com.gullygram.backend.dto.response.ConversationDetailResponse;
import com.gullygram.backend.dto.response.ConversationResponse;
import com.gullygram.backend.dto.response.MessageResponse;
import com.gullygram.backend.dto.response.AuthorView;
import com.gullygram.backend.entity.Conversation;
import com.gullygram.backend.entity.Message;
import com.gullygram.backend.entity.Notification;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.entity.UserProfile;
import com.gullygram.backend.repository.ConversationRepository;
import com.gullygram.backend.repository.MessageRepository;
import com.gullygram.backend.repository.UserRepository;
import com.gullygram.backend.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class MessageServiceTest {

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RelationshipService relationshipService;

    @Mock
    private AuthorViewService authorViewService;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private MessageService messageService;

    private User sender;
    private User recipient;
    private UUID senderId;
    private UUID recipientId;

    @BeforeEach
    public void setup() {
        senderId = UUID.randomUUID();
        recipientId = UUID.randomUUID();

        sender = User.builder().id(senderId).email("sender@test.com").build();
        recipient = User.builder().id(recipientId).email("recipient@test.com").build();
    }

    @Test
    public void testSendMessage_Success() {
        SendMessageRequest request = new SendMessageRequest();
        request.setRecipientId(recipientId);
        request.setContent("Hello World");

        when(relationshipService.areFriends(senderId, recipientId)).thenReturn(true);
        when(userRepository.findById(senderId)).thenReturn(Optional.of(sender));
        when(userRepository.findById(recipientId)).thenReturn(Optional.of(recipient));

        // Create a conversation mock
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        // Lexical ordering mock (mocking the internal getOrCreateConversation logic)
        User smaller = sender.getId().toString().compareTo(recipient.getId().toString()) < 0 ? sender : recipient;
        User larger = smaller == sender ? recipient : sender;
        when(conversationRepository.findByUsers(smaller.getId(), larger.getId())).thenReturn(Optional.of(conv));

        Message savedMessage = Message.builder()
                .id(UUID.randomUUID())
                .conversation(conv)
                .sender(sender)
                .content(request.getContent())
                .createdAt(LocalDateTime.now())
                .build();

        when(messageRepository.save(any(Message.class))).thenReturn(savedMessage);
        
        UserProfile profile = new UserProfile();
        profile.setAlias("SenderAlias");
        when(userProfileRepository.findByUserId(senderId)).thenReturn(Optional.of(profile));

        MessageResponse response = messageService.sendMessage(senderId, request);

        assertNotNull(response);
        assertEquals("Hello World", response.getContent());
        assertTrue(response.getIsMine());
        assertEquals(savedMessage.getId(), response.getId());

        verify(messageRepository, times(1)).save(any(Message.class));
        verify(conversationRepository, times(1)).save(any(Conversation.class));
        verify(notificationService, times(1)).createNotification(
                eq(recipientId),
                eq(Notification.NotificationType.NEW_MESSAGE),
                eq(senderId),
                eq("MESSAGE"),
                eq(savedMessage.getId()),
                anyString()
        );
    }

    @Test
    public void testSendMessage_NotFriends_ThrowsException() {
        SendMessageRequest request = new SendMessageRequest();
        request.setRecipientId(recipientId);
        request.setContent("Blocked Message");

        when(relationshipService.areFriends(senderId, recipientId)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> {
            messageService.sendMessage(senderId, request);
        });

        assertEquals(403, exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("can only message friends"));

        verify(messageRepository, never()).save(any(Message.class));
    }

    @Test
    public void testGetConversations_Success() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);
        conv.setLastMessageAt(LocalDateTime.now());
        conv.setCreatedAt(LocalDateTime.now());

        when(conversationRepository.findByUserId(senderId)).thenReturn(List.of(conv));
        
        Message lastMsg = new Message();
        lastMsg.setContent("Hey there");
        when(messageRepository.findLastMessage(conv.getId())).thenReturn(lastMsg);
        when(messageRepository.countUnreadMessages(conv.getId(), senderId)).thenReturn(2);
        
        AuthorView authorView = new AuthorView();
        authorView.setAlias("RecipientAlias");
        when(authorViewService.buildAuthorView(senderId, recipient)).thenReturn(authorView);

        List<ConversationResponse> responses = messageService.getConversations(senderId);

        assertEquals(1, responses.size());
        assertEquals(conv.getId(), responses.get(0).getId());
        assertEquals(2, responses.get(0).getUnreadCount());
        assertEquals("Hey there", responses.get(0).getLastMessagePreview());
    }

    @Test
    public void testGetConversationDetails_Success() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        Message msg1 = Message.builder().id(UUID.randomUUID()).sender(sender).conversation(conv).content("msg1").build();
        Message msg2 = Message.builder().id(UUID.randomUUID()).sender(recipient).conversation(conv).content("msg2").build();
        
        Page<Message> messagePage = new PageImpl<>(List.of(msg1, msg2));
        when(messageRepository.findByConversationId(eq(conv.getId()), any(Pageable.class))).thenReturn(messagePage);

        AuthorView authorView = new AuthorView();
        authorView.setAlias("RecipientAlias");
        when(authorViewService.buildAuthorView(senderId, recipient)).thenReturn(authorView);

        ConversationDetailResponse response = messageService.getConversationDetails(senderId, conv.getId(), 0);

        assertNotNull(response);
        assertEquals(2, response.getMessages().size());
        assertEquals(2, response.getTotalMessages());
    }

    @Test
    public void testGetConversationDetails_UnauthorizedAccess() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        // A conversation between two other users, not sender
        conv.setUser1(recipient);
        conv.setUser2(User.builder().id(UUID.randomUUID()).build());

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> {
            messageService.getConversationDetails(senderId, conv.getId(), 0);
        });

        assertEquals(403, exception.getStatusCode().value());
        assertTrue(exception.getReason().contains("Not your conversation"));
    }

    @Test
    public void testMarkMessagesAsRead() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        Message unreadMsg = Message.builder().id(UUID.randomUUID()).readAt(null).build();
        when(messageRepository.findUnreadMessages(conv.getId(), senderId)).thenReturn(List.of(unreadMsg));

        messageService.markMessagesAsRead(senderId, conv.getId());

        assertNotNull(unreadMsg.getReadAt());
        verify(messageRepository, times(1)).saveAll(any());
    }

    @Test
    public void testDeleteMessage_Success() {
        Message msg = Message.builder().id(UUID.randomUUID()).sender(sender).content("Delete me").build();
        when(messageRepository.findById(msg.getId())).thenReturn(Optional.of(msg));

        messageService.deleteMessage(senderId, msg.getId());

        assertNotNull(msg.getDeletedAt());
        verify(messageRepository, times(1)).save(msg);
    }

    @Test
    public void testDeleteMessage_Unauthorized() {
        Message msg = Message.builder().id(UUID.randomUUID()).sender(recipient).content("Can't delete").build();
        when(messageRepository.findById(msg.getId())).thenReturn(Optional.of(msg));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> {
            messageService.deleteMessage(senderId, msg.getId());
        });

        assertEquals(403, exception.getStatusCode().value());
    }

    // ── isMine flag tests ─────────────────────────────────────────────────────

    /**
     * Messages sent by the requesting user must have isMine=true so the frontend
     * aligns them to the right side of the chat bubble.
     */
    @Test
    public void testGetConversationDetails_isMine_trueForSenderMessages() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        Message myMsg = Message.builder().id(UUID.randomUUID()).sender(sender).conversation(conv).content("I sent this").build();
        Page<Message> page = new PageImpl<>(List.of(myMsg));
        when(messageRepository.findByConversationId(eq(conv.getId()), any(Pageable.class))).thenReturn(page);

        AuthorView authorView = AuthorView.builder().alias("RecipientAlias").build();
        when(authorViewService.buildAuthorView(senderId, recipient)).thenReturn(authorView);

        ConversationDetailResponse response = messageService.getConversationDetails(senderId, conv.getId(), 0);

        assertTrue(response.getMessages().get(0).getIsMine(),
                "Message sent by the viewing user must have isMine=true");
    }

    /**
     * Messages sent by the other user must have isMine=false so the frontend
     * aligns them to the left side of the chat bubble.
     */
    @Test
    public void testGetConversationDetails_isMine_falseForRecipientMessages() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        Message theirMsg = Message.builder().id(UUID.randomUUID()).sender(recipient).conversation(conv).content("They sent this").build();
        Page<Message> page = new PageImpl<>(List.of(theirMsg));
        when(messageRepository.findByConversationId(eq(conv.getId()), any(Pageable.class))).thenReturn(page);

        AuthorView authorView = AuthorView.builder().alias("RecipientAlias").build();
        when(authorViewService.buildAuthorView(senderId, recipient)).thenReturn(authorView);

        ConversationDetailResponse response = messageService.getConversationDetails(senderId, conv.getId(), 0);

        assertFalse(response.getMessages().get(0).getIsMine(),
                "Message sent by the other user must have isMine=false");
    }

    /**
     * A conversation with mixed messages from both users must have each message
     * correctly flagged — critical for chat bubble alignment to work both ways.
     */
    @Test
    public void testGetConversationDetails_isMine_mixedConversation() {
        Conversation conv = new Conversation();
        conv.setId(UUID.randomUUID());
        conv.setUser1(sender);
        conv.setUser2(recipient);

        when(conversationRepository.findById(conv.getId())).thenReturn(Optional.of(conv));

        Message myMsg    = Message.builder().id(UUID.randomUUID()).sender(sender).conversation(conv).content("Hi").build();
        Message theirMsg = Message.builder().id(UUID.randomUUID()).sender(recipient).conversation(conv).content("Hey").build();
        Message myReply  = Message.builder().id(UUID.randomUUID()).sender(sender).conversation(conv).content("How are you?").build();

        Page<Message> page = new PageImpl<>(List.of(myMsg, theirMsg, myReply));
        when(messageRepository.findByConversationId(eq(conv.getId()), any(Pageable.class))).thenReturn(page);

        AuthorView authorView = AuthorView.builder().alias("RecipientAlias").build();
        when(authorViewService.buildAuthorView(senderId, recipient)).thenReturn(authorView);

        ConversationDetailResponse response = messageService.getConversationDetails(senderId, conv.getId(), 0);

        List<MessageResponse> msgs = response.getMessages();
        assertTrue(msgs.get(0).getIsMine(),  "First message (mine) → isMine=true");
        assertFalse(msgs.get(1).getIsMine(), "Second message (theirs) → isMine=false");
        assertTrue(msgs.get(2).getIsMine(),  "Third message (mine) → isMine=true");
    }
}
