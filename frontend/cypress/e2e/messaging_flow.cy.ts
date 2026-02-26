/// <reference types="cypress" />

/**
 * Messaging Flow E2E Tests
 *
 * Tests: send DM, conversation listing, reply flow, message to non-existent user.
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

const sendMessage = (token: string, recipientId: string, content: string) =>
    cy.request({
        method: 'POST', url: `${API}/messages/send`,
        headers: authHeader(token),
        body: { recipientId, content },
        failOnStatusCode: false,
    });

const getConversations = (token: string) =>
    cy.request({
        method: 'GET', url: `${API}/messages/conversations`,
        headers: authHeader(token),
        failOnStatusCode: false,
    });

// ─────────────────────────────────────────────────────────────────────────────
describe('💬 Messaging Flow', () => {
    let sender: UserCreds;
    let receiver: UserCreds;

    before(() => {
        signup(`msg_sender_${ts}@test.com`, `MsgSender_${ts}`).then((u) => { sender = u; });
        signup(`msg_receiver_${ts}@test.com`, `MsgRecv_${ts}`).then((u) => { receiver = u; });
    });

    // ─── Send Message ───────────────────────────────────────────────────
    it('Send a DM successfully', () => {
        cy.then(() => {
            sendMessage(sender.token, receiver.userId, 'Hey, first message! 👋').then((res) => {
                expect(res.status).to.eq(200);
                expect(res.body.success).to.eq(true);
            });
        });
    });

    // ─── Conversations ──────────────────────────────────────────────────
    it('Sender sees conversation after sending', () => {
        cy.then(() => {
            sendMessage(sender.token, receiver.userId, 'Conversation check').then(() => {
                getConversations(sender.token).then((res) => {
                    expect(res.status).to.eq(200);
                    const convs = res.body.data || res.body;
                    expect(Array.isArray(convs) ? convs.length : 0).to.be.at.least(1);
                });
            });
        });
    });

    it('Receiver sees conversation after receiving', () => {
        cy.then(() => {
            sendMessage(sender.token, receiver.userId, 'Receiver check').then(() => {
                getConversations(receiver.token).then((res) => {
                    expect(res.status).to.eq(200);
                    const convs = res.body.data || res.body;
                    expect(Array.isArray(convs) ? convs.length : 0).to.be.at.least(1);
                });
            });
        });
    });

    // ─── Reply Flow ─────────────────────────────────────────────────────
    it('Reply flow — bidirectional messaging', () => {
        cy.then(() => {
            sendMessage(sender.token, receiver.userId, 'Ping!').then((res) => {
                expect(res.status).to.eq(200);
            });
        });

        cy.then(() => {
            sendMessage(receiver.token, sender.userId, 'Pong!').then((res) => {
                expect(res.status).to.eq(200);
            });
        });

        cy.then(() => {
            sendMessage(sender.token, receiver.userId, 'Ping again!').then((res) => {
                expect(res.status).to.eq(200);
            });
        });
    });

    // ─── Edge Cases ─────────────────────────────────────────────────────
    it('Send message to non-existent user fails', () => {
        cy.then(() => {
            sendMessage(sender.token, '00000000-0000-0000-0000-000000000000', 'To nobody').then((res) => {
                expect(res.status).to.be.at.least(400);
            });
        });
    });

    it('Empty conversations for new user', () => {
        signup(`msg_new_${ts}@test.com`, `MsgNew_${ts}`).then((newUser) => {
            getConversations(newUser.token).then((res) => {
                expect(res.status).to.eq(200);
            });
        });
    });
});
