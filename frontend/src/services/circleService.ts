import { api } from './api';
import type { Circle, CreateCircleRequest } from '@/types/circle';

export const circleService = {
    // Get all circles current user belongs to
    async getMyCircles(): Promise<Circle[]> {
        const response = await api.get('/circles/my');
        return response.data;
    },

    // Get circle details by ID
    async getCircleById(id: string): Promise<Circle> {
        const response = await api.get(`/circles/${id}`);
        return response.data;
    },

    // Create a new circle
    async createCircle(data: CreateCircleRequest): Promise<Circle> {
        const response = await api.post('/circles', data);
        return response.data;
    },

    // Join an existing circle
    async joinCircle(id: string): Promise<void> {
        await api.post(`/circles/${id}/join`);
    },

    // Discover circles nearby
    async getCirclesNearby(
        lat: number,
        lon: number,
        radiusKm: number = 10
    ): Promise<Circle[]> {
        const response = await api.get('/circles/nearby', {
            params: { lat, lon, radiusKm },
        });
        return response.data;
    },

    // Get broadcast history for a circle
    async getBroadcasts(id: string): Promise<any[]> {
        const response = await api.get(`/circles/${id}/broadcasts`);
        return response.data;
    },

    // Get moments (photos) for a circle
    async getMoments(id: string): Promise<any[]> {
        const response = await api.get(`/circles/${id}/moments`);
        return response.data;
    },

    // Add a moment to a circle
    async addMoment(id: string, imageUrl: string, caption: string): Promise<any> {
        const response = await api.post(`/circles/${id}/moments`, { imageUrl, caption });
        return response.data;
    },

    // Update circle price
    async updatePrice(id: string, pricePerMonth: number): Promise<Circle> {
        const response = await api.patch(`/circles/${id}/price`, { pricePerMonth });
        return response.data;
    },

    // OWNER promotes a MEMBER → ADMIN, or demotes ADMIN → MEMBER
    async updateMemberRole(circleId: string, userId: string, role: 'ADMIN' | 'MEMBER'): Promise<CircleMemberSummary> {
        const response = await api.patch(`/circles/${circleId}/members/${userId}/role`, { role });
        return response.data;
    },

    async getMembers(circleId: string): Promise<CircleMemberSummary[]> {
        const response = await api.get(`/circles/${circleId}/members`);
        return response.data;
    },

    // Coach confirms a UPI/GPay payment received outside Razorpay — activates the member's subscription.
    async markPaid(circleId: string, userId: string): Promise<void> {
        await api.post(`/circles/${circleId}/members/${userId}/mark-paid`);
    },

    // Get invite link + stats for the current user in a circle
    async getInviteStats(id: string): Promise<InviteStats> {
        const response = await api.get(`/circles/${id}/invite`);
        return response.data;
    },

    // Set/update the WhatsApp community invite URL (OWNER/ADMIN only)
    async setCommunityInviteUrl(id: string, url: string | null): Promise<Circle> {
        const response = await api.patch(`/circles/${id}/community-invite`, { url });
        return response.data;
    },

    // Get the 4-lane weekly leaderboard for a circle
    async getLeaderboard(id: string): Promise<CircleLeaderboard> {
        const response = await api.get(`/circles/${id}/leaderboard`);
        return response.data;
    },
};

export interface InviteStats {
    code: string;
    link: string;
    successfulInstalls: number;
    availableCredits: number;
}

export interface CircleMemberSummary {
    userId: string;
    alias: string | null;
    realName: string | null;
    role: 'OWNER' | 'ADMIN' | 'MEMBER';
    joinedAt: string;
    subscriptionStatus?: 'FREE' | 'TRIAL' | 'TRIAL_EXPIRED' | 'ACTIVE' | 'EXPIRED' | null;
    subscriptionExpiresAt?: string | null;
}

export interface LeaderboardEntryBase {
    rank: number;
    userId: string;
    alias: string;
    avatarUrl?: string;
}
export interface DistanceLeaderboardEntry extends LeaderboardEntryBase { totalDistanceKm: number; }
export interface PaceLeaderboardEntry extends LeaderboardEntryBase { bestPaceSecondsPerKm: number; }
export interface AttendanceLeaderboardEntry extends LeaderboardEntryBase { huddlesAttended: number; }
export interface StreakLeaderboardEntry extends LeaderboardEntryBase { streakDays: number; }

export type CrewLabel =
    | 'ON_FIRE'
    | 'COMMUNITY_REGULAR'
    | 'WELCOME_BACK'
    | 'NEW_FACE'
    | 'WEEKEND_WARRIOR'
    | 'CONSISTENT'
    | 'SHOWED_UP';

export interface CrewRow extends LeaderboardEntryBase {
    streakDays: number;
    huddlesThisWeek: number;
    label: CrewLabel;
    labelEmoji: string;
    labelText: string;
}

export interface CircleLeaderboard {
    weekStart: string;
    weekEnd: string;
    /** Primary lane — the inclusive Crew view rendered by the UI. */
    crew: CrewRow[];
    /** @deprecated kept for back-compat with older clients; the UI no longer reads this. */
    distance: DistanceLeaderboardEntry[];
    /** @deprecated */
    pace: PaceLeaderboardEntry[];
    /** @deprecated */
    attendance: AttendanceLeaderboardEntry[];
    /** @deprecated */
    streak: StreakLeaderboardEntry[];
}
