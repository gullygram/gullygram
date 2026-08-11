/// <reference types="cypress" />

/**
 * Post CRUD E2E Tests
 *
 * Tests: create post, like/unlike, add comment, get comments, delete post.
 */

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

const API = 'http://localhost:8080/api';

// ─── Helpers ─────────────────────────────────────────────────────────────────

interface UserCreds { token: string; userId: string; }

const ts = Date.now();

const signup = (email: string, alias: string): Cypress.Chainable<UserCreds> =>
    cy.request({
        method: 'POST', url: `${API}/auth/signup`,
        body: { email, password: 'Test@123', alias, realName: `Real ${alias}` },
        failOnStatusCode: false,
    }).then((res) => {
        const d = res.body.data || res.body;
        return { token: (d.accessToken || d.token) as string, userId: d.userId as string };
    });

const authHeader = (token: string) => ({ Authorization: `Bearer ${token}` });

// ─────────────────────────────────────────────────────────────────────────────
describe('📝 Post CRUD Flow', () => {
    let user: UserCreds;

    before(() => {
        signup(`post_test_${ts}@test.com`, `PostUser_${ts}`).then((u) => { user = u; });
    });

    // ─── Create Post ────────────────────────────────────────────────────
    it('Create a text post', () => {
        cy.request({
            method: 'POST', url: `${API}/posts`,
            headers: authHeader(user.token),
            body: { text: 'Hello Whitefield! 🏏', lat: 12.97, lon: 77.75 },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            expect(res.body.data.text).to.eq('Hello Whitefield! 🏏');
        });
    });

    it('Create a post with media URLs', () => {
        cy.request({
            method: 'POST', url: `${API}/posts`,
            headers: authHeader(user.token),
            body: {
                text: 'Check this photo!',
                lat: 12.97, lon: 77.75,
                mediaUrls: ['https://example.com/img.jpg'],
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
        });
    });

    // ─── Like/Unlike ────────────────────────────────────────────────────
    it('Like and unlike a post', () => {
        // Create a post
        cy.request({
            method: 'POST', url: `${API}/posts`,
            headers: authHeader(user.token),
            body: { text: 'Like me!', lat: 12.97, lon: 77.75 },
        }).then((createRes) => {
            const postId = createRes.body.data.id;

            // Like
            cy.request({
                method: 'POST', url: `${API}/posts/${postId}/like`,
                headers: authHeader(user.token),
            }).then((likeRes) => {
                expect(likeRes.status).to.eq(200);
                expect(likeRes.body.data.liked).to.eq(true);
                expect(likeRes.body.data.likeCount).to.eq(1);
            });

            // Unlike (toggle)
            cy.request({
                method: 'POST', url: `${API}/posts/${postId}/like`,
                headers: authHeader(user.token),
            }).then((unlikeRes) => {
                expect(unlikeRes.status).to.eq(200);
                expect(unlikeRes.body.data.liked).to.eq(false);
            });
        });
    });

    // ─── Comments ───────────────────────────────────────────────────────
    it('Add comment and retrieve comments', () => {
        cy.request({
            method: 'POST', url: `${API}/posts`,
            headers: authHeader(user.token),
            body: { text: 'Comment on me', lat: 12.97, lon: 77.75 },
        }).then((createRes) => {
            const postId = createRes.body.data.id;

            // Add comment
            cy.request({
                method: 'POST', url: `${API}/posts/${postId}/comment`,
                headers: authHeader(user.token),
                body: { text: 'Great post! 🔥' },
            }).then((commentRes) => {
                expect(commentRes.status).to.be.oneOf([200, 201]);
                expect(commentRes.body.data.text).to.eq('Great post! 🔥');
            });

            // Get comments
            cy.request({
                method: 'GET', url: `${API}/posts/${postId}/comments`,
                headers: authHeader(user.token),
            }).then((getRes) => {
                expect(getRes.status).to.eq(200);
                expect(getRes.body.data.length).to.be.at.least(1);
            });
        });
    });

    // ─── Delete ─────────────────────────────────────────────────────────
    it('Delete own post', () => {
        cy.request({
            method: 'POST', url: `${API}/posts`,
            headers: authHeader(user.token),
            body: { text: 'Delete me later', lat: 12.97, lon: 77.75 },
        }).then((createRes) => {
            const postId = createRes.body.data.id;

            cy.request({
                method: 'DELETE', url: `${API}/posts/${postId}`,
                headers: authHeader(user.token),
            }).then((delRes) => {
                expect(delRes.status).to.eq(200);
            });
        });
    });
});
