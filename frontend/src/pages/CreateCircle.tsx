import React, { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { ArrowLeft, Users, FileText, Globe, Lock, IndianRupee, Sparkles } from 'lucide-react';
import { circleService } from '@/services/circleService';
import type { CreateCircleRequest } from '@/types/circle';
import { useToastStore } from '@/store/toastStore';

export const CreateCircle: React.FC = () => {
    const navigate = useNavigate();
    const { addToast } = useToastStore();
    const [formData, setFormData] = useState<CreateCircleRequest>({
        name: '',
        description: '',
        isPublic: true,
        pricePerMonth: 0,
        lat: 0,
        lon: 0,
    });

    const createMutation = useMutation({
        mutationFn: circleService.createCircle,
        onSuccess: (circle) => {
            addToast({ type: 'success', message: 'Circle created successfully!' });
            navigate(`/circles/${circle.id}`);
        },
        onError: (error: any) => {
            addToast({ type: 'error', message: error.message || 'Failed to create circle' });
        },
    });

    // Get geolocation automatically
    React.useEffect(() => {
        if (navigator.geolocation) {
            navigator.geolocation.getCurrentPosition(
                (position) => {
                    setFormData((prev) => ({
                        ...prev,
                        lat: position.coords.latitude,
                        lon: position.coords.longitude,
                    }));
                },
                () => {
                    // Fallback to Bangalore coordinates
                    setFormData((prev) => ({
                        ...prev,
                        lat: 12.9716,
                        lon: 77.5946,
                    }));
                }
            );
        } else {
            setFormData((prev) => ({
                ...prev,
                lat: 12.9716,
                lon: 77.5946,
            }));
        }
    }, []);

    const handleChange = (
        e: React.ChangeEvent<HTMLInputElement | HTMLTextAreaElement>
    ) => {
        const { name, value } = e.target;
        setFormData((prev) => ({
            ...prev,
            [name]: name === 'pricePerMonth' ? parseFloat(value) || 0 : value,
        }));
    };

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        createMutation.mutate(formData);
    };

    return (
        <div className="min-h-screen bg-blue-50 pb-20">
            {/* Header with Gradient */}
            <div className="bg-gradient-to-br from-blue-600 to-blue-800 text-white p-6">
                <div className="max-w-2xl mx-auto">
                    <button
                        onClick={() => navigate('/dashboard')}
                        className="flex items-center gap-2 text-white/80 hover:text-white mb-4"
                    >
                        <ArrowLeft size={20} />
                        Back
                    </button>
                    <h1 className="text-2xl font-bold mb-2">Create a Circle</h1>
                    <p className="text-white/80">Start a persistent coordination group</p>
                </div>
            </div>

            <div className="max-w-2xl mx-auto px-6 py-6">
                <div className="bg-white rounded-xl shadow-lg border border-gray-200 p-8">
                    <form onSubmit={handleSubmit} className="space-y-6">
                        {/* Circle Name */}
                        <div>
                            <label className="flex items-center gap-2 text-sm font-semibold text-gray-900 dark:text-white mb-2">
                                <Users size={16} className="text-blue-600" />
                                Circle Name *
                            </label>
                            <input
                                type="text"
                                name="name"
                                value={formData.name}
                                onChange={handleChange}
                                placeholder="e.g., Whitefield Badminton Club"
                                required
                                maxLength={100}
                                className="w-full px-4 py-3 rounded-lg bg-white border border-gray-300 text-gray-900 placeholder-gray-400 focus:border-blue-500 focus:ring-2 focus:ring-blue-500 outline-none transition-all"
                            />
                        </div>

                        {/* Description */}
                        <div>
                            <label className="flex items-center gap-2 text-sm font-semibold text-gray-900 dark:text-white mb-2">
                                <FileText size={16} className="text-blue-600" />
                                Description *
                            </label>
                            <textarea
                                name="description"
                                value={formData.description}
                                onChange={handleChange}
                                placeholder="What's this circle about? Who should join?"
                                required
                                rows={4}
                                maxLength={500}
                                className="w-full px-4 py-3 rounded-lg bg-white border border-gray-300 text-gray-900 placeholder-gray-400 focus:border-blue-500 focus:ring-2 focus:ring-blue-500 outline-none resize-none transition-all"
                            />
                        </div>

                        {/* Visibility */}
                        <div>
                            <label className="flex items-center gap-2 text-sm font-semibold text-gray-900 dark:text-white mb-3">
                                <Globe size={16} className="text-blue-600" />
                                Visibility
                            </label>
                            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                                <label className="flex items-center gap-3 p-4 rounded-lg border-2 cursor-pointer transition-all hover:bg-blue-50 has-[:checked]:border-blue-600 has-[:checked]:bg-blue-50 border-gray-300">
                                    <input
                                        type="radio"
                                        name="isPublic"
                                        value="true"
                                        checked={formData.isPublic}
                                        onChange={() => setFormData({ ...formData, isPublic: true })}
                                        className="w-4 h-4 text-blue-600 focus:ring-blue-500"
                                    />
                                    <div className="flex items-center gap-2">
                                        <Globe size={18} className="text-blue-600" />
                                        <div>
                                            <div className="text-sm font-semibold text-gray-900">Public</div>
                                            <div className="text-xs text-gray-500">Anyone can discover</div>
                                        </div>
                                    </div>
                                </label>
                                <label className="flex items-center gap-3 p-4 rounded-lg border-2 cursor-pointer transition-all hover:bg-blue-50 has-[:checked]:border-blue-600 has-[:checked]:bg-blue-50 border-gray-300">
                                    <input
                                        type="radio"
                                        name="isPublic"
                                        value="false"
                                        checked={!formData.isPublic}
                                        onChange={() => setFormData({ ...formData, isPublic: false })}
                                        className="w-4 h-4 text-blue-600 focus:ring-blue-500"
                                    />
                                    <div className="flex items-center gap-2">
                                        <Lock size={18} className="text-blue-600" />
                                        <div>
                                            <div className="text-sm font-semibold text-gray-900">Private</div>
                                            <div className="text-xs text-gray-500">Invite-only</div>
                                        </div>
                                    </div>
                                </label>
                            </div>
                        </div>

                        {/* Monthly Subscription */}
                        <div>
                            <label className="flex items-center gap-2 text-sm font-semibold text-gray-900 dark:text-white mb-2">
                                <IndianRupee size={16} className="text-blue-600" />
                                Monthly Subscription (Optional)
                            </label>
                            <div className="flex items-center gap-2">
                                <span className="text-gray-600">₹</span>
                                <input
                                    type="number"
                                    name="pricePerMonth"
                                    value={formData.pricePerMonth}
                                    onChange={handleChange}
                                    min="0"
                                    placeholder="0"
                                    className="w-32 px-4 py-3 rounded-lg bg-white border border-gray-300 text-gray-900 placeholder-gray-400 focus:border-blue-500 focus:ring-2 focus:ring-blue-500 outline-none transition-all"
                                />
                                <span className="text-gray-600">/month</span>
                            </div>
                            <p className="text-xs text-gray-500 mt-1">Set to 0 for free circles</p>
                        </div>

                        {/* Submit Button */}
                        <button
                            type="submit"
                            disabled={createMutation.isPending}
                            className="w-full bg-gradient-to-r from-blue-600 to-blue-800 hover:from-blue-700 hover:to-blue-900 text-white font-bold py-4 px-6 rounded-lg transition-all shadow-lg hover:shadow-xl transform hover:scale-[1.02] disabled:opacity-50 disabled:cursor-not-allowed disabled:transform-none flex items-center justify-center gap-2"
                        >
                            {createMutation.isPending ? (
                                <>
                                    <div className="w-5 h-5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
                                    Creating...
                                </>
                            ) : (
                                <>
                                    <Sparkles size={20} />
                                    Create Circle
                                </>
                            )}
                        </button>
                    </form>
                </div>
            </div>
        </div>
    );
};
