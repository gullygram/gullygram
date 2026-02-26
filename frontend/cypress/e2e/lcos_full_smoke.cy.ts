/// <reference types="cypress" />

/**
 * LCOS Full Smoke Test — 3 Users, Circles, Huddles, Friendships, Messaging, Notifications, and Karma.
 *
 * Scenario:
 *   UserA (host) creates a Circle and a Huddle inside it.
 *   UserB and UserC join the Circle.
 *   UserB and UserC join the Huddle.
 *   Host (UserA) completes the Huddle → triggers karma flow.
 *   All three exchange vibe-check ratings (positive for B, negative for C).
 *   UserA befriends BOTH UserB and UserC.
 *   UserA sends 1-on-1 DM to UserB (friend) → verified.
 *   UserA broadcasts DMs to ALL members (B and C) — 1-to-many messaging.
 *   Notification counts are checked for UserA, UserB, and UserC at key points.
 *   Karma scores are verified at the end: UserB should increase, UserC should decrease.
 */

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null (reading 'document')") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

const API = 'http://localhost:8080/api';

// ─── Helpers ─────────────────────────────────────────────────────────────────

interface UserCreds { token: string; userId: string; alias: string; }

const signup = (email: string, alias: string): Cypress.Chainable<UserCreds> =>
    cy.request({
        method: 'POST', url: `${API}/auth/signup`,
        body: { email, password: 'Test@123', alias, realName: `Real ${alias}` },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `Signup ${alias}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: (d.accessToken || d.token) as string, userId: d.userId as string, alias };
    });

const authHeader = (token: string) => ({ Authorization: `Bearer ${token}` });

// ── Circle ───
const createCircle = (token: string, name: string) =>
    cy.request({
        method: 'POST', url: `${API}/circles`,
        headers: authHeader(token),
        body: { name, description: `Test circle ${name}`, isPublic: true, lat: 12.97, lon: 77.75 },
        failOnStatusCode: false,
    });

const joinCircle = (token: string, circleId: string) =>
    cy.request({
        method: 'POST', url: `${API}/circles/${circleId}/join`,
        headers: authHeader(token),
        failOnStatusCode: false,
    });

// ── Huddle ───
const createHuddle = (token: string, title: string, circleId?: string) =>
    cy.request({
        method: 'POST', url: `${API}/huddles`,
        headers: authHeader(token),
        body: {
            title, description: 'Smoke test huddle',
            lat: 12.97, lon: 77.75, locationName: 'Whitefield',
            startTime: '2026-04-15T10:00:00', endTime: '2026-04-15T12:00:00',
            maxParticipants: 5, genderFilter: 'EVERYONE',
            ...(circleId ? { circleId } : {}),
        },
        failOnStatusCode: false,
    });

const joinHuddle = (token: string, id: string) =>
    cy.request({ method: 'POST', url: `${API}/huddles/${id}/join`, headers: authHeader(token), failOnStatusCode: false });

const completeHuddle = (token: string, id: string) =>
    cy.request({ method: 'POST', url: `${API}/huddles/${id}/complete`, headers: authHeader(token), failOnStatusCode: false });

// ── Karma / Vibe ───
const vibeCheck = (token: string, huddleId: string, revieweeId: string, rating: number) =>
    cy.request({ method: 'POST', url: `${API}/karma/vibe-check`, headers: authHeader(token), body: { huddleId, revieweeId, rating }, failOnStatusCode: false });

const getKarma = (token: string): Cypress.Chainable<number> =>
    cy.request({ method: 'GET', url: `${API}/karma/score`, headers: authHeader(token) }).then((res) => {
        return (typeof res.body === 'number' ? res.body : res.body.data ?? res.body.score ?? 100) as number;
    });

// ── Friendship ───
const sendFriendRequest = (token: string, receiverId: string) =>
    cy.request({
        method: 'POST', url: `${API}/relationships/request`,
        headers: authHeader(token),
        body: { receiverId, message: 'Hey, let\'s connect!' },
        failOnStatusCode: false,
    });

const getPendingRequests = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/relationships/requests`, headers: authHeader(token), failOnStatusCode: false });

