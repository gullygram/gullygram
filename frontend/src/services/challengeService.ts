import { api } from './api';
import type { Challenge, CreateChallengeRequest, LogRunRequest } from '@/types/challenge';

export const challengeService = {
    async getActive(circleId: string): Promise<Challenge | null> {
        const res = await api.get(`/circles/${circleId}/challenges/active`);
        return res.data || null; // backend returns 200 with empty body when none
    },

    async list(circleId: string): Promise<Challenge[]> {
        const res = await api.get(`/circles/${circleId}/challenges`);
        return res.data;
    },

    async create(circleId: string, data: CreateChallengeRequest): Promise<Challenge> {
        const res = await api.post(`/circles/${circleId}/challenges`, data);
        return res.data;
    },

    async close(circleId: string, challengeId: string): Promise<Challenge> {
        const res = await api.patch(`/circles/${circleId}/challenges/${challengeId}/close`);
        return res.data;
    },

    async logRun(circleId: string, challengeId: string, data: LogRunRequest): Promise<Challenge> {
        const res = await api.post(`/circles/${circleId}/challenges/${challengeId}/log`, data);
        return res.data;
    },

    async removeRun(circleId: string, challengeId: string, logId: string): Promise<Challenge> {
        const res = await api.delete(`/circles/${circleId}/challenges/${challengeId}/log/${logId}`);
        return res.data;
    },
};
