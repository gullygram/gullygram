import React from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Award, CheckCircle, XCircle, Calendar } from 'lucide-react';

export const ReputationProfile: React.FC = () => {
    const navigate = useNavigate();

    // TODO: Fetch from backend
    const reputationScore = 100;
    const attendanceRate = 0.85; // 85%
    const flakeRate = 0.15; // 15%
    const totalHuddles = 23;

    return (
        <div className="min-h-screen bg-gray-50 dark:bg-gray-900 pb-20">
            {/* Header */}
            <div className="bg-gradient-to-br from-primary-600 to-primary-800 text-white p-6">
                <div className="max-w-2xl mx-auto">
                    <button
                        onClick={() => navigate('/profile')}
                        className="flex items-center gap-2 text-primary-100 hover:text-white mb-4"
                    >
                        <ArrowLeft size={20} />
                        Back
                    </button>
                    <h1 className="text-2xl font-bold mb-2">Reputation Score</h1>
                    <p className="text-primary-100">Your social reliability credit</p>
                </div>
            </div>

            <div className="max-w-2xl mx-auto p-4 space-y-4">
                {/* Karma Score Display */}
                <div className="bg-gradient-to-br from-primary-500 to-primary-700 rounded-lg shadow-lg p-8 text-white text-center">
                    <Award size={48} className="mx-auto mb-4" />
                    <div className="text-6xl font-bold mb-2">{reputationScore}</div>
                    <div className="text-lg font-semibold opacity-90">Karma Points</div>
                    <div className="mt-4 text-sm opacity-75">
                        {reputationScore >= 150 ? '🌟 Excellent' : reputationScore >= 100 ? '✅ Good' : '⚠️ Needs Improvement'}
                    </div>
                </div>

                {/* Stats Grid */}
                <div className="grid grid-cols-2 gap-4">
                    <StatCard
                        icon={<CheckCircle size={24} className="text-green-500" />}
                        label="Attendance Rate"
                        value={`${Math.round(attendanceRate * 100)}%`}
                        bgColor="bg-green-50 dark:bg-green-900/20"
                        textColor="text-green-700 dark:text-green-400"
                    />
                    <StatCard
                        icon={<XCircle size={24} className="text-red-500" />}
                        label="Flake Rate"
                        value={`${Math.round(flakeRate * 100)}%`}
                        bgColor="bg-red-50 dark:bg-red-900/20"
                        textColor="text-red-700 dark:text-red-400"
                    />
                </div>

                {/* Total Huddles */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-6">
                    <div className="flex items-center gap-3 mb-2">
                        <Calendar size={20} className="text-primary-600" />
                        <h3 className="text-lg font-bold text-gray-900 dark:text-white">
                            Total Huddles Completed
                        </h3>
                    </div>
                    <div className="text-3xl font-bold text-primary-600">{totalHuddles}</div>
                </div>

                {/* How It Works */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-6">
                    <h3 className="text-lg font-bold text-gray-900 dark:text-white mb-4">
                        How Reputation Works
                    </h3>
                    <div className="space-y-3 text-sm text-gray-600 dark:text-gray-400">
                        <div className="flex items-start gap-2">
                            <span className="text-green-500 font-bold">+10</span>
                            <span>Attend a huddle and check in</span>
                        </div>
                        <div className="flex items-start gap-2">
                            <span className="text-red-500 font-bold">-50</span>
                            <span>RSVP "Yes" but don't show up (flake)</span>
                        </div>
                        <div className="flex items-start gap-2">
                            <span className="text-blue-500 font-bold">+5</span>
                            <span>Receive a positive vibe check</span>
                        </div>
                    </div>
                </div>

                {/* Recent Activity */}
                <div className="bg-white dark:bg-gray-800 rounded-lg shadow-sm border border-gray-200 dark:border-gray-700 p-6">
                    <h3 className="text-lg font-bold text-gray-900 dark:text-white mb-4">
                        Recent Activity
                    </h3>
                    <p className="text-sm text-gray-500 dark:text-gray-400">
                        Connect with backend huddle history service
                    </p>
                </div>
            </div>
        </div>
    );
};

const StatCard: React.FC<{
    icon: React.ReactNode;
    label: string;
    value: string;
    bgColor: string;
    textColor: string;
}> = ({ icon, label, value, bgColor, textColor }) => {
    return (
        <div className={`${bgColor} rounded-lg p-4`}>
            <div className="flex justify-center mb-2">{icon}</div>
            <div className={`text-3xl font-bold ${textColor} text-center mb-1`}>{value}</div>
            <div className="text-xs text-gray-600 dark:text-gray-400 text-center">{label}</div>
        </div>
    );
};
