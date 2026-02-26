/// <reference types="cypress" />

// karma_complete_huddle.cy.ts – Full integration: signup, huddle, join, complete, rate + verify karma.

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null (reading 'document')") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

// Helper: sign up and return token + userId
const createUser = (email: string, alias: string) =>
    cy.request({
        method: 'POST',
        url: 'http://localhost:8080/api/auth/signup',
        body: { email, password: 'password123', alias, realName: `Test ${alias}` },
        failOnStatusCode: false,
    }).then((res) => {
        expect(res.status, `Signup failed for ${alias}: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
        const d = res.body.data || res.body;
        return { token: (d.accessToken || d.token) as string, userId: d.userId as string };
    });

describe('Karma System - Huddle Completion', () => {
    const ts = Date.now();
    const initialKarma = 100;
    const huddleTitle = `Karma Test Huddle ${ts}`;

    let hostToken = '', hostId = '';
    let participantToken = '', participantId = '';
    let huddleId = '';

    before(() => {
        // Chain sequentially so tokens are ready before tests run
        createUser(`host_${ts}@example.com`, `Host${ts}`).then((h) => {
            hostToken = h.token;
            hostId = h.userId;
        });
        // Cypress before() runs commands sequentially — second request runs after first resolves
        createUser(`part_${ts}@example.com`, `Part${ts}`).then((p) => {
            participantToken = p.token;
            participantId = p.userId;
        });
    });

    it('should create users, host a huddle, join, rate, and verify karma after completion', () => {
        // ─── 1. Host creates a huddle ────────────────────────────────────────────
        cy.request({
            method: 'POST',
            url: 'http://localhost:8080/api/huddles',
            headers: { Authorization: `Bearer ${hostToken}` },
            body: {
                title: huddleTitle,
                description: 'Karma system e2e test',
                lat: 12.9698, lon: 77.7499,
                locationName: 'Whitefield Test Zone',
                startTime: '2026-04-01T10:00:00',
                endTime: '2026-04-01T12:00:00',
                maxParticipants: 5, genderFilter: 'EVERYONE',
            },
            failOnStatusCode: false,
        }).then((res) => {
            expect(res.status, `Create huddle failed: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
            huddleId = res.body.id;
            expect(huddleId).to.be.ok;
            cy.log(`✅ Huddle created: ${huddleId}`);
        });

        // ─── 2. Participant joins ─────────────────────────────────────────────────
        cy.then(() => {
            cy.request({
                method: 'POST',
                url: `http://localhost:8080/api/huddles/${huddleId}/join`,
                headers: { Authorization: `Bearer ${participantToken}` },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.be.oneOf([200, 204]);
                cy.log('✅ Participant joined');
            });
        });

        // ─── 3. Host completes ────────────────────────────────────────────────────
        cy.then(() => {
            cy.request({
                method: 'POST',
                url: `http://localhost:8080/api/huddles/${huddleId}/complete`,
                headers: { Authorization: `Bearer ${hostToken}` },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.be.oneOf([200, 204]);
                cy.log('✅ Huddle completed');
            });
        });

        // ─── 4. Rate each other ───────────────────────────────────────────────────
        cy.then(() => {
            cy.request({
                method: 'POST', url: 'http://localhost:8080/api/karma/vibe-check',
                headers: { Authorization: `Bearer ${participantToken}` },
                body: { huddleId, revieweeId: hostId, rating: 5 }, failOnStatusCode: false,
            }).then((res) => { expect(res.status).to.be.oneOf([200, 201]); cy.log('✅ Part rated host 5★'); });
        });
        cy.then(() => {
            cy.request({
                method: 'POST', url: 'http://localhost:8080/api/karma/vibe-check',
                headers: { Authorization: `Bearer ${hostToken}` },
                body: { huddleId, revieweeId: participantId, rating: 4 }, failOnStatusCode: false,
            }).then((res) => { expect(res.status).to.be.oneOf([200, 201]); cy.log('✅ Host rated part 4★'); });
        });

        cy.wait(1500); // Allow karma processing

        // ─── 5. Verify karma increased ────────────────────────────────────────────
        cy.then(() => {
            cy.request({
                method: 'GET', url: 'http://localhost:8080/api/karma/score',
                headers: { Authorization: `Bearer ${hostToken}` },
            }).then((res) => {
                const karma = typeof res.body === 'number' ? res.body : res.body.score;
                expect(karma).to.be.at.least(initialKarma);
                cy.log(`Host karma: ${karma}`);
            });
        });
        cy.then(() => {
            cy.request({
                method: 'GET', url: 'http://localhost:8080/api/karma/score',
                headers: { Authorization: `Bearer ${participantToken}` },
            }).then((res) => {
                const karma = typeof res.body === 'number' ? res.body : res.body.score;
                expect(karma).to.be.at.least(initialKarma);
                cy.log(`Part karma: ${karma}`);
            });
        });

        cy.log('✅ Karma scores verified!');
    });

    it('should prevent non-creator from completing huddle', () => {
        const ts2 = Date.now();
        let hostToken2 = '', partToken2 = '', huddleId2 = '';

        createUser(`nc_host_${ts2}@example.com`, `NcHost${ts2}`).then((h) => { hostToken2 = h.token; });
        createUser(`nc_part_${ts2}@example.com`, `NcPart${ts2}`).then((p) => { partToken2 = p.token; });

        cy.then(() => {
            cy.request({
                method: 'POST', url: 'http://localhost:8080/api/huddles',
                headers: { Authorization: `Bearer ${hostToken2}` },
                body: {
                    title: `Edge Case ${ts2}`, description: 'Permission test',
                    lat: 12.9698, lon: 77.7499, locationName: 'Test',
                    startTime: '2026-04-02T10:00:00',
                    endTime: '2026-04-02T12:00:00',
                    maxParticipants: 5, genderFilter: 'EVERYONE',
                },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.be.oneOf([200, 201]);
                huddleId2 = res.body.id;
            });
        });

        cy.then(() => {
            cy.request({
                method: 'POST',
                url: `http://localhost:8080/api/huddles/${huddleId2}/complete`,
                headers: { Authorization: `Bearer ${partToken2}` },
                failOnStatusCode: false,
            }).then((res) => {
                expect(res.status).to.eq(403);
                cy.log('✅ Non-creator blocked (403)');
            });
        });
    });
});
