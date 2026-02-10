import React, { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { Plus, Search, TrendingUp } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { Circle } from '@/types/circle';

export const DashboardHub: React.FC = () => {
    const navigate = useNavigate();
    const [activeTab, setActiveTab] = useState<'circles' | 'huddles'>('circles');

    const { data: circles, isLoading: circlesLoading } = useQuery({
        queryKey: ['myCircles'],
        queryFn: () => circleService.getMyCircles(),
    });

    return (
        <div className="min-h-screen bg-blue-50 pb-20">
            {/* Header */}
            {/* Header */}
            <div className="bg-gradient-to-br from-blue-600 to-blue-800 text-white p-6">
                <div className="max-w-2xl mx-auto">
                    <h1 className="text-2xl font-bold mb-2">My Hub</h1>
                    <p className="text-white/80">Coordination center</p>
                </div>
            </div>

            {/* Tabs */}
            <div className="sticky top-0 z-10 bg-white border-b border-gray-200">
                <div className="max-w-2xl mx-auto flex">
                    <button
                        onClick={() => setActiveTab('circles')}
                        className={`flex-1 py-4 text-center font-semibold transition-colors ${activeTab === 'circles'
                            ? 'text-blue-600 border-b-2 border-blue-600'
                            : 'text-gray-500 hover:text-gray-700'
                            }`}
                    >
                        My Circles
                    </button>
                    <button
                        onClick={() => setActiveTab('huddles')}
                        className={`flex-1 py-4 text-center font-semibold transition-colors ${activeTab === 'huddles'
                            ? 'text-blue-600 border-b-2 border-blue-600'
                            : 'text-gray-500 hover:text-gray-700'
                            }`}
                    >
                        Upcoming Huddles
                    </button>
                </div>
            </div>

            {/* Content */}
            <div className="max-w-2xl mx-auto p-4">
                {activeTab === 'circles' && (
                    <div className="space-y-4">
                        {/* Create Circle CTA */}
                        <button
                            onClick={() => navigate('/circles/create')}
                            className="w-full flex items-center justify-center gap-2 bg-gradient-to-r from-blue-600 to-blue-500 hover:from-blue-700 hover:to-blue-600 text-white py-4 rounded-lg font-semibold transition-all shadow-md hover:shadow-lg"
                        >
                            <Plus size={20} />
                            Create New Circle
                        </button>

                        {/* Discover Circles */}
                        <button
                            onClick={() => navigate('/circles/discover')}
                            className="w-full flex items-center justify-center gap-2 bg-white border-2 border-blue-100 text-blue-600 py-4 rounded-lg font-semibold hover:bg-blue-50 transition-colors shadow-sm"
                        >
                            <Search size={20} />
                            Discover Circles Nearby
                        </button>

                        {/* My Circles List */}
                        {circlesLoading ? (
                            <div className="space-y-4">
                                {[1, 2, 3].map((i) => (
                                    <div key={i} className="animate-pulse bg-white h-32 rounded-lg shadow-sm border border-gray-100" />
                                ))}
                            </div>
                        ) : circles && circles.length > 0 ? (
                            <div className="space-y-4">
                                {circles.map((circle) => (
                                    <CircleCard key={circle.id} circle={circle} />
                                ))}
                            </div>
                        ) : (
                            <div className="text-center py-16 text-gray-500">
                                <p className="text-lg font-semibold mb-2">No circles yet</p>
                                <p className="text-sm">Create or join a circle to get started</p>
                            </div>
                        )}
                    </div>
                )}

                {activeTab === 'huddles' && (
                    <div className="text-center py-16 text-gray-500">
                        <TrendingUp size={48} className="mx-auto mb-4 opacity-50 text-blue-300" />
                        <p className="text-lg font-semibold mb-2">Upcoming Huddles</p>
                        <p className="text-sm">Connect with backend huddle service</p>
                    </div>
                )}
            </div>
        </div>
    );
};

// Circle Card Component
const CircleCard: React.FC<{ circle: Circle }> = ({ circle }) => {
    const navigate = useNavigate();

    return (
        <div
            onClick={() => navigate(`/circles/${circle.id}`)}
            className="bg-white rounded-lg shadow-sm border border-gray-200 p-4 hover:shadow-md transition-shadow cursor-pointer"
        >
            <div className="flex items-start justify-between">
                <div className="flex-1">
                    <h3 className="text-lg font-bold text-gray-900 mb-1">
                        {circle.name}
                    </h3>
                    <p className="text-sm text-gray-600 line-clamp-2 mb-3">
                        {circle.description}
                    </p>
                    <div className="flex items-center gap-4 text-xs text-gray-500">
                        <span className="flex items-center gap-1">
                            <span className="w-2 h-2 bg-green-500 rounded-full" />
                            Active
                        </span>
                        {circle.pricePerMonth > 0 && (
                            <span className="font-semibold text-primary-600">
                                ₹{circle.pricePerMonth}/mo
                            </span>
                        )}
                    </div>
                </div>
            </div>
        </div>
    );
};
