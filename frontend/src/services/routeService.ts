import { api } from './api';
import type { Route, CreateRouteRequest } from '@/types/route';

export const routeService = {
    async list(circleId: string): Promise<Route[]> {
        const res = await api.get(`/circles/${circleId}/routes`);
        return res.data;
    },
    async create(circleId: string, data: CreateRouteRequest): Promise<Route> {
        const res = await api.post(`/circles/${circleId}/routes`, data);
        return res.data;
    },
};
