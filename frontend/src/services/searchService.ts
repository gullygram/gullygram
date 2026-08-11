import { api } from './api';
import { Huddle } from './huddleService';
import { Circle } from '../types/circle';
import { UserSummary } from '../types/User';

export const searchService = {
    searchUsers: async (query: string): Promise<UserSummary[]> => {
        const response = await api.get<UserSummary[]>('/search/users', {
            params: { q: query },
        });
        return response.data;
    },

    searchHuddles: async (query: string): Promise<Huddle[]> => {
        const response = await api.get<Huddle[]>('/search/huddles', {
            params: { q: query },
        });
        return response.data;
    },

    searchCircles: async (query: string): Promise<Circle[]> => {
        const response = await api.get<Circle[]>('/search/circles', {
            params: { q: query },
        });
        return response.data;
    },
};
