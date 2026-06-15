import { api } from './api';

export interface Huddle {
    id: string;
    creator: {
        userId: string;
        alias: string;
        avatarUrl?: string;
        isFriend?: boolean;
    };
    title: string;
    description?: string;
    lat: number;
    lon: number;
    locationName?: string;
    distanceKm?: number;
    startTime: string; // ISO date string
    endTime: string; // ISO date string
    status: 'OPEN' | 'FULL' | 'CANCELLED' | 'COMPLETED';
    maxParticipants: number;
    currentParticipants: number;
    checkedInCount?: number;
    genderFilter: 'EVERYONE' | 'WOMEN_ONLY' | 'MEN_ONLY';
    isJoined: boolean;
    createdAt: string;
    photoUrl?: string;
    externalLink?: string;
    circleId?: string;
    circleName?: string;
    circleOwnerId?: string;
    viewerIsCircleAdminOrOwner?: boolean;
    entryFee?: number;
    hostId?: string | null;
    hostAlias?: string | null;
    routeId?: string | null;
    routeName?: string | null;
    routeDistanceKm?: number | null;
    routePath?: string | null; // JSON array of [lat,lon]
}

export interface HuddleReportAttendee {
    userId: string;
    alias: string;
    realName?: string;
    managed?: boolean;
    avatarUrl?: string;
    checkedInAt?: string;
    arrivalPosition?: number;
    runDistanceKm?: number;
    runDurationSeconds?: number;
    runPaceSecondsPerKm?: number;
    runSource?: 'STRAVA_LINK' | 'MANUAL';
}

export interface HuddleReport {
    huddleId: string;
    title: string;
    circleName?: string;
    locationName?: string;
    startTime: string;
    endTime: string;
    totalJoined: number;
    totalCheckedIn: number;
    attendanceRatePercent: number;
    attendees: HuddleReportAttendee[];
    noShows: HuddleReportAttendee[];
    viewerIsAdmin: boolean;
    viewerCheckedIn: boolean;
    viewerArrivalPosition?: number;
    streakDays: number;
    karmaAwarded?: number;
}

export interface CreateHuddleRequest {
    title: string;
    description?: string;
    lat: number;
    lon: number;
    locationName?: string;
    startTime: string;
    endTime: string;
    maxParticipants: number;
    genderFilter: 'EVERYONE' | 'WOMEN_ONLY' | 'MEN_ONLY';
    circleId?: string;
    photoUrl?: string;
    entryFee?: number;
}

export const huddleService = {
    // Get nearby huddles
    getNearbyHuddles: async (lat: number, lon: number, radiusMs: number = 10): Promise<Huddle[]> => {
        const response = await api.get('/huddles', {
            params: { lat, lon, radius: radiusMs }
        });
        return response.data;
    },

    // Create a new huddle
    createHuddle: async (data: CreateHuddleRequest): Promise<Huddle> => {
        const response = await api.post('/huddles', data);
        return response.data;
    },

    /** Create a recurring schedule that auto-generates sessions on a rolling window. */
    createSeries: async (data: {
        circleId: string; title: string; description?: string;
        lat: number; lon: number; locationName?: string;
        startTimeLocal: string; durationMinutes: number; daysOfWeek: string;
        startDate: string; endDate: string; maxParticipants: number; genderFilter: string;
        routeId?: string; facilityId?: string;
    }): Promise<{ seriesId: string; generatedSessions: number }> => {
        const response = await api.post('/huddles/series', data);
        return response.data;
    },

    // Update an existing huddle
    updateHuddle: async (huddleId: string, data: CreateHuddleRequest): Promise<Huddle> => {
        const response = await api.put(`/huddles/${huddleId}`, data);
        return response.data;
    },

    // Join a huddle
    joinHuddle: async (huddleId: string): Promise<void> => {
        await api.post(`/huddles/${huddleId}/join`);
    },

    // Leave a huddle
    leaveHuddle: async (huddleId: string): Promise<void> => {
        await api.post(`/huddles/${huddleId}/leave`);
    },

    // Complete a huddle (Creator only)
    completeHuddle: async (huddleId: string): Promise<void> => {
        await api.post(`/huddles/${huddleId}/complete`);
    },

    // Get a single huddle by ID
    getHuddleById: async (huddleId: string): Promise<Huddle> => {
        const response = await api.get(`/huddles/${huddleId}`);
        return response.data;
    },

    // Get participants of a huddle
    getParticipants: async (huddleId: string): Promise<{ userId: string, alias: string, realName?: string, avatarUrl?: string }[]> => {
        const response = await api.get(`/huddles/${huddleId}/participants`);
        return response.data;
    },

    // Get the after-action report for a completed huddle
    getReport: async (huddleId: string): Promise<HuddleReport> => {
        const response = await api.get(`/huddles/${huddleId}/report`);
        return response.data;
    },

    // Get all huddles for a circle (any status), newest first
    getCircleHuddles: async (circleId: string): Promise<Huddle[]> => {
        const response = await api.get(`/huddles/circle/${circleId}`);
        return response.data;
    },

    // Log a post-run for a huddle (Strava link or manual)
    submitRun: async (
        huddleId: string,
        payload: { stravaUrl?: string; distanceKm: number; durationSeconds: number }
    ): Promise<RunSubmissionResponse> => {
        const response = await api.post(`/huddles/${huddleId}/run`, payload);
        return response.data;
    }
};

export interface RunSubmissionResponse {
    huddleId: string;
    userId: string;
    userAlias: string;
    distanceKm: number;
    durationSeconds: number;
    paceSecondsPerKm: number;
    source: 'STRAVA_LINK' | 'MANUAL';
    stravaUrl?: string;
    submittedAt: string;
}
