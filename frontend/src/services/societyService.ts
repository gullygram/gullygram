import { api } from './api';

export interface FacilityCard { id: string; name: string; type?: string; availableNow: boolean; nextSlot?: string | null; }
export interface ClassCard { circleId: string; name: string; audience: string; coach: string; members: number; nextSession?: string | null; pricePerMonth: number; }
export interface TodaySession { huddleId: string; title: string; batchName: string; startTime: string; present: number; total: number; }
export interface SocietyHome {
    societyId: string; name: string; programName?: string | null; bannerUrl?: string | null; homeCircleId: string;
    activePlayers: number; activitiesToday: number;
    facilities: FacilityCard[]; childClasses: ClassCard[]; adultClasses: ClassCard[]; todaySessions: TodaySession[];
    isOperator: boolean; isResident: boolean;
}
export interface SocietyBrief { id: string; name: string; bannerUrl?: string | null; }
export interface CoachUtil { coach: string; sessions: number; }
export interface SocietyAnalytics {
    attendancePercent: number; venueUtilizationPercent: number;
    cancelledClasses: number; rescheduledClasses: number; coaches: CoachUtil[];
}

export const societyService = {
    async home(societyId: string): Promise<SocietyHome> {
        const res = await api.get(`/society/${societyId}/home`);
        return res.data;
    },
    async mine(): Promise<SocietyBrief[]> {
        const res = await api.get('/me/societies');
        return res.data;
    },
    async create(payload: { name: string; category?: string; lat?: number; lon?: number }): Promise<SocietyBrief> {
        const res = await api.post('/society', payload);
        return res.data;
    },
    async update(societyId: string, payload: { societyName?: string; societyBannerUrl?: string }): Promise<void> {
        await api.put(`/society/${societyId}`, payload);
    },
    async analytics(societyId: string): Promise<SocietyAnalytics> {
        const res = await api.get(`/society/${societyId}/analytics`);
        return res.data;
    },
};
