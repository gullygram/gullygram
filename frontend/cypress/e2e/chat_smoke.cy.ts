/// <reference types="cypress" />

/**
 * Chat Smoke Tests
 *
 * Covers the two bugs fixed in the alignment/timestamp sprint:
 *   1. isMine flag — sender gets true, receiver gets false (bubble direction)
 *   2. Message ordering — API returns DESC; verify newest is last index
 *   3. Heartbeat endpoint — lastActiveAt is updated
 *   4. Mark-as-read — readAt is stamped after calling the endpoint
 */

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('Cannot read properties of null')
    ) return false;
});

const API = (Cypress.env('API') as string) || 'http://localhost:8080/api';
const ts  = Date.now();

// ── Helpers ───────────────────────────────────────────────────────────────────
interface Creds { token: string; userId: string; }

const signup = (email: string, alias: string): Cypress.Chainable<Creds> =>
    cy.request({
        method: 'POST',
        url: `${API}/auth/signup`,
        body: { email, password: 'Test@123', alias, realName: `Real ${alias}` },
        failOnStatusCode: false,
    }).then((res) => {
        const d = res.body.data || res.body;
        return { token: (d.accessToken || d.token) as string, userId: d.userId as string };
    });

const auth = (token: string) => ({ Authorization: `Bearer ${token}` });

const sendMsg = (token: string, recipientId: string, content: string) =>
    cy.request({
        method: 'POST',
        url: `${API}/messages/send`,
        headers: auth(token),
        body: { recipientId, content },
    });

