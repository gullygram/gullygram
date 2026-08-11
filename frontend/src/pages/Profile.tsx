import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { Settings, Lock, Edit2, ArrowLeft, X, Save, LayoutDashboard, Shield, Users, Flame } from 'lucide-react';
import { Button } from '@/components/ui/Button';
import { Input } from '@/components/ui/Input';
import { InterestPill } from '@/components/ui/InterestPill';

import { ImageUpload } from '@/components/ImageUpload';
import { profileService } from '@/services/profileService';
import { interestService } from '@/services/interestService';
import { relationshipService } from '@/services/relationshipService';
import { useAuthStore } from '@/store/authStore';

import { KarmaBadge } from '@/components/karma/KarmaBadge';
import { karmaService } from '@/services/karmaService';

export const Profile: React.FC = () => {
    const navigate = useNavigate();
    const queryClient = useQueryClient();
    const { isAuthenticated, alias } = useAuthStore();
    const [isEditing, setIsEditing] = useState(false);
    const [editForm, setEditForm] = useState({
        alias: '',
        realName: '',
        bio: '',
        avatarUrlAlias: ''
    });

    const { data: profileData, isLoading } = useQuery({
        queryKey: ['profile'],
        queryFn: profileService.getProfile,
        enabled: isAuthenticated,
    });

    const { data: interests } = useQuery({
        queryKey: ['myInterests'],
        queryFn: interestService.getMyInterests,
    });

    const { data: relationshipCounts } = useQuery({
        queryKey: ['relationship-counts'],
        queryFn: relationshipService.getCounts,
    });

    const { data: karmaScore, isLoading: isKarmaLoading } = useQuery({
        queryKey: ['karma-score'],
        queryFn: karmaService.getKarmaScore,
        enabled: isAuthenticated,
    });

    // Initialize radius from profile data
    const [radius, setRadius] = useState(5);
    const [originalRadius, setOriginalRadius] = useState(5);

    useEffect(() => {
        if (profileData) {
            setRadius(profileData.defaultRadiusKm || 5);
            setOriginalRadius(profileData.defaultRadiusKm || 5);
            setEditForm({
                alias: profileData.alias || '',
                realName: profileData.realName || '',
                bio: profileData.bio || '',
                avatarUrlAlias: profileData.avatarUrlAlias || ''
            });
        }
    }, [profileData]);

    const updateProfileMutation = useMutation({
        mutationFn: profileService.updateProfile,
        onSuccess: () => {
            queryClient.invalidateQueries({ queryKey: ['profile'] });
            setIsEditing(false);
            setOriginalRadius(radius);
        },
        onError: (error: any) => {
            alert(`Failed to update profile: ${error.message}`);
        }
    });

    const handleRadiusChange = (e: React.ChangeEvent<HTMLInputElement>) => {
        setRadius(parseInt(e.target.value));
    };

    const handleSaveRadius = () => {
        updateProfileMutation.mutate({ defaultRadiusKm: radius });
    };

    const handleEditSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        updateProfileMutation.mutate({
            alias: editForm.alias,
            realName: editForm.realName,
            bio: editForm.bio,
            avatarUrlAlias: editForm.avatarUrlAlias
        });
    };

    const handleAvatarUploaded = (url: string) => {
        setEditForm(prev => ({ ...prev, avatarUrlAlias: url }));
    };

    if (isLoading) {
        return <div className="min-h-screen theme-bg flex items-center justify-center theme-text">Loading...</div>;
    }

    return (
        <div className="min-h-screen theme-bg pb-20 relative">
            {/* Edit Profile Modal */}
            {isEditing && (
                <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/50 animate-fade-in">
                    <div className="rounded-2xl theme-surface theme-shadow w-full max-w-md p-6 relative h-[80vh] overflow-y-auto" style={{ border: '1px solid var(--border-subtle)' }}>
                        <button
                            onClick={() => setIsEditing(false)}
                            className="absolute top-4 right-4 theme-text-sec hover:opacity-70"
                        >
                            <X size={24} />
                        </button>
                        <h2 className="text-xl font-bold theme-text mb-6">Edit Profile</h2>

                        <form onSubmit={handleEditSubmit} className="space-y-4">
                            <div className="flex justify-center mb-6">
                                <div className="w-32 h-32">
                                    <ImageUpload
                                        currentImageUrl={editForm.avatarUrlAlias}
                                        onImageUploaded={handleAvatarUploaded}
                                        folder="avatars"
                                        circle={true}
                                        label="Upload Avatar"
                                        className="w-full h-full"
                                    />
                                </div>
                            </div>

                            <Input
                                label="Alias (Username)"
                                value={editForm.alias}
                                onChange={(e) => setEditForm(prev => ({ ...prev, alias: e.target.value }))}
                            />
                            <Input
                                label="Real Name"
                                value={editForm.realName}
                                onChange={(e) => setEditForm(prev => ({ ...prev, realName: e.target.value }))}
                            />
                            <div>
                                <label className="block text-sm font-medium theme-text-sec mb-1">Bio</label>
                                <textarea
                                    value={editForm.bio}
                                    onChange={(e) => setEditForm(prev => ({ ...prev, bio: e.target.value }))}
                                    className="w-full px-4 py-2 rounded-lg resize-none theme-input"
                                    style={{ border: '1px solid var(--border-subtle)' }}
                                    rows={3}
                                    maxLength={160}
                                />
                            </div>

                            <Button
                                type="submit"
                                className="w-full"
                                loading={updateProfileMutation.isPending}
                            >
                                Save Changes
                            </Button>
                        </form>
                    </div>
                </div>
            )}

            {/* Navigation Icons */}
            <div className="absolute left-4 z-50" style={{ top: 'calc(var(--safe-area-top, 0px) + 8px)' }}>
                <button
                    onClick={() => navigate('/feed')}
                    className="p-2 text-white hover:bg-white/20 rounded-full transition-colors"
                >
                    <ArrowLeft size={24} />
                </button>
            </div>
            <div className="absolute right-4 z-50 flex gap-2" style={{ top: 'calc(var(--safe-area-top, 0px) + 8px)' }}>
                <button
                    onClick={() => navigate('/dashboard')}
                    className="p-2 text-white hover:bg-white/20 rounded-full transition-colors"
                    title="Dashboard"
                >
                    <LayoutDashboard size={24} />
                </button>
                <button
                    onClick={() => navigate('/settings')}
                    className="p-2 text-white hover:bg-white/20 rounded-full transition-colors"
                    title="Settings"
                >
                    <Settings size={24} />
                </button>
            </div>

            {/* Profile Header with Gradient */}
            <div className="gradient-purple-blue pb-24 px-6" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 3rem)' }}>
                <div className="max-w-md mx-auto">
                    <div className="text-center text-white mb-4">
                        <h1 className="text-2xl font-bold">GullyGram</h1>
                    </div>
                </div>
            </div>

            {/* Profile Content */}
            <div className="max-w-md mx-auto px-6 -mt-16">
                <div className="rounded-2xl theme-surface theme-shadow p-6 mb-6 animate-slide-up" style={{ border: '1px solid var(--border-subtle)' }}>
                    {/* Avatar */}
                    <div className="flex justify-center -mt-20 mb-4">
                        <div className="relative">
                            <div className="w-32 h-32 rounded-full gradient-primary p-1">
                                <div className="w-full h-full rounded-full bg-white flex items-center justify-center overflow-hidden">
                                    {profileData?.avatarUrlAlias ? (
                                        <img
                                            src={profileData.avatarUrlAlias}
                                            alt="Profile"
                                            className="w-full h-full object-cover"
                                        />
                                    ) : (
                                        <div className="w-full h-full bg-gradient-to-br from-purple-200 to-blue-200 flex items-center justify-center text-4xl font-bold text-primary-purple">
                                            {profileData?.alias?.[0]?.toUpperCase() || alias?.[0]?.toUpperCase() || 'U'}
                                        </div>
                                    )}
                                </div>
                            </div>
                            <button
                                onClick={() => setIsEditing(true)}
                                className="absolute bottom-0 right-0 bg-primary-purple text-white p-2 rounded-full shadow-lg hover:bg-purple-700 transition-transform hover:scale-110"
                            >
                                <Edit2 size={16} />
                            </button>
                        </div>
                    </div>

                    {/* Karma Badge + Streak Integration */}
                    <div className="flex justify-center items-center gap-3 mb-6 flex-wrap">
                        <KarmaBadge score={karmaScore ?? 0} isLoading={isKarmaLoading} />
                        {(profileData?.streakCount ?? 0) > 0 ? (
                            <div
                                className="flex items-center gap-1.5 px-3 py-1.5 rounded-full"
                                style={{
                                    backgroundColor: 'rgba(249,115,22,0.1)',
                                    border: '1px solid rgba(249,115,22,0.3)',
                                    color: '#F97316',
                                }}
                                title={`${profileData?.streakCount} day streak`}
                            >
                                <Flame size={14} fill="currentColor" />
                                <span className="text-sm font-bold">{profileData?.streakCount}</span>
                                <span className="text-xs font-semibold uppercase tracking-wide">day streak</span>
                            </div>
                        ) : (
                            <div
                                className="flex items-center gap-1.5 px-3 py-1.5 rounded-full"
                                style={{
                                    backgroundColor: 'var(--bg-hover)',
                                    border: '1px solid var(--border-subtle)',
                                    color: 'var(--text-muted)',
                                }}
                            >
                                <Flame size={14} />
                                <span className="text-xs font-semibold uppercase tracking-wide">Start your streak</span>
                            </div>
                        )}
                    </div>

                    {/* Username and Real Name */}
                    <div className="text-center mb-2">
                        <h2 className="text-2xl font-bold theme-text">
                            @{profileData?.alias || alias || 'username'}
                        </h2>
                        <div className="flex items-center justify-center gap-1 text-gray-600 mt-1">
                            <span className="text-sm">{profileData?.realName || 'Real Name'}</span>
                            <Lock size={14} />
                        </div>
                    </div>

                    {/* Bio */}
                    <p className="text-center theme-text-sec text-sm mb-4 break-words">
                        {profileData?.bio || 'No bio yet.'}
                    </p>

                    {/* Stats */}
                    <div className="grid grid-cols-2 gap-4 mb-6">
                        <button
                            onClick={() => navigate('/discover', { state: { tab: 'friends' } })}
                            className="flex flex-col items-center justify-center py-4 theme-hover rounded-lg transition-colors" style={{ border: '1px solid var(--border-subtle)' }}
                        >
                            <div className="flex items-center gap-2 mb-1">
                                <Users size={16} className="text-gray-400" />
                                <div className="text-2xl font-bold theme-text leading-none">
                                    {relationshipCounts?.friends || 0}
                                </div>
                            </div>
                            <div className="text-xs text-primary-purple font-semibold uppercase tracking-wider">Squad</div>
                        </button>
                        <button
                            onClick={() => navigate('/discover', { state: { tab: 'requests' } })}
                            className="flex flex-col items-center justify-center py-4 theme-hover rounded-lg transition-colors" style={{ border: '1px solid var(--border-subtle)' }}
                        >
                            <div className="flex items-center gap-2 mb-1">
                                <Shield size={16} className="text-gray-400" />
                                <div className="text-2xl font-bold theme-text leading-none">
                                    {relationshipCounts?.pendingRequests || 0}
                                </div>
                            </div>
                            <div className="text-xs text-primary-purple font-semibold uppercase tracking-wider">Requests</div>
                        </button>
                    </div>
                </div>

                {/* Radius Slider Card */}
                <div className="rounded-2xl theme-surface theme-shadow p-6 mb-6" style={{ border: '1px solid var(--border-subtle)' }}>
                    <div className="flex justify-between items-center mb-3">
                        <h3 className="font-bold theme-text">Your Radius: {radius}km</h3>
                        {radius !== originalRadius && (
                            <button
                                onClick={handleSaveRadius}
                                disabled={updateProfileMutation.isPending}
                                className="text-primary-purple text-sm font-semibold flex items-center gap-1 hover:text-purple-700"
                            >
                                <Save size={16} />
                                Save
                            </button>
                        )}
                    </div>
                    <input
                        type="range"
                        min="1"
                        max="50"
                        step="1"
                        value={radius}
                        onChange={handleRadiusChange}
                        className="w-full h-2 rounded-lg appearance-none cursor-pointer" style={{ accentColor: 'var(--accent)', background: 'var(--border-subtle)' }}
                    />
                    <div className="flex justify-between text-xs theme-text-mut mt-2">
                        <span>1km</span>
                        <span>50km</span>
                    </div>
                </div>

                {/* Interest Tags Card */}
                <div className="rounded-2xl theme-surface theme-shadow p-6 mb-6" style={{ border: '1px solid var(--border-subtle)' }}>
                    <div className="flex justify-between items-center mb-3">
                        <h3 className="font-bold theme-text">Interest tags</h3>
                        <button
                            onClick={() => navigate('/onboarding/interests')}
                            className="text-primary-purple text-sm font-semibold hover:underline"
                        >
                            Edit
                        </button>
                    </div>
                    <div className="flex flex-wrap gap-2">
                        {interests && interests.length > 0 ? (
                            interests.map((interest) => (
                                <InterestPill key={interest.id} name={interest.name} />
                            ))
                        ) : (
                            <p className="text-sm theme-text-mut italic">No interests selected</p>
                        )}
                    </div>
                </div>

                {/* Edit Profile Button */}
                <Button
                    variant="secondary"
                    size="lg"
                    className="w-full mb-6"
                    onClick={() => setIsEditing(true)}
                >
                    Edit Profile
                </Button>
            </div>

        </div>
    );
};
