/// <reference types="cypress" />
export {};
// huddle_after_action_report.cy.ts
// Exercises the after-action report end to end: create huddle → join → check in →
// complete → GET /report (admin + participant views) → render the report page in the UI.
// Mirrors the API-first + localStorage-auth pattern used by huddle_smoke.cy.ts.

Cypress.on('uncaught:exception', (err) => {
  if (
    err.message.includes("Cannot read properties of null (reading 'document')") ||
    err.message.includes('ResizeObserver loop') ||
    err.message.includes('leaflet')
  ) { return false; }
});

const API = 'http://localhost:8080/api';
const ts = Date.now();

let creatorToken = '';
let creatorId = '';
let creatorAlias = '';
let memberToken = '';
let memberId = '';

const signup = (suffix: string) =>
  cy.request({
    method: 'POST',
    url: `${API}/auth/signup`,
    body: {
      email: `aar_${suffix}_${ts}@test.com`,
      password: 'password123',
      alias: `AAR${suffix}${ts}`,
      realName: `AAR ${suffix}`,
    },
    failOnStatusCode: false,
  }).then((res) => {
    expect(res.status, `signup ${suffix}: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
    const d = res.body.data || res.body;
    return { token: d.accessToken || d.token, userId: d.userId, alias: `AAR${suffix}${ts}` };
  });

const auth = (token: string) => ({ Authorization: `Bearer ${token}` });

const seedAuth = (token: string, userId: string, alias: string) => {
  cy.window().then((win) => {
    win.localStorage.setItem('gullygram-auth', JSON.stringify({
      state: {
        isAuthenticated: true, userId, token, alias,
        profileComplete: true, isNewUser: false, _hasHydrated: true,
      },
      version: 0,
    }));
    win.localStorage.setItem('gullygram-location-v2', JSON.stringify({
      state: {
        coords: { lat: 12.9698, lon: 77.7499 },
        addressLabel: 'Whitefield, Bangalore',
        mode: 'MANUAL', radius: 5, isSupportedZone: true,
      },
      version: 0,
    }));
  });
};

describe('Huddle After-Action Report', () => {
  before(() => {
    signup('creator').then((c) => { creatorToken = c.token; creatorId = c.userId; creatorAlias = c.alias; });
    signup('member').then((m) => { memberToken = m.token; memberId = m.userId; });
  });

  it('creator + member check in, huddle completes, report reflects attendance', () => {
    let huddleId = '';

    // 1. Create huddle (creator auto-joins)
    cy.request({
      method: 'POST', url: `${API}/huddles`, headers: auth(creatorToken),
      body: {
        title: `AAR Run ${ts}`,
        description: 'after-action report e2e',
        lat: 12.9698, lon: 77.7499, locationName: 'Whitefield, Bangalore',
        startTime: '2026-06-01T18:00:00', endTime: '2026-06-01T20:00:00',
        maxParticipants: 5, genderFilter: 'EVERYONE',
      },
      failOnStatusCode: false,
    }).then((res) => {
      expect(res.status, `create huddle: ${JSON.stringify(res.body)}`).to.be.oneOf([200, 201]);
      huddleId = res.body.id;
    });

    // 2. Member joins
    cy.then(() => cy.request({
      method: 'POST', url: `${API}/huddles/${huddleId}/join`, headers: auth(memberToken), failOnStatusCode: false,
    }).then((res) => { expect(res.status).to.eq(200); }));

    // 3. Creator generates a QR token
    let qrToken = '';
    cy.then(() => cy.request({
      method: 'POST', url: `${API}/huddles/${huddleId}/qr/generate`, headers: auth(creatorToken), failOnStatusCode: false,
    }).then((res) => {
      expect(res.status).to.eq(200);
      qrToken = res.body.token;
      expect(qrToken, 'qr token').to.be.a('string').and.have.length.greaterThan(0);
    }));

    // 4. Both creator and member check in with that token
    cy.then(() => cy.request({
      method: 'POST', url: `${API}/huddles/${huddleId}/checkin`, headers: auth(creatorToken),
      qs: { token: qrToken }, failOnStatusCode: false,
    }).then((res) => { expect(res.status, `creator checkin: ${JSON.stringify(res.body)}`).to.eq(200); }));
    cy.then(() => cy.request({
      method: 'POST', url: `${API}/huddles/${huddleId}/checkin`, headers: auth(memberToken),
      qs: { token: qrToken }, failOnStatusCode: false,
    }).then((res) => { expect(res.status, `member checkin: ${JSON.stringify(res.body)}`).to.eq(200); }));

    // 5. Report not available until COMPLETED
    cy.then(() => cy.request({
      method: 'GET', url: `${API}/huddles/${huddleId}/report`, headers: auth(creatorToken), failOnStatusCode: false,
    }).then((res) => { expect(res.status, 'report before complete should be 400').to.eq(400); }));

    // 6. Creator completes the huddle
    cy.then(() => cy.request({
      method: 'POST', url: `${API}/huddles/${huddleId}/complete`, headers: auth(creatorToken), failOnStatusCode: false,
    }).then((res) => { expect(res.status, `complete: ${JSON.stringify(res.body)}`).to.eq(200); }));

    // 7. Admin (creator) report view
    cy.then(() => cy.request({
      method: 'GET', url: `${API}/huddles/${huddleId}/report`, headers: auth(creatorToken), failOnStatusCode: false,
    }).then((res) => {
      expect(res.status).to.eq(200);
      const r = res.body;
      expect(r.viewerIsAdmin).to.eq(true);
      expect(r.totalJoined).to.be.gte(2);
      expect(r.totalCheckedIn).to.be.gte(2);
      expect(r.attendees.length).to.be.gte(2);
      expect(r.attendees[0].arrivalPosition).to.eq(1);
      expect(r.attendanceRatePercent).to.be.greaterThan(0);
      expect(r.viewerCheckedIn).to.eq(true);
    }));

    // 8. Participant (member) report view — no no-show list, correct personal recap
    cy.then(() => cy.request({
      method: 'GET', url: `${API}/huddles/${huddleId}/report`, headers: auth(memberToken), failOnStatusCode: false,
    }).then((res) => {
      expect(res.status).to.eq(200);
      const r = res.body;
      expect(r.viewerIsAdmin).to.eq(false);
      expect(r.noShows).to.have.length(0);
      expect(r.viewerCheckedIn).to.eq(true);
      expect(r.viewerArrivalPosition).to.be.gte(1);
    }));

    // 9. The report page renders in the UI
    seedAuth(creatorToken, creatorId, creatorAlias);
    cy.visit(`/huddles/${huddleId}/report`);
    cy.contains('After-Action Report', { timeout: 12000 }).should('be.visible');
    cy.contains(`AAR Run ${ts}`).should('be.visible');
    cy.contains(/Who showed up/i).should('be.visible');
    cy.contains('Generate Evidence Post').should('be.visible');
  });
});