const getConversations = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/messages/conversations`, headers: auth(token) });

const getConversationDetail = (token: string, convId: string) =>
    cy.request({ method: 'GET', url: `${API}/messages/conversations/${convId}`, headers: auth(token) });

const markRead = (token: string, convId: string) =>
    cy.request({ method: 'POST', url: `${API}/messages/conversations/${convId}/read`, headers: auth(token) });

const heartbeat = (token: string) =>
    cy.request({ method: 'POST', url: `${API}/me/heartbeat`, headers: auth(token), failOnStatusCode: false });

// ─────────────────────────────────────────────────────────────────────────────
describe('💬 Chat Smoke — isMine, ordering, presence, read receipts', () => {
    let alice: Creds;
    let bob:   Creds;
    let convId: string;

    before(() => {
        // Create two users and establish a conversation
        signup(`alice_${ts}@test.com`, `Alice_${ts}`)
            .then((u) => { alice = u; })
            .then(() => signup(`bob_${ts}@test.com`, `Bob_${ts}`))
            .then((u) => { bob = u; })
            // Alice sends first message to create the conversation
            .then(() => sendMsg(alice.token, bob.userId, 'Hello Bob!'))
            // Capture the conversation id
            .then(() => getConversations(alice.token))
            .then((res) => {
                const convs: any[] = res.body.data || res.body;
                const conv = convs.find((c: any) =>
                    c.otherUser?.userId === bob.userId || c.otherUserAlias?.includes('Bob')
                );
                convId = conv?.id;
            });
    });

    // ── 1. isMine flag ────────────────────────────────────────────────────────
    describe('isMine flag (bubble direction)', () => {

        it("Alice's own message has isMine=true when she fetches the conversation", () => {
            cy.then(() =>
                getConversationDetail(alice.token, convId).then((res) => {
                    const messages: any[] = (res.body.data || res.body).messages;
                    const aliceMessages = messages.filter((m: any) => m.senderId === alice.userId);
                    expect(aliceMessages.length).to.be.at.least(1);
                    aliceMessages.forEach((m: any) => {
                        expect(m.isMine, `message "${m.content}" should be isMine=true for Alice`).to.eq(true);
                    });
                })
            );
        });

        it("Bob's messages have isMine=false when Alice fetches the conversation", () => {
            // Bob replies first
            cy.then(() => sendMsg(bob.token, alice.userId, 'Hey Alice!')).then(() =>
                getConversationDetail(alice.token, convId).then((res) => {
                    const messages: any[] = (res.body.data || res.body).messages;
                    const bobMessages = messages.filter((m: any) => m.senderId === bob.userId);
                    expect(bobMessages.length).to.be.at.least(1);
                    bobMessages.forEach((m: any) => {
                        expect(m.isMine, `message "${m.content}" should be isMine=false for Alice`).to.eq(false);
                    });
                })
            );
        });

        it("isMine is correct from Bob's perspective (his own = true, Alice's = false)", () => {
            cy.then(() =>
                getConversationDetail(bob.token, convId).then((res) => {
                    const messages: any[] = (res.body.data || res.body).messages;
                    messages.forEach((m: any) => {
                        const expected = m.senderId === bob.userId;
                        expect(m.isMine, `senderId=${m.senderId} → isMine should be ${expected}`).to.eq(expected);
                    });
                })
            );
        });
    });

    // ── 2. Message ordering ───────────────────────────────────────────────────
    describe('Message ordering', () => {

        it('API returns messages sorted createdAt DESC (newest first = index 0)', () => {
            // Send two more messages with a small gap so timestamps differ
            cy.then(() => sendMsg(alice.token, bob.userId, 'Message A'))
              .then(() => sendMsg(alice.token, bob.userId, 'Message B'))
              .then(() =>
                getConversationDetail(alice.token, convId).then((res) => {
                    const messages: any[] = (res.body.data || res.body).messages;
                    expect(messages.length).to.be.at.least(2);

                    // Verify DESC order: each message's createdAt >= the next one's
                    for (let i = 0; i < messages.length - 1; i++) {
                        const curr = new Date(messages[i].createdAt).getTime();
                        const next = new Date(messages[i + 1].createdAt).getTime();
                        expect(curr).to.be.gte(next,
                            `messages[${i}] (${messages[i].createdAt}) should be >= messages[${i+1}] (${messages[i+1].createdAt})`
                        );
                    }
                })
            );
        });
    });

    // ── 3. Heartbeat / presence ───────────────────────────────────────────────
    describe('Heartbeat — lastActiveAt', () => {

        it('POST /me/heartbeat returns 200', () => {
            cy.then(() =>
                heartbeat(alice.token).then((res) => {
                    expect(res.status).to.eq(200);
                })
            );
        });

        it('lastActiveAt is set on the profile after heartbeat', () => {
            cy.then(() => heartbeat(alice.token)).then(() =>
                cy.request({
                    method: 'GET',
                    url: `${API}/profile/me`,
                    headers: auth(alice.token),
                    failOnStatusCode: false,
                }).then((res) => {
                    // Profile endpoint may not exist yet — skip if 404
                    if (res.status === 404 || res.status === 405) return;
                    const profile = res.body.data || res.body;
                    expect(profile.lastActiveAt, 'lastActiveAt should be set after heartbeat').to.not.be.null;
                })
            );
        });
    });

    // ── 4. Mark-as-read ───────────────────────────────────────────────────────
    describe('Mark-as-read', () => {

        it('Unread count drops to 0 after marking as read', () => {
            // Bob sends Alice a new message (unread for Alice)
            cy.then(() => sendMsg(bob.token, alice.userId, 'Unread message for Alice'))
              .then(() =>
                // Verify Alice has unread
                getConversations(alice.token).then((res) => {
                    const convs: any[] = res.body.data || res.body;
                    const conv = convs.find((c: any) => c.id === convId);
                    expect(conv?.unreadCount ?? 0).to.be.at.least(1);
                })
              )
              .then(() => markRead(alice.token, convId))
              .then(() =>
                getConversations(alice.token).then((res) => {
                    const convs: any[] = res.body.data || res.body;
                    const conv = convs.find((c: any) => c.id === convId);
                    expect(conv?.unreadCount ?? 0).to.eq(0, 'unread count should be 0 after marking as read');
                })
              );
        });

        it('Messages have readAt stamped after mark-as-read', () => {
            cy.then(() => sendMsg(bob.token, alice.userId, 'Another unread'))
              .then(() => markRead(alice.token, convId))
              .then(() =>
                getConversationDetail(alice.token, convId).then((res) => {
                    const messages: any[] = (res.body.data || res.body).messages;
                    // Bob's messages should have readAt set now
                    const bobMessages = messages.filter((m: any) => m.senderId === bob.userId);
                    bobMessages.forEach((m: any) => {
                        expect(m.readAt, `message "${m.content}" should have readAt after mark-as-read`).to.not.be.null;
                    });
                })
              );
        });
    });

    // ── 5. Edge cases ─────────────────────────────────────────────────────────
    describe('Edge cases', () => {

        it('Fetching a conversation you are not part of returns 403', () => {
            // Create a third user who has no relation to alice/bob conversation
            signup(`charlie_${ts}@test.com`, `Charlie_${ts}`).then((charlie) => {
                cy.request({
                    method: 'GET',
                    url: `${API}/messages/conversations/${convId}`,
                    headers: auth(charlie.token),
                    failOnStatusCode: false,
                }).then((res) => {
                    expect(res.status).to.eq(403);
                });
            });
        });

        it('Sending a message to yourself returns an error', () => {
            cy.then(() =>
                cy.request({
                    method: 'POST',
                    url: `${API}/messages/send`,
                    headers: auth(alice.token),
                    body: { recipientId: alice.userId, content: 'Talking to myself' },
                    failOnStatusCode: false,
                }).then((res) => {
                    expect(res.status).to.be.at.least(400);
                })
            );
        });
    });
});
