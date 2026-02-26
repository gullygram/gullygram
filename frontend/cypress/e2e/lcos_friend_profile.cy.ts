// Helper for auth headers
const authHeader = (token: string) => ({
    'Authorization': `Bearer ${token}`
});

describe('🔥 LCOS Friendship Profile Visibility Test', () => {
    const API = 'http://localhost:8080/api';

    const generateUser = (prefix: string) => ({
        alias: `${prefix}_${Date.now()}`,
        email: `${prefix}_${Date.now()}@test.com`,
        password: 'Test@123',
        phone: `+1555${Math.floor(100000 + Math.random() * 900000)}`,
        lat: 40.7128,
        lon: -74.0060
    });

    const userAPayload = generateUser('smoke_host');
    const userBPayload = generateUser('smoke_member_b');
    const userCPayload = generateUser('smoke_guest_c');

    it('Executes Full Friendship Stack using nested thens', () => {
        cy.request('POST', `${API}/auth/signup`, userAPayload).then(() => {
            cy.request('POST', `${API}/auth/login`, { email: userAPayload.email, password: 'Test@123' }).then((resA) => {
                const tokenA = resA.body.data.accessToken;
                const userAId = resA.body.data.userId;

                cy.request('POST', `${API}/auth/signup`, userBPayload).then(() => {
                    cy.request('POST', `${API}/auth/login`, { email: userBPayload.email, password: 'Test@123' }).then((resB) => {
                        const tokenB = resB.body.data.accessToken;
                        const userBId = resB.body.data.userId;

                        cy.request('POST', `${API}/auth/signup`, userCPayload).then(() => {
                            cy.request('POST', `${API}/auth/login`, { email: userCPayload.email, password: 'Test@123' }).then((resC) => {
                                const tokenC = resC.body.data.accessToken;
                                const userCId = resC.body.data.userId;

                                // --- All 3 Users are registered, logged in, and available in closure ---

                                // A <-> B
                                cy.request({
                                    method: 'POST', url: `${API}/relationships/request`,
                                    headers: authHeader(tokenA),
                                    body: { receiverId: userBId, message: 'Squad' }
                                }).then((reqAB) => {
                                    const relIdAB = reqAB.body.data.id;
                                    cy.request({
                                        method: 'POST', url: `${API}/relationships/${relIdAB}/accept`,
                                        headers: authHeader(tokenB)
                                    }).then(() => {

                                        // A <-> C
                                        cy.request({
                                            method: 'POST', url: `${API}/relationships/request`,
                                            headers: authHeader(tokenA),
                                            body: { receiverId: userCId, message: 'Squad' }
                                        }).then((reqAC) => {
                                            const relIdAC = reqAC.body.data.id;
                                            cy.request({
                                                method: 'POST', url: `${API}/relationships/${relIdAC}/accept`,
                                                headers: authHeader(tokenC)
                                            }).then(() => {

                                                // B <-> C
                                                cy.request({
                                                    method: 'POST', url: `${API}/relationships/request`,
                                                    headers: authHeader(tokenB),
                                                    body: { receiverId: userCId, message: 'Squad' }
                                                }).then((reqBC) => {
                                                    const relIdBC = reqBC.body.data.id;
                                                    cy.request({
                                                        method: 'POST', url: `${API}/relationships/${relIdBC}/accept`,
                                                        headers: authHeader(tokenC)
                                                    }).then(() => {

                                                        // VERIFICATIONS

                                                        // User A profile stats
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships/counts`,
                                                            headers: authHeader(tokenA)
                                                        }).then(statA => {
                                                            expect(statA.body.data.friends).to.eq(2);
                                                        });

                                                        // User B profile stats
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships/counts`,
                                                            headers: authHeader(tokenB)
                                                        }).then(statB => {
                                                            expect(statB.body.data.friends).to.eq(2);
                                                        });

                                                        // User C profile stats
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships/counts`,
                                                            headers: authHeader(tokenC)
                                                        }).then(statC => {
                                                            expect(statC.body.data.friends).to.eq(2);
                                                        });

                                                        // Verify A Friends list
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships`,
                                                            headers: authHeader(tokenA)
                                                        }).then(listA => {
                                                            const ids = listA.body.data.map((f: any) => f.user.userId);
                                                            expect(ids).to.include(userBId);
                                                            expect(ids).to.include(userCId);
                                                        });

                                                        // Verify B Friends list
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships`,
                                                            headers: authHeader(tokenB)
                                                        }).then(listB => {
                                                            const ids = listB.body.data.map((f: any) => f.user.userId);
                                                            expect(ids).to.include(userAId);
                                                            expect(ids).to.include(userCId);
                                                        });

                                                        // Verify C Friends list
                                                        cy.request({
                                                            method: 'GET', url: `${API}/relationships`,
                                                            headers: authHeader(tokenC)
                                                        }).then(listC => {
                                                            const ids = listC.body.data.map((f: any) => f.user.userId);
                                                            expect(ids).to.include(userAId);
                                                            expect(ids).to.include(userBId);
                                                        });
                                                    });
                                                });
                                            });
                                        });
                                    });
                                });
                            });
                        });
                    });
                });
            });
        });
    });
});