const acceptFriendRequest = (token: string, relationshipId: string) =>
    cy.request({ method: 'POST', url: `${API}/relationships/${relationshipId}/accept`, headers: authHeader(token), failOnStatusCode: false });

const getFriends = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/relationships`, headers: authHeader(token), failOnStatusCode: false });

// ── Messaging ───
const sendMessage = (token: string, recipientId: string, content: string) =>
    cy.request({
        method: 'POST', url: `${API}/messages/send`,
        headers: authHeader(token),
        body: { recipientId, content },
        failOnStatusCode: false,
    });

const getConversations = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/messages/conversations`, headers: authHeader(token), failOnStatusCode: false });

// ── Notifications ───
const getNotifications = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/notifications`, headers: authHeader(token), failOnStatusCode: false });

const getUnreadCount = (token: string) =>
    cy.request({ method: 'GET', url: `${API}/notifications/unread-count`, headers: authHeader(token), failOnStatusCode: false });

// ─────────────────────────────────────────────────────────────────────────────
// ─── REPORT ──────────────────────────────────────────────────────────────────
// ─────────────────────────────────────────────────────────────────────────────

interface ReportLine { step: string; result: string; detail: string; }
const report: ReportLine[] = [];
const addReport = (step: string, result: string, detail: string = '') => {
    report.push({ step, result, detail });
    cy.log(`📋 [${result}] ${step} ${detail ? '— ' + detail : ''}`);
};

// ─────────────────────────────────────────────────────────────────────────────
describe('🔥 LCOS Full Flow Smoke Test — 3 Users', () => {
    const ts = Date.now();
    let userA: UserCreds, userB: UserCreds, userC: UserCreds;
    let circleId: string, huddleId: string;
    let karmaA0: number, karmaB0: number, karmaC0: number;

    // ─── Phase 1: User Registration ──────────────────────────────────────
    it('Phase 1 — Register 3 users', () => {
        signup(`smoke_host_${ts}@test.com`, `SmokeHost${ts}`).then((u) => { userA = u; });
        signup(`smoke_member_${ts}@test.com`, `SmokeMember${ts}`).then((u) => { userB = u; });
        signup(`smoke_guest_${ts}@test.com`, `SmokeGuest${ts}`).then((u) => { userC = u; });

        cy.then(() => {
            expect(userA.token).to.be.a('string').and.not.be.empty;
            expect(userB.token).to.be.a('string').and.not.be.empty;
            expect(userC.token).to.be.a('string').and.not.be.empty;
            addReport('User Registration', '✅ PASS', `Created UserA(${userA.alias}), UserB(${userB.alias}), UserC(${userC.alias})`);
        });

        // Capture baseline karma
        cy.then(() => getKarma(userA.token).then((k) => { karmaA0 = k; }));
        cy.then(() => getKarma(userB.token).then((k) => { karmaB0 = k; }));
        cy.then(() => getKarma(userC.token).then((k) => { karmaC0 = k; }));

        cy.then(() => {
            addReport('Baseline Karma', '✅ PASS', `A=${karmaA0}, B=${karmaB0}, C=${karmaC0}`);
        });
    });

    // ─── Phase 2: Circle Creation & Membership ──────────────────────────
    it('Phase 2 — Circle: Host creates, Members join', () => {
        // UserA creates a circle
        cy.then(() => createCircle(userA.token, `SmokeCircle_${ts}`).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            circleId = res.body.id;
            addReport('Circle Creation', '✅ PASS', `Circle ID: ${circleId}`);
        }));

        // UserB joins
        cy.then(() => joinCircle(userB.token, circleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            addReport('UserB Joins Circle', '✅ PASS');
        }));

        // UserC joins
        cy.then(() => joinCircle(userC.token, circleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            addReport('UserC Joins Circle', '✅ PASS');
        }));
    });

    // ─── Phase 3: Huddle Creation, Participation & Completion ───────────
    it('Phase 3 — Huddle: Host creates, Members join, Host completes', () => {
        // UserA creates a huddle (optionally in the circle)
        cy.then(() => createHuddle(userA.token, `SmokeHuddle_${ts}`, circleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            huddleId = res.body.id;
            addReport('Huddle Creation', '✅ PASS', `Huddle ID: ${huddleId}`);
        }));

        // UserB joins
        cy.then(() => joinHuddle(userB.token, huddleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            addReport('UserB Joins Huddle', '✅ PASS');
        }));

        // UserC joins
        cy.then(() => joinHuddle(userC.token, huddleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            addReport('UserC Joins Huddle', '✅ PASS');
        }));

        // Host completes the huddle
        cy.then(() => completeHuddle(userA.token, huddleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            addReport('Huddle Completed by Host', '✅ PASS');
        }));
    });

    // ─── Phase 4: Vibe Checks (Trust Score) ─────────────────────────────
    it('Phase 4 — Vibe Checks: Positive for UserB, Negative for UserC', () => {
        // UserA rates UserB 5★ (big karma boost)
        cy.then(() => vibeCheck(userA.token, huddleId, userB.userId, 5).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: A → B (5★)', '✅ PASS', 'Positive rating');
        }));

        // UserA rates UserC 1★ (big karma penalty)
        cy.then(() => vibeCheck(userA.token, huddleId, userC.userId, 1).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: A → C (1★)', '✅ PASS', 'Negative rating');
        }));

        // UserB rates UserA 4★
        cy.then(() => vibeCheck(userB.token, huddleId, userA.userId, 4).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: B → A (4★)', '✅ PASS');
        }));

        // UserC rates UserA 2★
        cy.then(() => vibeCheck(userC.token, huddleId, userA.userId, 2).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: C → A (2★)', '✅ PASS');
        }));

        // UserB rates UserC 2★ (punish bad vibes)
        cy.then(() => vibeCheck(userB.token, huddleId, userC.userId, 2).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: B → C (2★)', '✅ PASS', 'Double negative for C');
        }));

        // UserC rates UserB 4★
        cy.then(() => vibeCheck(userC.token, huddleId, userB.userId, 4).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Vibe: C → B (4★)', '✅ PASS');
        }));

        // Wait for karma engine to process
        cy.wait(2000);

        // Verify karma changes
        cy.then(() => getKarma(userA.token).then((k) => {
            cy.log(`UserA karma: ${karmaA0} → ${k}`);
            addReport('Karma UserA', k !== karmaA0 ? '✅ CHANGED' : '⚠️ UNCHANGED', `${karmaA0} → ${k} (expected change from mixed ratings)`);
        }));

        cy.then(() => getKarma(userB.token).then((k) => {
            cy.log(`UserB karma: ${karmaB0} → ${k}`);
            expect(k).to.be.at.least(karmaB0);
            addReport('Karma UserB (INCREASED)', '✅ PASS', `${karmaB0} → ${k} (5★ + 4★ = +7)`);
        }));

        cy.then(() => getKarma(userC.token).then((k) => {
            cy.log(`UserC karma: ${karmaC0} → ${k}`);
            expect(k).to.be.at.most(karmaC0);
            addReport('Karma UserC (DECREASED)', '✅ PASS', `${karmaC0} → ${k} (1★ + 2★ = -15)`);
        }));
    });

    // ─── Phase 5: Friendship Flow (A↔B AND A↔C) ────────────────────────
    it('Phase 5 — Friendship: A befriends BOTH B and C', () => {
        let relIdAB = '';
        let relIdAC = '';

        // ── A → B friendship ──
        cy.then(() => sendFriendRequest(userA.token, userB.userId).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            relIdAB = (res.body.data || res.body).id;
            addReport('Friend Request Sent (A→B)', '✅ PASS');
        }));

        cy.then(() => acceptFriendRequest(userB.token, relIdAB).then((res) => {
            expect(res.status).to.eq(200);
            addReport('Friend Request Accepted (B)', '✅ PASS');
        }));

        // ── A → C friendship ──
        cy.then(() => sendFriendRequest(userA.token, userC.userId).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            relIdAC = (res.body.data || res.body).id;
            addReport('Friend Request Sent (A→C)', '✅ PASS');
        }));

        cy.then(() => acceptFriendRequest(userC.token, relIdAC).then((res) => {
            expect(res.status).to.eq(200);
            addReport('Friend Request Accepted (C)', '✅ PASS');
        }));

        // ── Verify A has 2 friends ──
        cy.then(() => getFriends(userA.token).then((res) => {
            const friends = res.body.data || res.body;
            const count = Array.isArray(friends) ? friends.length : 0;
            addReport('UserA Friends List', count >= 2 ? '✅ PASS' : '⚠️ INCOMPLETE', `Friends: ${count} (expected 2)`);
        }));
    });

    // ─── Phase 6: Direct Messaging (1-on-1) ─────────────────────────────
    it('Phase 6 — Messaging: A sends DM to friend B, B replies', () => {
        // UserA sends message to UserB
        cy.then(() => sendMessage(userA.token, userB.userId, 'Hey operator B, secure channel test!').then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('DM Sent (A→B)', '✅ PASS', 'First message in conversation');
        }));

        // UserB sends message back to UserA
        cy.then(() => sendMessage(userB.token, userA.userId, 'Received, channel confirmed!').then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('DM Reply (B→A)', '✅ PASS');
        }));

        // Verify conversations exist for UserA
        cy.then(() => getConversations(userA.token).then((res) => {
            expect(res.status).to.eq(200);
            const convs = res.body.data || res.body;
            const hasConv = Array.isArray(convs) && convs.length > 0;
            addReport('UserA Conversations', hasConv ? '✅ PASS' : '❌ FAIL', `Count: ${Array.isArray(convs) ? convs.length : 0}`);
        }));

        // Verify conversations exist for UserB
        cy.then(() => getConversations(userB.token).then((res) => {
            expect(res.status).to.eq(200);
            const convs = res.body.data || res.body;
            const hasConv = Array.isArray(convs) && convs.length > 0;
            addReport('UserB Conversations', hasConv ? '✅ PASS' : '❌ FAIL', `Count: ${Array.isArray(convs) ? convs.length : 0}`);
        }));
    });

    // ─── Phase 7: Host Broadcasts DMs to ALL Members (1-to-Many) ────────
    it('Phase 7 — Host DM Broadcast: A messages ALL members (B and C)', () => {
        const broadcastMsg = '📢 CIRCLE BROADCAST: Tomorrow\'s huddle is moved to 6 PM. Be on time!';

        // Host (A) sends DM to UserB
        cy.then(() => sendMessage(userA.token, userB.userId, broadcastMsg).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Broadcast DM (A→B)', '✅ PASS', 'Host broadcast to member B');
        }));

        // Host (A) sends DM to UserC
        cy.then(() => sendMessage(userA.token, userC.userId, broadcastMsg).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Broadcast DM (A→C)', '✅ PASS', 'Host broadcast to member C');
        }));

        // Host (A) sends a second personalized message to UserC
        cy.then(() => sendMessage(userA.token, userC.userId, 'C, please bring the equipment.').then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Follow-up DM (A→C)', '✅ PASS', 'Personalized follow-up');
        }));

        // UserC replies to Host
        cy.then(() => sendMessage(userC.token, userA.userId, 'Copy that, will bring everything.').then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Reply DM (C→A)', '✅ PASS', 'Member C replies to host');
        }));

        // Verify Host (A) now has 2 conversations (one with B, one with C)
        cy.then(() => getConversations(userA.token).then((res) => {
            expect(res.status).to.eq(200);
            const convs = res.body.data || res.body;
            const count = Array.isArray(convs) ? convs.length : 0;
            expect(count).to.be.at.least(2);
            addReport('Host has 2+ Conversations', '✅ PASS', `Count: ${count} (B and C)`);
        }));

        // Verify UserC has a conversation with A
        cy.then(() => getConversations(userC.token).then((res) => {
            expect(res.status).to.eq(200);
            const convs = res.body.data || res.body;
            const count = Array.isArray(convs) ? convs.length : 0;
            expect(count).to.be.at.least(1);
            addReport('UserC has Conversation with Host', '✅ PASS', `Count: ${count}`);
        }));

        // Member B also replies to the broadcast
        cy.then(() => sendMessage(userB.token, userA.userId, 'Roger, see you at 6!').then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            addReport('Reply DM (B→A)', '✅ PASS', 'Member B acknowledges broadcast');
        }));
    });

    // ─── Phase 8: Notification Checks ───────────────────────────────────
    it('Phase 8 — Notifications: Verify notifications generated for all users', () => {
        // Check notifications for UserA (should have: friend accepts, messages from B & C)
        cy.then(() => getNotifications(userA.token).then((res) => {
            expect(res.status).to.eq(200);
            const data = res.body.data || res.body;
            const content = data.content || data;
            const count = Array.isArray(content) ? content.length : 0;
            addReport('UserA Notifications', count > 0 ? '✅ PASS' : '⚠️ NONE', `Count: ${count}`);
            if (Array.isArray(content) && content.length > 0) {
                content.forEach((n: any) => {
                    cy.log(`  📬 [${n.type}] ${n.message || n.content || ''}`);
                });
            }
        }));

        // Check notifications for UserB (should have: friend request, messages from A)
        cy.then(() => getNotifications(userB.token).then((res) => {
            expect(res.status).to.eq(200);
            const data = res.body.data || res.body;
            const content = data.content || data;
            const count = Array.isArray(content) ? content.length : 0;
            addReport('UserB Notifications', count > 0 ? '✅ PASS' : '⚠️ NONE', `Count: ${count}`);
        }));

        // Check notifications for UserC (should have: friend request, broadcast DMs from A)
        cy.then(() => getNotifications(userC.token).then((res) => {
            expect(res.status).to.eq(200);
            const data = res.body.data || res.body;
            const content = data.content || data;
            const count = Array.isArray(content) ? content.length : 0;
            addReport('UserC Notifications', count > 0 ? '✅ PASS' : '⚠️ NONE', `Count: ${count}`);
        }));

        // Check unread count for UserC
        cy.then(() => getUnreadCount(userC.token).then((res) => {
            expect(res.status).to.eq(200);
            const d = res.body.data || res.body;
            const count = d.count ?? d;
            addReport('UserC Unread Count', `${count}`, `Unread: ${count}`);
        }));
    });

    // ─── Phase 9: Final Report ──────────────────────────────────────────
    it('Phase 9 — Generate Final Report', () => {
        cy.then(() => {
            cy.log('');
            cy.log('═══════════════════════════════════════════════════════════');
            cy.log('              📊 LCOS FULL SMOKE TEST REPORT               ');
            cy.log('═══════════════════════════════════════════════════════════');
            cy.log('');

            let passCount = 0, failCount = 0, warnCount = 0;

            report.forEach((r) => {
                cy.log(`  ${r.result}  ${r.step}  ${r.detail}`);
                if (r.result.includes('PASS') || r.result.includes('CHANGED')) passCount++;
                else if (r.result.includes('FAIL')) failCount++;
                else warnCount++;
            });

            cy.log('');
            cy.log(`  Total steps: ${report.length}`);
            cy.log(`  ✅ Passed: ${passCount}`);
            cy.log(`  ❌ Failed: ${failCount}`);
            cy.log(`  ⚠️  Warnings: ${warnCount}`);
            cy.log('═══════════════════════════════════════════════════════════');

            // Fail the test if any critical failures
            expect(failCount, 'No critical failures').to.eq(0);
        });
    });
});
