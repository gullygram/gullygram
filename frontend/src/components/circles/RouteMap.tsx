import React, { useEffect, useState } from 'react';
import { MapContainer, TileLayer, Polyline, CircleMarker, Tooltip, useMap } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';
import { LatLngBounds } from 'leaflet';
import { Navigation } from 'lucide-react';

// Fit the map to the route once it's known.
const FitToRoute: React.FC<{ path: number[][] }> = ({ path }) => {
    const map = useMap();
    useEffect(() => {
        if (path.length >= 2) {
            map.fitBounds(new LatLngBounds(path as any), { padding: [24, 24] });
        }
    }, [path, map]);
    return null;
};

// Live "you are here" marker that follows the device GPS.
const YouAreHere: React.FC<{ onPos: (p: [number, number]) => void }> = ({ onPos }) => {
    const [pos, setPos] = useState<[number, number] | null>(null);
    useEffect(() => {
        if (!navigator.geolocation) return;
        const id = navigator.geolocation.watchPosition(
            (g) => { const p: [number, number] = [g.coords.latitude, g.coords.longitude]; setPos(p); onPos(p); },
            () => { /* permission denied / unavailable — just no marker */ },
            { enableHighAccuracy: true, maximumAge: 5000 }
        );
        return () => navigator.geolocation.clearWatch(id);
    }, [onPos]);
    if (!pos) return null;
    return (
        <CircleMarker center={pos} radius={9}
            pathOptions={{ color: '#fff', weight: 2, fillColor: '#3b82f6', fillOpacity: 1 }}>
            <Tooltip permanent direction="top" offset={[0, -8]}>You are here</Tooltip>
        </CircleMarker>
    );
};

interface Props { path: number[][]; height?: number; }

export const RouteMap: React.FC<Props> = ({ path, height = 240 }) => {
    const [me, setMe] = useState<[number, number] | null>(null);
    const center: [number, number] = path[0] ? [path[0][0], path[0][1]] : (me || [12.97, 77.59]);

    return (
        <div style={{ position: 'relative', height, borderRadius: 12, overflow: 'hidden' }}>
            <MapContainer center={center} zoom={15} style={{ height: '100%', width: '100%' }}>
                <TileLayer url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" />
                {path.length >= 2 && (
                    <>
                        <Polyline positions={path as any} pathOptions={{ color: '#8b5cf6', weight: 5 }} />
                        <CircleMarker center={path[0] as any} radius={7}
                            pathOptions={{ color: '#fff', weight: 2, fillColor: '#22c55e', fillOpacity: 1 }}>
                            <Tooltip direction="top">Start</Tooltip>
                        </CircleMarker>
                        <CircleMarker center={path[path.length - 1] as any} radius={7}
                            pathOptions={{ color: '#fff', weight: 2, fillColor: '#ef4444', fillOpacity: 1 }}>
                            <Tooltip direction="top">Finish</Tooltip>
                        </CircleMarker>
                        <FitToRoute path={path} />
                    </>
                )}
                <YouAreHere onPos={setMe} />
            </MapContainer>
            {!me && (
                <div style={{
                    position: 'absolute', bottom: 8, left: 8, right: 8, zIndex: 500,
                    background: 'rgba(10,10,18,0.8)', color: '#9CA3AF', fontSize: 11,
                    padding: '6px 10px', borderRadius: 8, display: 'flex', alignItems: 'center', gap: 6,
                }}>
                    <Navigation size={12} /> Allow location to see “you are here” on the route
                </div>
            )}
        </div>
    );
};
