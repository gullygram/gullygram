package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.CreatePostRequest;
import com.gullygram.backend.dto.request.CreateCommentRequest;
import com.gullygram.backend.entity.Post;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration tests for PostController: CRUD, likes, comments.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PostIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private ObjectMapper objectMapper;

    private User author;
    private User reader;

    @BeforeEach
    public void setup() {
        postRepository.deleteAll();
        userRepository.deleteAll();

        author = userRepository.save(User.builder()
                .email("author@test.com").passwordHash("hash").phone("1234567890")
                .status(User.UserStatus.ACTIVE).build());

        reader = userRepository.save(User.builder()
                .email("reader@test.com").passwordHash("hash").phone("0987654321")
                .status(User.UserStatus.ACTIVE).build());
    }

    private void mockUser(User user) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, Collections.emptyList()));
    }

    // ========== CREATE POST ==========

    @Test
    public void testCreatePost_Success() throws Exception {
        mockUser(author);

        CreatePostRequest req = new CreatePostRequest();
        req.setText("Hello from Whitefield!");
        req.setType(Post.PostType.GENERAL);
        req.setLatitude(12.97);
        req.setLongitude(77.75);

        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success", is(true)))
                .andExpect(jsonPath("$.data.text", is("Hello from Whitefield!")));

        assertEquals(1, postRepository.count());
    }

    @Test
    public void testCreatePost_WithMediaUrls() throws Exception {
        mockUser(author);

        CreatePostRequest req = new CreatePostRequest();
        req.setText("Check this out!");
        req.setType(Post.PostType.GENERAL);
        req.setLatitude(12.97);
        req.setLongitude(77.75);
        req.setMediaUrls(List.of("https://example.com/img1.jpg", "https://example.com/img2.jpg"));

        mockMvc.perform(post("/api/posts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.mediaUrls", hasSize(2)));
    }

    // ========== GET POST ==========

    @Test
    public void testGetPost_Success() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Test post").lat(12.97).lon(77.75).build());

        mockUser(reader);

        mockMvc.perform(get("/api/posts/" + post.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.text", is("Test post")));
    }

    @Test
    public void testGetPost_NotFound() throws Exception {
        mockUser(reader);

        mockMvc.perform(get("/api/posts/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().is4xxClientError());
    }

    // ========== DELETE POST ==========

    @Test
    public void testDeletePost_ByAuthor() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Delete me").lat(12.97).lon(77.75).build());

        mockUser(author);

        mockMvc.perform(delete("/api/posts/" + post.getId()))
                .andExpect(status().isOk());
    }

    @Test
    public void testDeletePost_ByNonAuthor_ShouldFail() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Not yours").lat(12.97).lon(77.75).build());

        mockUser(reader); // reader tries to delete author's post

        mockMvc.perform(delete("/api/posts/" + post.getId()))
                .andExpect(status().is4xxClientError());
    }

    // ========== LIKE/UNLIKE ==========

    @Test
    public void testToggleLike() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Likeable post").lat(12.97).lon(77.75).build());

        mockUser(reader);

        // Like
        mockMvc.perform(post("/api/posts/" + post.getId() + "/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked", is(true)))
                .andExpect(jsonPath("$.data.likeCount", is(1)));

        // Unlike (toggle)
        mockMvc.perform(post("/api/posts/" + post.getId() + "/like"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked", is(false)))
                .andExpect(jsonPath("$.data.likeCount", is(0)));
    }

    // ========== COMMENTS ==========

    @Test
    public void testAddComment_Success() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Comment on me").lat(12.97).lon(77.75).build());

        mockUser(reader);

        CreateCommentRequest commentReq = new CreateCommentRequest();
        commentReq.setText("Great post!");

        mockMvc.perform(post("/api/posts/" + post.getId() + "/comment")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.text", is("Great post!")));
    }

    @Test
    public void testGetComments() throws Exception {
        Post post = postRepository.save(Post.builder()
                .author(author).text("Commented post").lat(12.97).lon(77.75).build());

        mockUser(reader);

        // Add a comment first
        CreateCommentRequest commentReq = new CreateCommentRequest();
        commentReq.setText("Nice!");
        mockMvc.perform(post("/api/posts/" + post.getId() + "/comment")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isCreated());

        // Get comments
        mockMvc.perform(get("/api/posts/" + post.getId() + "/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)));
    }
}
