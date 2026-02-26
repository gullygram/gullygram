/**
 * GullyGram — k6 Load Test
 *
 * Simulates realistic user traffic patterns against the API.
 * Ramps from 0 → 50 → 100 concurrent users and validates SLOs.
 *
 * Prerequisites:
 *   brew install k6
 *
 * Usage:
 *   AUTH_TOKEN="<jwt>" k6 run tests/load/load_test.js
 *
 * Pass criteria:
 *   - p95 latency < 500ms
 *   - Error rate < 1%
 */
import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Rate, Trend } from 'k6/metrics';

// ─── Custom Metrics ──────────────────────────────────────────────────────────

const errorRate = new Rate('errors');
const feedLatency = new Trend('feed_latency');
const huddlesLatency = new Trend('huddles_latency');

// ─── Options ─────────────────────────────────────────────────────────────────

export const options = {
    stages: [
        { duration: '30s', target: 50 },   // Warm up
        { duration: '1m', target: 50 },   // Steady at 50
        { duration: '30s', target: 100 },  // Ramp to 100
        { duration: '1m', target: 100 },  // Steady at 100
        { duration: '30s', target: 0 },    // Cool down
    ],
    thresholds: {
        http_req_duration: ['p(95)<500'],   // 95th percentile < 500ms
        http_req_failed: ['rate<0.01'],     // < 1% failure rate
        errors: ['rate<0.01'],
    },
};

// ─── Config ──────────────────────────────────────────────────────────────────

const BASE = __ENV.API_URL || 'http://localhost:8080/api';
const TOKEN = __ENV.AUTH_TOKEN || '';

const authHeaders = {
    headers: {
        Authorization: `Bearer ${TOKEN}`,
        'Content-Type': 'application/json',
    },
};

// ─── Scenarios ───────────────────────────────────────────────────────────────

export default function () {

    // 1. Health check (public, no auth)
    group('Health Check', function () {
        const res = http.get(`${BASE}/health`);
        check(res, { 'health 200': (r) => r.status === 200 });
        errorRate.add(res.status !== 200);
    });

    // 2. Feed endpoint (read-heavy, authenticated)
    group('Feed', function () {
        const res = http.get(
            `${BASE}/feed?lat=12.97&lon=77.59&radius=10`,
            authHeaders
        );
        check(res, { 'feed 200': (r) => r.status === 200 });
        feedLatency.add(res.timings.duration);
        errorRate.add(res.status !== 200);
    });

    // 3. Huddles nearby
    group('Huddles Nearby', function () {
        const res = http.get(
            `${BASE}/huddles?lat=12.97&lon=77.59&radius=10`,
            authHeaders
        );
        check(res, { 'huddles 200': (r) => r.status === 200 });
        huddlesLatency.add(res.timings.duration);
        errorRate.add(res.status !== 200);
    });

    // 4. Notification unread count
    group('Notifications', function () {
        const res = http.get(`${BASE}/notifications/unread-count`, authHeaders);
        check(res, { 'notif 200': (r) => r.status === 200 });
        errorRate.add(res.status !== 200);
    });

    // 5. Interests (public, cacheable)
    group('Interests', function () {
        const res = http.get(`${BASE}/interests`);
        check(res, { 'interests 200': (r) => r.status === 200 });
        errorRate.add(res.status !== 200);
    });

    sleep(1); // Think time between iterations
}

// ─── Summary ─────────────────────────────────────────────────────────────────

export function handleSummary(data) {
    const p95 = data.metrics.http_req_duration.values['p(95)'];
    const failRate = data.metrics.http_req_failed.values.rate;
    const totalReqs = data.metrics.http_reqs.values.count;

    console.log('\n═══════════════════════════════════════════════════════');
    console.log('              📊 LOAD TEST SUMMARY');
    console.log('═══════════════════════════════════════════════════════');
    console.log(`  Total Requests:  ${totalReqs}`);
    console.log(`  p95 Latency:     ${p95.toFixed(2)} ms`);
    console.log(`  Error Rate:      ${(failRate * 100).toFixed(2)}%`);
    console.log(`  Result:          ${p95 < 500 && failRate < 0.01 ? '✅ PASS' : '❌ FAIL'}`);
    console.log('═══════════════════════════════════════════════════════\n');

    return {};
}
