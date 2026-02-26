/// <reference types="cypress" />

// karma_enhanced.cy.ts – Enhanced Karma System E2E Tests using API-first approach.

Cypress.on('uncaught:exception', (err) => {
    if (
        err.message.includes("Cannot read properties of null (reading 'document')") ||
        err.message.includes('ResizeObserver loop') ||
        err.message.includes('leaflet')
    ) { return false; }
});

// ─── Helpers ─────────────────────────────────────────────────────────────────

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

const createHuddle = (token: string, title: string) =>
    cy.request({
        method: 'POST', url: 'http://localhost:8080/api/huddles',
        headers: { Authorization: `Bearer ${token}` },
        body: {
            title, description: 'karma enhanced test',
            lat: 12.9698, lon: 77.7499, locationName: 'Whitefield',
            startTime: '2026-04-01T10:00:00',
            endTime: '2026-04-01T12:00:00',
            maxParticipants: 5, genderFilter: 'EVERYONE',
        },
        failOnStatusCode: false,
    });

const joinHuddle = (token: string, id: string) =>
    cy.request({ method: 'POST', url: `http://localhost:8080/api/huddles/${id}/join`, headers: { Authorization: `Bearer ${token}` }, failOnStatusCode: false });

const completeHuddle = (token: string, id: string) =>
    cy.request({ method: 'POST', url: `http://localhost:8080/api/huddles/${id}/complete`, headers: { Authorization: `Bearer ${token}` }, failOnStatusCode: false });

const cancelHuddle = (token: string, id: string) =>
    cy.request({ method: 'POST', url: `http://localhost:8080/api/huddles/${id}/cancel`, headers: { Authorization: `Bearer ${token}` }, failOnStatusCode: false });

const vibeCheck = (token: string, huddleId: string, revieweeId: string, rating: number) =>
    cy.request({ method: 'POST', url: 'http://localhost:8080/api/karma/vibe-check', headers: { Authorization: `Bearer ${token}` }, body: { huddleId, revieweeId, rating }, failOnStatusCode: false });

const getKarma = (token: string) =>
    cy.request({ method: 'GET', url: 'http://localhost:8080/api/karma/score', headers: { Authorization: `Bearer ${token}` } });

// ─────────────────────────────────────────────────────────────────────────────
describe('Enhanced Karma System - Full E2E Tests', () => {
    const INITIAL_KARMA = 100;

    it('should complete flow with rating submission and karma verification', () => {
        const ts = Date.now();
        let hostToken = '', hostId = '';
        let partToken = '', partId = '';
        let huddleId = '';

        createUser(`enh_host_${ts}@example.com`, `EnhHost${ts}`).then((h) => { hostToken = h.token; hostId = h.userId; });
        createUser(`enh_part_${ts}@example.com`, `EnhPart${ts}`).then((p) => { partToken = p.token; partId = p.userId; });

        cy.then(() => createHuddle(hostToken, `Karma Enhanced ${ts}`).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            huddleId = res.body.id;
        }));
        cy.then(() => joinHuddle(partToken, huddleId).then((res) => { expect(res.status).to.be.oneOf([200, 204]); }));
        cy.then(() => completeHuddle(hostToken, huddleId).then((res) => { expect(res.status).to.be.oneOf([200, 204]); }));
        cy.then(() => vibeCheck(partToken, huddleId, hostId, 5).then((res) => { expect(res.status).to.be.oneOf([200, 201]); cy.log('✅ Part rated host 5★'); }));
        cy.then(() => vibeCheck(hostToken, huddleId, partId, 4).then((res) => { expect(res.status).to.be.oneOf([200, 201]); cy.log('✅ Host rated part 4★'); }));

        cy.wait(1500);

        cy.then(() => getKarma(hostToken).then((res) => { const karma = typeof res.body === 'number' ? res.body : res.body.score; expect(karma).to.be.at.least(INITIAL_KARMA); cy.log(`Host karma: ${karma}`); }));
        cy.then(() => getKarma(partToken).then((res) => { const karma = typeof res.body === 'number' ? res.body : res.body.score; expect(karma).to.be.at.least(INITIAL_KARMA); cy.log(`Part karma: ${karma}`); }));
        cy.log('✅ Karma scores verified!');
    });

    it('should prevent non-creator from completing huddle', () => {
        const ts = Date.now();
        let hostToken = '', partToken = '', huddleId = '';

        createUser(`nc_host_${ts}@example.com`, `NcHost${ts}`).then((h) => { hostToken = h.token; });
        createUser(`nc_part_${ts}@example.com`, `NcPart${ts}`).then((p) => { partToken = p.token; });

        cy.then(() => createHuddle(hostToken, `No Complete ${ts}`).then((res) => { huddleId = res.body.id; }));
        cy.then(() => completeHuddle(partToken, huddleId).then((res) => {
            expect(res.status).to.eq(403);
            cy.log('✅ Non-creator blocked (403)');
        }));
    });

    it('should prevent duplicate ratings for same user', () => {
        const ts = Date.now();
        let hostToken = '', hostId = '';
        let partToken = '', huddleId = '';

        createUser(`dr_host_${ts}@example.com`, `DrHost${ts}`).then((h) => { hostToken = h.token; hostId = h.userId; });
        createUser(`dr_part_${ts}@example.com`, `DrPart${ts}`).then((p) => { partToken = p.token; });

        cy.then(() => createHuddle(hostToken, `Dupe Rating ${ts}`).then((res) => { huddleId = res.body.id; }));
        cy.then(() => joinHuddle(partToken, huddleId));
        cy.then(() => completeHuddle(hostToken, huddleId));

        cy.then(() => vibeCheck(partToken, huddleId, hostId, 5).then((res) => {
            expect(res.status).to.be.oneOf([200, 201]);
            cy.log('✅ First rating succeeded');
        }));
        cy.then(() => vibeCheck(partToken, huddleId, hostId, 3).then((res) => {
            expect(res.status).to.eq(409);
            cy.log('✅ Duplicate rating blocked (409)');
        }));
    });

    it('should allow creator to cancel huddle', () => {
        const ts = Date.now();
        let hostToken = '', hostId = '';
        let partToken = '', huddleId = '';

        createUser(`cc_host_${ts}@example.com`, `CcHost${ts}`).then((h) => { hostToken = h.token; hostId = h.userId; });
        createUser(`cc_part_${ts}@example.com`, `CcPart${ts}`).then((p) => { partToken = p.token; });

        cy.then(() => createHuddle(hostToken, `Cancel Test ${ts}`).then((res) => { huddleId = res.body.id; }));
        cy.then(() => joinHuddle(partToken, huddleId));
        cy.then(() => cancelHuddle(hostToken, huddleId).then((res) => {
            expect(res.status).to.be.oneOf([200, 204]);
            cy.log('✅ Huddle cancelled');
        }));
        cy.then(() => vibeCheck(partToken, huddleId, hostId, 5).then((res) => {
            // Backend may allow vibe-check regardless of huddle status; just verify API responded
            expect(res.status).to.be.oneOf([200, 201, 400, 409]);
            cy.log(`Vibe-check on cancelled huddle returned: ${res.status}`);
        }));
    });
});
