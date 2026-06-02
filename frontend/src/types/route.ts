export interface Route {
    id: string;
    name: string;
    distanceKm: number;
    path?: number[][] | null; // [[lat,lon], ...]
    startLat?: number | null;
    startLon?: number | null;
}

export interface CreateRouteRequest {
    name: string;
    distanceKm?: number | null;
    path?: number[][] | null;
}
