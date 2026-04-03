import React, { useState, useEffect } from 'react';
import { Search as SearchIcon, Users, Radio, Disc } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { searchService } from '../services/searchService';
import { UserSummary } from '@/types/User';
import { Circle } from '@/types/circle';
import { Huddle } from '@/services/huddleService';

const Search: React.FC = () => {
    const [query, setQuery] = useState('');
    const [activeTab, setActiveTab] = useState<'users' | 'circles' | 'huddles'>('users');
    const [userResults, setUserResults] = useState<UserSummary[]>([]);
    const [circleResults, setCircleResults] = useState<Circle[]>([]);
    const [huddleResults, setHuddleResults] = useState<Huddle[]>([]);
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();

    useEffect(() => {
        const delayDebounceFn = setTimeout(async () => {
            if (query.length < 2) {
                setUserResults([]);
                setCircleResults([]);
                setHuddleResults([]);
                return;
            }

            setLoading(true);
            try {
                if (activeTab === 'users') {
                    const results = await searchService.searchUsers(query);
                    setUserResults(results);
                } else if (activeTab === 'circles') {
                    const results = await searchService.searchCircles(query);
                    setCircleResults(results);
                } else if (activeTab === 'huddles') {
                    const results = await searchService.searchHuddles(query);
                    setHuddleResults(results);
                }
            } catch (error) {
                console.error('Search failed:', error);
            } finally {
                setLoading(false);
            }
        }, 500);

        return () => clearTimeout(delayDebounceFn);
    }, [query, activeTab]);

    return (
        <div className="min-h-screen theme-bg theme-text pb-20">
            <div className="px-4 max-w-2xl mx-auto" style={{ paddingTop: 'calc(var(--safe-area-top, 0px) + 0.5rem)' }}>
                {/* Header */}
                <h1
                    className="text-3xl font-extrabold tracking-tight mb-6"
                    style={{ color: 'var(--accent)' }}
                >
                    Explore
                </h1>

                {/* Search Input */}
                <div className="relative mb-6">
                    <div className="absolute inset-y-0 left-0 pl-4 flex items-center pointer-events-none">
                        <SearchIcon className="h-5 w-5 theme-text-mut" />
                    </div>
                    <input
                        type="text"
                        className="block w-full pl-11 pr-4 py-3 rounded-xl leading-5 theme-text transition-colors shadow-inner"
                        style={{
                            backgroundColor: 'var(--bg-input)',
                            border: '1px solid var(--border-subtle)',
                        }}
                        placeholder="Find people, circles, or huddles..."
                        value={query}
                        onChange={(e) => setQuery(e.target.value)}
                    />
                </div>

                {/* Tabs */}
                <div
                    className="flex rounded-lg p-1 mb-6 shadow-sm"
                    style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                >
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'users'
                            ? 'shadow'
                            : 'theme-text-sec hover:opacity-80'
                            }`}
                        style={activeTab === 'users' ? { backgroundColor: 'var(--bg-hover)', color: 'var(--accent)' } : {}}
                        onClick={() => setActiveTab('users')}
                    >
                        <Users className="w-4 h-4" /> People
                    </button>
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'circles'
                            ? 'shadow'
                            : 'theme-text-sec hover:opacity-80'
                            }`}
                        style={activeTab === 'circles' ? { backgroundColor: 'var(--bg-hover)', color: 'var(--accent)' } : {}}
                        onClick={() => setActiveTab('circles')}
                    >
                        <Disc className="w-4 h-4" /> Circles
                    </button>
                    <button
                        className={`flex-1 py-2 px-3 text-sm font-medium rounded-md flex items-center justify-center gap-2 transition-all ${activeTab === 'huddles'
                            ? 'shadow'
                            : 'theme-text-sec hover:opacity-80'
                            }`}
                        style={activeTab === 'huddles' ? { backgroundColor: 'var(--bg-hover)', color: 'var(--accent)' } : {}}
                        onClick={() => setActiveTab('huddles')}
                    >
                        <Radio className="w-4 h-4" /> Huddles
                    </button>
                </div>

                {/* Results */}
                {loading ? (
                    <div className="space-y-4">
                        {[1, 2, 3].map((i) => (
                            <div
                                key={i}
                                className="rounded-xl shadow-md p-4 animate-pulse"
                                style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                            >
                                <div className="flex items-center gap-4">
                                    <div className="w-12 h-12 rounded-full" style={{ backgroundColor: 'var(--bg-hover)' }}></div>
                                    <div className="flex-1 space-y-3">
                                        <div className="h-4 rounded w-1/3" style={{ backgroundColor: 'var(--bg-hover)' }}></div>
                                        <div className="h-3 rounded w-1/4" style={{ backgroundColor: 'var(--bg-hover)' }}></div>
                                    </div>
                                </div>
                            </div>
                        ))}
                    </div>
                ) : (
                    <div className="space-y-4">
                        {/* Users Tab */}
                        {activeTab === 'users' && (
                            <div className="space-y-3">
                                {userResults.length === 0 && query.length >= 2 && (
                                    <p className="text-center theme-text-mut mt-10">No users found.</p>
                                )}
                                {userResults.length === 0 && query.length < 2 && (
                                    <div
                                        className="text-center py-12 px-4 border border-dashed rounded-xl"
                                        style={{ borderColor: 'var(--border-subtle)' }}
                                    >
                                        <Users className="w-8 h-8 mx-auto theme-text-mut mb-2" />
                                        <p className="theme-text-sec text-sm">Search for friends and local operators.</p>
                                    </div>
                                )}
                                {userResults.map((u) => (
                                    <div
                                        key={u.userId}
                                        className="flex items-center p-4 rounded-xl transition-colors cursor-pointer group"
                                        style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                                        onClick={() => navigate(`/user/${u.userId}`)}
                                    >
                                        <img
                                            src={u.avatarUrl || `https://ui-avatars.com/api/?name=${u.alias}&background=random`}
                                            alt={u.alias}
                                            className="w-12 h-12 rounded-full mr-4 object-cover ring-2 transition-all"
                                            style={{ '--tw-ring-color': 'var(--border-subtle)' } as React.CSSProperties}
                                        />
                                        <div className="flex-1">
                                            <h3 className="font-bold theme-text transition-colors">{u.name || u.alias}</h3>
                                            <p className="text-sm theme-text-sec">@{u.alias}</p>
                                        </div>
                                        {u.isFriend && (
                                            <span
                                                className="px-2 py-1 text-xs font-medium rounded-md"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)', border: '1px solid var(--badge-border)' }}
                                            >
                                                Friend
                                            </span>
                                        )}
                                    </div>
                                ))}
                            </div>
                        )}

                        {/* Circles Tab */}
                        {activeTab === 'circles' && (
                            <div className="space-y-3">
                                {circleResults.length === 0 && query.length >= 2 && (
                                    <p className="text-center theme-text-mut mt-10">No circles found.</p>
                                )}
                                {circleResults.length === 0 && query.length < 2 && (
                                    <div
                                        className="text-center py-12 px-4 border border-dashed rounded-xl"
                                        style={{ borderColor: 'var(--border-subtle)' }}
                                    >
                                        <Disc className="w-8 h-8 mx-auto theme-text-mut mb-2" />
                                        <p className="theme-text-sec text-sm">Find local communities and squads.</p>
                                    </div>
                                )}
                                {circleResults.map((circle) => (
                                    <div
                                        key={circle.id}
                                        className="p-4 text-left rounded-xl transition-colors cursor-pointer group"
                                        style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                                        onClick={() => navigate(`/circle/${circle.id}`)}
                                    >
                                        <div className="flex items-start justify-between">
                                            <div>
                                                <h3 className="text-lg font-bold theme-text transition-colors">{circle.name}</h3>
                                                <p className="text-sm mb-3 mt-1 theme-text-sec line-clamp-2">{circle.description}</p>
                                            </div>
                                            <div
                                                className="flex-shrink-0 p-2 rounded-lg"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)', border: '1px solid var(--badge-border)' }}
                                            >
                                                <Disc className="w-5 h-5" />
                                            </div>
                                        </div>
                                        <div className="flex items-center gap-3 mt-2">
                                            <span
                                                className="px-2.5 py-1 text-xs font-semibold rounded-md"
                                                style={{ backgroundColor: 'var(--badge-bg)', color: 'var(--accent)', border: '1px solid var(--badge-border)' }}
                                            >
                                                {circle.isPublic ? 'Public' : 'Private'}
                                            </span>
                                        </div>
                                    </div>
                                ))}
                            </div>
                        )}

                        {/* Huddles Tab */}
                        {activeTab === 'huddles' && (
                            <div className="space-y-3">
                                {huddleResults.length === 0 && query.length >= 2 && (
                                    <p className="text-center theme-text-mut mt-10">No live huddles found.</p>
                                )}
                                {huddleResults.length === 0 && query.length < 2 && (
                                    <div
                                        className="text-center py-12 px-4 border border-dashed rounded-xl"
                                        style={{ borderColor: 'var(--border-subtle)' }}
                                    >
                                        <Radio className="w-8 h-8 mx-auto theme-text-mut mb-2 animate-pulse" />
                                        <p className="theme-text-sec text-sm">Discover live operations happening right now.</p>
                                    </div>
                                )}
                                {huddleResults.map((huddle) => (
                                    <div
                                        key={huddle.id}
                                        className="p-4 text-left rounded-xl transition-all cursor-pointer group relative overflow-hidden"
                                        style={{ backgroundColor: 'var(--bg-surface)', border: '1px solid var(--border-subtle)' }}
                                        onClick={() => navigate(`/huddle/${huddle.id}`)}
                                    >
                                        <h3 className="text-xl font-bold theme-text transition-colors mb-2 pr-4">{huddle.title}</h3>

                                        <div className="flex flex-wrap gap-2 text-xs font-medium theme-text-sec">
                                            <span
                                                className="px-2.5 py-1 rounded"
                                                style={{ backgroundColor: 'var(--bg-hover)', border: '1px solid var(--border-subtle)' }}
                                            >
                                                Live Now
                                            </span>
                                            {huddle.maxParticipants && (
                                                <span
                                                    className="px-2.5 py-1 rounded"
                                                    style={{ backgroundColor: 'var(--bg-hover)', border: '1px solid var(--border-subtle)' }}
                                                >
                                                    Max: {huddle.maxParticipants}
                                                </span>
                                            )}
                                        </div>
                                    </div>
                                ))}
                            </div>
                        )}
                    </div>
                )}
            </div>
        </div>
    );
};

export default Search;
