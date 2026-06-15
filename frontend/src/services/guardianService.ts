import { api } from './api';

export interface ChildBatch { circleId: string; batchName: string; feeStatus?: string; stage?: string | null; }
export interface ChildSummary { childId: string; alias?: string; realName?: string; streak: number; batches: ChildBatch[]; nextSessionBatch?: string | null; nextSessionTime?: string | null; }
export interface AddChildResult { childId: string; realName: string; code: string; }
export interface CoachedChild { childId: string; alias?: string; realName?: string; batchIds: string[]; }
export interface ChildSkill { skillName: string; level: number; progressPct: number; }
export interface ChildBatchDetail { circleId: string; batchName: string; feeStatus?: string; stage?: string | null; skills: ChildSkill[]; attendedSessions: number; nextSessionTime?: string | null; }
export interface ChildDetail { childId: string; alias?: string; realName?: string; streak: number; batches: ChildBatchDetail[]; }

export const guardianService = {
    async addChild(circleId: string, realName: string, contact?: string): Promise<AddChildResult> {
        const res = await api.post(`/circles/${circleId}/children`, { realName, contact });
        return res.data;
    },
    async link(code: string): Promise<ChildSummary> {
        const res = await api.post('/children/link', { code });
        return res.data;
    },
    async myChildren(): Promise<ChildSummary[]> {
        const res = await api.get('/me/children');
        return res.data;
    },
    async childDetail(childId: string): Promise<ChildDetail> {
        const res = await api.get(`/me/children/${childId}`);
        return res.data;
    },
    async coachedChildren(): Promise<CoachedChild[]> {
        const res = await api.get('/me/coached-children');
        return res.data;
    },
    async enrollExisting(circleId: string, childId: string): Promise<ChildSummary> {
        const res = await api.post(`/circles/${circleId}/children/${childId}/enroll`);
        return res.data;
    },
    async markPresent(huddleId: string, childId: string): Promise<void> {
        await api.post(`/huddles/${huddleId}/roster/${childId}/present`);
    },
    async markAbsent(huddleId: string, childId: string): Promise<void> {
        await api.post(`/huddles/${huddleId}/roster/${childId}/absent`);
    },
    async markAllPresent(huddleId: string): Promise<void> {
        await api.post(`/huddles/${huddleId}/roster/present-all`);
    },
};

export interface TodaySession { huddleId: string; title: string; circleId: string; batchName: string; startTime: string; present: number; total: number; }
export const coachToday = {
    async list(): Promise<TodaySession[]> {
        const res = await api.get('/huddles/me/today');
        return res.data;
    },
};
