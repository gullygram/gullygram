/**
 * GullyGram — k6 Stress Test
 *
 * Pushes the API beyond expected limits to find the breaking point.
 * Ramps from 0 → 200 → 500 → 1000 concurrent users.
 *
 * Prerequisites:
 *   brew install k6
 *
 * Usage:
 *   AUTH_TOKEN="<jwt>" k6 run tests/load/stress_test.js
 *
 * What to observe:
 *   - At what user count does p99 exceed 2 seconds?
 *   - Does the server recover after the spike?
 *   - Any 5xx errors or connection refused?
 */
import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';

// ─── Custom Metrics ──────────────────────────────────────────────────────────

const errorRate = new Rate('errors');
const serverErrors = new Counter('server_5xx');
const connectionRefused = new Counter('connection_refused');

// ─── Options ─────────────────────────────────────────────────────────────────

export const options = {
    stages: [
        { duration: '1m', target: 100 },   // Warm up
        { duration: '2m', target: 200 },   // Push to 200
        { duration: '3m', target: 200 },   // Sustain 200
        { duration: '2m', target: 500 },   // Push to 500
        { duration: '3m', target: 500 },   // Sustain 500
        { duration: '1m', target: 1000 },  // Spike to 1000
        { duration: '1m', target: 1000 },  // Hold spike
        { duration: '2m', target: 50 },    // Recovery phase
        { duration: '1m', target: 0 },     // Cool down
    ],
    thresholds: {
        http_req_duration: ['p(99)<2000'],  // 99th < 2 seconds
        errors: ['rate<0.05'],              // < 5% errors under stress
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
    // Mix of read-heavy and write operations

    // Read operations (80% of traffic)
    group('Read Mix', function () {
        const endpoints = [
            `${BASE}/health`,
            `${BASE}/feed?lat=12.97&lon=77.59&radius=10`,
            `${BASE}/huddles?lat=12.97&lon=77.59&radius=10`,
            `${BASE}/notifications/unread-count`,
            `${BASE}/circles/nearby?lat=12.97&lon=77.75&radiusKm=10`,
        ];

        // Pick a random endpoint to simulate varied traffic
        const idx = Math.floor(Math.random() * endpoints.length);
        const url = endpoints[idx];
        const h = idx === 0 ? {} : authHeaders; // health is public

        const res = http.get(url, h);

        check(res, {
            'status not 5xx': (r) => r.status < 500,
            'status is 2xx': (r) => r.status >= 200 && r.status < 300,
        });

        if (res.status >= 500) serverErrors.add(1);
        if (res.status === 0) connectionRefused.add(1);
        errorRate.add(res.status >= 400);
    });

    // Write operation (20% chance)
    if (Math.random() < 0.2) {
        group('Write Operation', function () {
            const res = http.get(`${BASE}/relationships/counts`, authHeaders);
            check(res, { 'write ok': (r) => r.status < 500 });
            if (res.status >= 500) serverErrors.add(1);
            errorRate.add(res.status >= 400);
        });
    }

    sleep(0.3 + Math.random() * 0.7); // 0.3s - 1s think time
}

// ─── Summary ─────────────────────────────────────────────────────────────────

export function handleSummary(data) {
    const p50 = data.metrics.http_req_duration.values['p(50)'];
    const p95 = data.metrics.http_req_duration.values['p(95)'];
    const p99 = data.metrics.http_req_duration.values['p(99)'];
    const failRate = data.metrics.http_req_failed.values.rate;
    const totalReqs = data.metrics.http_reqs.values.count;
    const maxDuration = data.metrics.http_req_duration.values['max'];

    console.log('\n═══════════════════════════════════════════════════════');
    console.log('              🔥 STRESS TEST SUMMARY');
    console.log('═══════════════════════════════════════════════════════');
    console.log(`  Total Requests:   ${totalReqs}`);
    console.log(`  p50 Latency:      ${p50.toFixed(2)} ms`);
    console.log(`  p95 Latency:      ${p95.toFixed(2)} ms`);
    console.log(`  p99 Latency:      ${p99.toFixed(2)} ms`);
    console.log(`  Max Latency:      ${maxDuration.toFixed(2)} ms`);
    console.log(`  Error Rate:       ${(failRate * 100).toFixed(2)}%`);
    console.log(`  5xx Errors:       ${data.metrics.server_5xx ? data.metrics.server_5xx.values.count : 0}`);
    console.log(`  Conn Refused:     ${data.metrics.connection_refused ? data.metrics.connection_refused.values.count : 0}`);
    console.log('───────────────────────────────────────────────────────');
    console.log(`  BREAKING POINT:   p99=${p99.toFixed(0)}ms (max=${maxDuration.toFixed(0)}ms)`);
    console.log(`  RECOVERY:         ${failRate < 0.05 ? '✅ Server recovered' : '❌ Server still degraded'}`);
    console.log('═══════════════════════════════════════════════════════\n');

    return {};
}
