import { api } from './api';

export interface ChildBatch { circleId: string; batchName: string; feeStatus?: string; stage?: string | null; }
export interface ChildSummary { childId: string; alias?: string; realName?: string; streak: number; batches: ChildBatch[]; }
export interface AddChildResult { childId: string; realName: string; code: string; }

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
    async markPresent(huddleId: string, childId: string): Promise<void> {
        await api.post(`/huddles/${huddleId}/roster/${childId}/present`);
    },
};
