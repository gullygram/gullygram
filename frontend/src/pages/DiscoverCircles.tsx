import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, MapPin, Loader } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { Circle } from '@/types/circle';

export const DiscoverCircles: React.FC = () => {
    const navigate = useNavigate();
    const [location, setLocation] = useState<{ lat: number; lon: number } | null>(null);
    const [radius, setRadius] = useState(10); // Default 10km

    // Get user's current location
    React.useEffect(() => {
        if (navigator.geolocation) {
            navigator.geolocation.getCurrentPosition(
                (position) => {
                    setLocation({
                        lat: position.coords.latitude,
                        lon: position.coords.longitude,
                    });
                },
                () => {
                    // Fallback to Bangalore coordinates
                    setLocation({ lat: 12.9716, lon: 77.5946 });
                }
            );
        } else {
            setLocation({ lat: 12.9716, lon: 77.5946 });
        }
    }, []);

    const { data: nearbyCircles, isLoading } = useQuery({
        queryKey: ['nearbyCircles', location, radius],
        queryFn: () =>
            location ? circleService.getCirclesNearby(location.lat, location.lon, radius) : Promise.resolve([]),
        enabled: !!location,
    });

    return (
        <div className="min-h-screen bg-gray-50 dark:bg-gray-900 pb-20">
            {/* Header */}
            <div className="bg-gradient-to-br from-primary-600 to-primary-800 text-white p-6">
                <div className="max-w-2xl mx-auto">
                    <button
                        onClick={() => navigate('/dashboard')}
                        className="flex items-center gap-2 text-primary-100 hover:text-white mb-4"
                    >
                        <ArrowLeft size={20} />
                        Back
                    </button>
                    <h1 className="text-2xl font-bold mb-2">Discover Circles</h1>
                    <p className="text-primary-100">Find coordination groups near you</p>
                </div>
            </div>

            <div className="max-w-2xl mx-auto p-4 space-y-4">
                {/* Radius Selector */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4">
                    <label className="block text-sm font-semibold text-gray-900 dark:text-white mb-2">
                        Search Radius
                    </label>
                    <div className="flex items-center gap-4">
                        <input
                            type="range"
                            min="1"
                            max="50"
                            value={radius}
                            onChange={(e) => setRadius(parseInt(e.target.value))}
                            className="flex-1"
                        />
                        <span className="text-primary-600 font-bold">{radius} km</span>
                    </div>
                </div>

                {/* Location Info */}
                {location && (
                    <div className="flex items-center gap-2 text-sm text-gray-600 dark:text-gray-400">
                        <MapPin size={16} />
                        <span>
                            Searching near {location.lat.toFixed(4)}, {location.lon.toFixed(4)}
                        </span>
                    </div>
                )}

                {/* Results */}
                {isLoading ? (
                    <div className="flex items-center justify-center py-16">
                        <Loader className="animate-spin text-primary-600" size={32} />
                    </div>
                ) : nearbyCircles && nearbyCircles.length > 0 ? (
                    <div className="space-y-4">
                        {nearbyCircles.map((circle) => (
                            <DiscoverCard key={circle.id} circle={circle} />
                        ))}
                    </div>
                ) : (
                    <div className="text-center py-16 text-gray-500 dark:text-gray-400">
                        <p className="text-lg font-semibold mb-2">No circles found nearby</p>
                        <p className="text-sm">Try increasing your search radius</p>
                    </div>
                )}
            </div>
        </div>
    );
};

const DiscoverCard: React.FC<{ circle: Circle }> = ({ circle }) => {
    const navigate = useNavigate();

    return (
        <div
            onClick={() => navigate(`/circles/${circle.id}`)}
            className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4 hover:shadow-md transition-shadow cursor-pointer"
        >
            <h3 className="text-lg font-bold text-gray-900 dark:text-white mb-1">{circle.name}</h3>
            <p className="text-sm text-gray-600 dark:text-gray-400 line-clamp-2 mb-3">
                {circle.description}
            </p>
            <div className="flex items-center justify-between">
                <span className="text-xs text-gray-500 dark:text-gray-400">
                    {circle.isPublic ? '🌍 Public' : '🔒 Private'}
                </span>
                {circle.pricePerMonth > 0 ? (
                    <span className="flex items-center gap-1.5">
                        {(circle.trialSessionsAllowed ?? 0) > 0 && (
                            <span className="text-[10px] font-bold px-2 py-0.5 rounded-full"
                                style={{ color: 'var(--accent)', backgroundColor: 'var(--badge-bg)' }}>
                                {circle.trialSessionsAllowed} free trial
                            </span>
                        )}
                        <span className="text-sm font-semibold" style={{ color: 'var(--accent)' }}>
                            ₹{circle.pricePerMonth}/mo
                        </span>
                    </span>
                ) : (
                    <span className="text-[10px] font-bold px-2 py-0.5 rounded-full"
                        style={{ color: '#10B981', backgroundColor: 'rgba(16,185,129,0.1)' }}>
                        FREE
                    </span>
                )}
            </div>
        </div>
    );
};
