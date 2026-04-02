import React, { useState } from 'react';
import { MapPin, Navigation, Search } from 'lucide-react';
import { useLocationStore } from '@/store/locationStore';
import { geocodingService } from '@/services/geocodingService';
import { Button } from './ui/Button';

export const LocationSettings: React.FC<{ onClose: () => void }> = ({ onClose }) => {
    const {
        coords,
        radius,
        mode,
        setLocation,
        setRadius
    } = useLocationStore((state: any) => state); // Using any temporarily for quick proto

    const [searchQuery, setSearchQuery] = useState('');
    const [isSearching, setIsSearching] = useState(false);
    const [isLocating, setIsLocating] = useState(false);

    const handleGPSClick = () => {
        setIsLocating(true);
        navigator.geolocation.getCurrentPosition(async (pos) => {
            try {
                const lat = pos.coords.latitude;
                const lon = pos.coords.longitude;
                const label = await geocodingService.reverseGeocode(lat, lon);

                setLocation({ lat, lon }, label, 'GPS');
                onClose();
            } catch (error) {
                console.error("GPS Error", error);
                alert("Could not detect location name");
            } finally {
                setIsLocating(false);
            }
        }, (err) => {
            console.error("Geolocation Error", err);
            setIsLocating(false);
            alert("Location access denied or failed");
        });
    };

    const handleManualSearch = async () => {
        if (!searchQuery.trim()) return;
        setIsSearching(true);
        const result = await geocodingService.searchAddress(searchQuery);
        setIsSearching(false);

        if (result) {
            // Extract better name
            let label = result.display_name.split(',')[0];
            if (result.address) {
                if (result.address.suburb) label = result.address.suburb;
                else if (result.address.neighbourhood) label = result.address.neighbourhood;
                else if (result.address.town) label = result.address.town;
            }

            setLocation(
                { lat: result.lat, lon: result.lon },
                label,
                'MANUAL'
            );
            onClose();
        } else {
            alert('Location not found');
        }
    };

    const [magicClicks, setMagicClicks] = useState(0);
    const [isSeeding, setIsSeeding] = useState(false);

    const handleMagicClick = () => {
        const newCount = magicClicks + 1;
        setMagicClicks(newCount);
        if (newCount === 3) {
            // Reveal button
        }
    };

    const handleMagicSeed = async () => {
        if (isSeeding || !coords) return;
        setIsSeeding(true);
        try {
            // Call Backend Magic Seed
            // Use relative path for deployed envs (Vite proxy handles it)
            const token = localStorage.getItem('token');
            const baseUrl = import.meta.env.VITE_API_URL || 'http://localhost:8080';
            await fetch(`${baseUrl}/api/admin/seed/magic?lat=${coords.lat}&lon=${coords.lon}`, {
                method: 'POST',
                headers: { 'Authorization': `Bearer ${token}` }
            });
            alert('✨ Area Populated with Real-Time Data!');
            onClose(); // Close to see feed
            window.location.reload(); // Hard refresh to force feed update
        } catch (e) {
            alert('Magic failed :(');
        } finally {
            setIsSeeding(false);
            setMagicClicks(0);
        }
    };

    return (
        <div className="theme-surface p-6 rounded-t-xl sm:rounded-xl theme-border" style={{ border: '1px solid var(--border-subtle)' }}>
            <div className="flex justify-between items-center mb-4">
                <h3
                    className="text-lg font-bold select-none cursor-pointer active:scale-95 transition-transform theme-text"
                    onClick={handleMagicClick}
                >
                    Discovery Settings {magicClicks >= 3 && '✨'}
                </h3>
                {magicClicks >= 3 && (
                    <Button
                        size="sm"
                        variant="secondary"
                        onClick={handleMagicSeed}
                        disabled={isSeeding}
                        className="bg-gradient-to-r from-pink-500 to-purple-500 text-white border-0"
                    >
                        {isSeeding ? '✨ Casting...' : '✨ Magic Populate'}
                    </Button>
                )}
            </div>

            {/* Mode Selection */}
            <div className="flex gap-2 mb-6">
                <button
                    onClick={handleGPSClick}
                    disabled={isLocating}
                    className={`flex-1 p-3 rounded-lg border flex items-center justify-center gap-2 ${mode === 'GPS' ? 'bg-primary-purple/10 border-primary-purple text-primary-purple' : 'theme-border theme-text-sec'
                        } ${isLocating ? 'opacity-50 cursor-wait' : ''}`}
                >
                    <Navigation className={`w-5 h-5 ${isLocating ? 'animate-spin' : ''}`} />
                    <span className="font-medium">{isLocating ? 'Locating...' : 'Use GPS'}</span>
                </button>
                <div className={`flex-1 p-3 rounded-lg border flex items-center justify-center gap-2 ${mode === 'MANUAL' ? 'bg-primary-purple/10 border-primary-purple text-primary-purple' : 'theme-border theme-text-sec'
                    }`}>
                    <MapPin className="w-5 h-5" />
                    <span className="font-medium">Manual</span>
                </div>
            </div>

            {/* Manual Search Input */}
            <div className="relative mb-6">
                <input
                    type="text"
                    placeholder="Enter locality (e.g. Whitefield)"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    className="w-full p-3 pl-10 border theme-border rounded-lg theme-input focus:outline-none focus:border-primary-purple transition-colors"
                />
                <Search className="w-5 h-5 text-gray-400 absolute left-3 top-3.5" />
                <Button
                    size="sm"
                    className="absolute right-1.5 top-1.5"
                    onClick={handleManualSearch}
                    disabled={isSearching}
                >
                    {isSearching ? '...' : 'Set'}
                </Button>
            </div>

            {/* Radius Slider */}
            <div className="mb-8">
                <div className="flex justify-between mb-2">
                    <span className="theme-text-sec font-medium">Radius</span>
                    <span className="text-primary-purple font-bold">{radius} km</span>
                </div>
                <input
                    type="range"
                    min="1"
                    max="50"
                    value={radius}
                    onChange={(e) => setRadius(parseInt(e.target.value))}
                    className="w-full h-2 rounded-lg appearance-none cursor-pointer accent-primary-purple"
                    style={{ backgroundColor: 'var(--border-subtle)' }}
                />
                <div className="flex justify-between text-xs theme-text-mut mt-1">
                    <span>Street (1km)</span>
                    <span>Region (50km)</span>
                </div>
            </div>

            <Button onClick={onClose} variant="primary" className="w-full">
                Done
            </Button>
        </div>
    );
};
