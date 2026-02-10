import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, Users, TrendingUp, Calendar, Plus } from 'lucide-react';
import { circleService } from '@/services/circleService';

export const CircleDetails: React.FC = () => {
    const { id } = useParams<{ id: string }>();
    const navigate = useNavigate();

    const { data: circle, isLoading } = useQuery({
        queryKey: ['circle', id],
        queryFn: () => circleService.getCircleById(id!),
        enabled: !!id,
    });

    if (isLoading) {
        return (
            <div className="min-h-screen bg-gray-50 dark:bg-gray-900 flex items-center justify-center">
                <div className="animate-pulse text-primary-600 text-xl">Loading...</div>
            </div>
        );
    }

    if (!circle) {
        return (
            <div className="min-h-screen bg-gray-50 dark:bg-gray-900 flex items-center justify-center">
                <div className="text-center">
                    <p className="text-gray-500 dark:text-gray-400 mb-4">Circle not found</p>
                    <button
                        onClick={() => navigate('/dashboard')}
                        className="text-primary-600 hover:underline"
                    >
                        Back to Dashboard
                    </button>
                </div>
            </div>
        );
    }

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
                    <h1 className="text-2xl font-bold mb-2">{circle.name}</h1>
                    <p className="text-primary-100">{circle.description}</p>
                </div>
            </div>

            <div className="max-w-2xl mx-auto p-4 space-y-4">
                {/* Stats */}
                <div className="grid grid-cols-3 gap-4">
                    <StatCard
                        icon={<Users size={20} />}
                        label="Members"
                        value="12" // TODO: Connect to backend
                    />
                    <StatCard
                        icon={<TrendingUp size={20} />}
                        label="Reliability"
                        value="94%" // TODO: Connect to backend
                    />
                    <StatCard
                        icon={<Calendar size={20} />}
                        label="Huddles"
                        value="24" // TODO: Connect to backend
                    />
                </div>

                {/* Subscription Status */}
                {circle.pricePerMonth > 0 && (
                    <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4">
                        <div className="flex items-center justify-between">
                            <div>
                                <h3 className="text-sm font-semibold text-gray-700 dark:text-gray-300">
                                    Subscription
                                </h3>
                                <p className="text-2xl font-bold text-primary-600">
                                    ₹{circle.pricePerMonth}/month
                                </p>
                            </div>
                            <button className="bg-primary-600 hover:bg-primary-700 text-white px-6 py-2 rounded-lg font-semibold transition-colors">
                                Upgrade
                            </button>
                        </div>
                    </div>
                )}

                {/* Create Huddle */}
                <button
                    onClick={() => navigate(`/huddles/create?circleId=${circle.id}`)}
                    className="w-full flex items-center justify-center gap-2 bg-primary-600 hover:bg-primary-700 text-white py-4 rounded-lg font-semibold transition-colors"
                >
                    <Plus size={20} />
                    Create Huddle in This Circle
                </button>

                {/* Upcoming Schedule */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4">
                    <h3 className="text-lg font-bold text-gray-900 dark:text-white mb-3">
                        Upcoming Schedule
                    </h3>
                    <p className="text-sm text-gray-500 dark:text-gray-400">
                        No upcoming huddles. Create one to get started!
                    </p>
                </div>

                {/* Members */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4">
                    <h3 className="text-lg font-bold text-gray-900 dark:text-white mb-3">
                        Members
                    </h3>
                    <p className="text-sm text-gray-500 dark:text-gray-400">
                        Connect with CircleMember backend service
                    </p>
                </div>
            </div>
        </div>
    );
};

const StatCard: React.FC<{ icon: React.ReactNode; label: string; value: string }> = ({
    icon,
    label,
    value,
}) => {
    return (
        <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-4 text-center">
            <div className="text-primary-600 mb-2 flex justify-center">{icon}</div>
            <div className="text-2xl font-bold text-gray-900 dark:text-white mb-1">{value}</div>
            <div className="text-xs text-gray-500 dark:text-gray-400">{label}</div>
        </div>
    );
};
