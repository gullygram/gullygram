import React, { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { huddleService, HuddleReport as HuddleReportData } from '@/services/huddleService';
import { EvidencePost } from '@/components/EvidencePost';

const ordinal = (n: number) => {
  const s = ['th', 'st', 'nd', 'rd'];
  const v = n % 100;
  return n + (s[(v - 20) % 10] || s[v] || s[0]);
};

const fmtTime = (iso?: string) => {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleTimeString('en-IN', { timeZone: 'Asia/Kolkata', hour: '2-digit', minute: '2-digit', hour12: true });
  } catch {
    return '';
  }
};

const fmtDate = (iso?: string) => {
  if (!iso) return '';
  try {
    return new Date(iso).toLocaleDateString('en-IN', { timeZone: 'Asia/Kolkata', day: 'numeric', month: 'short', year: 'numeric' });
  } catch {
    return '';
  }
};

// Server-generated timestamps (checkedInAt, createdAt) are UTC — treat them as UTC explicitly.
const fmtServerTime = (iso?: string) => fmtTime(iso ? (iso.endsWith('Z') ? iso : iso + 'Z') : iso);

const fmtPace = (secsPerKm: number) =>
  `${Math.floor(secsPerKm / 60)}:${String(secsPerKm % 60).padStart(2, '0')} /km`;

const fmtDuration = (secs: number) => {
  const m = Math.floor(secs / 60);
  const s = secs % 60;
  return s > 0 ? `${m}m ${s}s` : `${m}m`;
};

const avatarColors = ['#8b5cf6', '#06b6d4', '#10b981', '#f59e0b', '#ef4444', '#ec4899'];

export const HuddleReport: React.FC = () => {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [report, setReport] = useState<HuddleReportData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [showEvidence, setShowEvidence] = useState(false);

  useEffect(() => {
    if (!id) return;
    let cancelled = false;
    (async () => {
      setLoading(true);
      setError('');
      try {
        const data = await huddleService.getReport(id);
        if (!cancelled) setReport(data);
      } catch (e: any) {
        if (!cancelled) setError(e?.response?.data?.message ?? 'Could not load the report.');
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => { cancelled = true; };
  }, [id]);

  const shell = (children: React.ReactNode) => (
    <div style={{
      minHeight: '100vh', background: '#12111a',
      fontFamily: "'DM Sans', sans-serif", color: '#fff',
      display: 'flex', flexDirection: 'column',
    }}>
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '52px 20px 12px',
      }}>
        <button onClick={() => navigate(`/huddles/${id}`)} style={{
          width: 36, height: 36, borderRadius: '50%',
          background: 'rgba(255,255,255,0.08)', border: 'none',
          color: '#fff', fontSize: 18, cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>←</button>
        <span style={{ fontWeight: 700, fontSize: 16 }}>After-Action Report</span>
        <div style={{ width: 36 }} />
      </div>
      {children}
    </div>
  );

  if (loading) return shell(
    <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center', color: 'rgba(255,255,255,0.4)' }}>
      Loading report…
    </div>
  );

  if (error || !report) return shell(
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', gap: 12, padding: 20, textAlign: 'center' }}>
      <div style={{ fontSize: 40 }}>📭</div>
      <div style={{ color: '#ef4444', fontWeight: 600 }}>{error || 'Report not available'}</div>
      <button onClick={() => navigate(`/huddles/${id}`)} style={{
        marginTop: 8, background: 'rgba(255,255,255,0.06)', border: '1px solid rgba(255,255,255,0.12)',
        borderRadius: 12, color: '#fff', padding: '10px 20px', fontSize: 13, fontWeight: 600, cursor: 'pointer',
      }}>Back to huddle</button>
    </div>
  );

  const card: React.CSSProperties = {
    margin: '0 20px 14px',
    background: 'rgba(255,255,255,0.04)',
    border: '1px solid rgba(255,255,255,0.08)',
    borderRadius: 16, padding: 16,
  };

  return shell(
    <div style={{ paddingBottom: 40 }}>
      {/* Huddle banner */}
      <div style={{
        margin: '0 20px 16px',
        background: 'linear-gradient(135deg, #1a0f2e, #2d1b69)',
        borderRadius: 16, padding: '14px 16px',
        display: 'flex', alignItems: 'center', gap: 12,
        border: '1px solid rgba(138,43,226,0.2)',
      }}>
        <div style={{
          width: 44, height: 44, borderRadius: 12,
          background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontSize: 22, flexShrink: 0,
        }}>🏃</div>
        <div style={{ flex: 1 }}>
          <div style={{ fontWeight: 700, fontSize: 15 }}>{report.title}</div>
          <div style={{ color: 'rgba(255,255,255,0.45)', fontSize: 11, marginTop: 2 }}>
            {[report.circleName, report.locationName].filter(Boolean).join(' · ')}
          </div>
          <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 10, marginTop: 2 }}>
            {fmtDate(report.startTime)} · {fmtTime(report.startTime)}–{fmtTime(report.endTime)}
          </div>
        </div>
      </div>

      {/* Personal recap (everyone) */}
      <div style={{ ...card, textAlign: 'center' }}>
        {report.viewerCheckedIn ? (
          <>
            <div style={{ fontSize: 36 }}>✅</div>
            <div style={{ fontFamily: "'Bebas Neue', sans-serif", fontSize: 30, lineHeight: 1.1, marginTop: 4 }}>
              YOU SHOWED UP
            </div>
            {report.viewerArrivalPosition != null && (
              <div style={{ color: '#fc4c02', fontWeight: 700, fontSize: 14, marginTop: 4 }}>
                {ordinal(report.viewerArrivalPosition)} to arrive
              </div>
            )}
          </>
        ) : (
          <>
            <div style={{ fontSize: 36 }}>🌙</div>
            <div style={{ fontFamily: "'Bebas Neue', sans-serif", fontSize: 30, lineHeight: 1.1, marginTop: 4 }}>
              YOU MISSED THIS ONE
            </div>
            <div style={{ color: 'rgba(255,255,255,0.4)', fontSize: 12, marginTop: 4 }}>
              Catch the next huddle 💪
            </div>
          </>
        )}
        <div style={{
          display: 'flex', justifyContent: 'center', gap: 24, marginTop: 14,
        }}>
          <div>
            <div style={{ fontFamily: "'Bebas Neue', sans-serif", fontSize: 24 }}>{report.totalCheckedIn}</div>
            <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 9, fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1 }}>Showed up</div>
          </div>
          <div>
            <div style={{ fontFamily: "'Bebas Neue', sans-serif", fontSize: 24 }}>{report.streakDays} Day</div>
            <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 9, fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1 }}>Streak</div>
          </div>
          {report.karmaAwarded != null && (
            <div>
              <div style={{ fontFamily: "'Bebas Neue', sans-serif", fontSize: 24 }}>+{report.karmaAwarded}</div>
              <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 9, fontWeight: 700, textTransform: 'uppercase', letterSpacing: 1 }}>Karma</div>
            </div>
          )}
        </div>
      </div>

      {/* Admin: attendance rate */}
      {report.viewerIsAdmin && (
        <div style={{ ...card, display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div>
            <div style={{ fontWeight: 700, fontSize: 15 }}>
              {report.totalCheckedIn} / {report.totalJoined} showed up
            </div>
            <div style={{ color: 'rgba(255,255,255,0.35)', fontSize: 11, fontWeight: 600 }}>
              {report.attendanceRatePercent}% attendance
            </div>
          </div>
          <div style={{
            fontFamily: "'Bebas Neue', sans-serif",
            fontSize: 34,
            color: report.attendanceRatePercent >= 50 ? '#27ae60' : '#fc4c02',
          }}>{report.attendanceRatePercent}%</div>
        </div>
      )}

      {/* Attendee list */}
      <div style={card}>
        <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 10, color: 'rgba(255,255,255,0.7)' }}>
          Who showed up ({report.attendees.length})
        </div>
        {report.attendees.length === 0 && (
          <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 12 }}>Nobody checked in.</div>
        )}
        {report.attendees.map((a, i) => (
          <div key={a.userId} style={{
            display: 'flex', alignItems: 'center', gap: 12,
            padding: '8px 0',
            borderBottom: i < report.attendees.length - 1 ? '1px solid rgba(255,255,255,0.05)' : 'none',
          }}>
            <div style={{
              width: 26, height: 26, borderRadius: '50%',
              background: 'rgba(252,76,2,0.15)', color: '#fc4c02',
              display: 'flex', alignItems: 'center', justifyContent: 'center',
              fontSize: 11, fontWeight: 800, flexShrink: 0,
            }}>{a.arrivalPosition ?? i + 1}</div>
            {a.avatarUrl ? (
              <img src={a.avatarUrl} alt="" style={{ width: 30, height: 30, borderRadius: '50%', objectFit: 'cover' }} />
            ) : (
              <div style={{
                width: 30, height: 30, borderRadius: '50%',
                background: avatarColors[i % avatarColors.length],
                display: 'flex', alignItems: 'center', justifyContent: 'center',
                fontSize: 12, fontWeight: 700,
              }}>{((a.realName || a.alias) || '?').charAt(0).toUpperCase()}</div>
            )}
            <div style={{ flex: 1, fontSize: 13, fontWeight: 600, display: 'flex', alignItems: 'center', gap: 6 }}>
              {a.realName || a.alias}
              {a.managed && <span style={{ fontSize: 9, fontWeight: 800, color: '#8b5cf6', background: 'rgba(139,92,246,0.15)', padding: '1px 5px', borderRadius: 4, textTransform: 'uppercase', letterSpacing: '0.04em' }}>Kid</span>}
            </div>
            <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 11 }}>{fmtServerTime(a.checkedInAt)}</div>
          </div>
        ))}
      </div>

      {/* Admin: run stats */}
      {report.viewerIsAdmin && (() => {
        const runners = report.attendees.filter(a => a.runDistanceKm != null);
        return (
          <div style={card}>
            <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 10, color: 'rgba(255,255,255,0.7)' }}>
              🏃 Run Stats ({runners.length} logged)
            </div>
            {runners.length === 0 ? (
              <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 12 }}>No run data logged yet.</div>
            ) : (
              <>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 72px 72px 80px', gap: 4, marginBottom: 6, color: 'rgba(255,255,255,0.3)', fontSize: 10, fontWeight: 700, textTransform: 'uppercase', letterSpacing: '0.05em' }}>
                  <span>Runner</span><span style={{ textAlign: 'right' }}>Dist</span><span style={{ textAlign: 'right' }}>Time</span><span style={{ textAlign: 'right' }}>Pace</span>
                </div>
                {runners.map((a, i) => (
                  <div key={a.userId} style={{
                    display: 'grid', gridTemplateColumns: '1fr 72px 72px 80px', gap: 4,
                    alignItems: 'center', padding: '7px 0',
                    borderBottom: i < runners.length - 1 ? '1px solid rgba(255,255,255,0.05)' : 'none',
                    fontSize: 13,
                  }}>
                    <div style={{ fontWeight: 600, display: 'flex', alignItems: 'center', gap: 6 }}>
                      {a.runSource === 'STRAVA_LINK' && <span style={{ fontSize: 10, color: '#fc4c02', fontWeight: 800 }}>STR</span>}
                      {a.realName || a.alias}
                    </div>
                    <div style={{ textAlign: 'right', fontWeight: 700, color: '#8b5cf6' }}>{a.runDistanceKm} km</div>
                    <div style={{ textAlign: 'right', color: 'rgba(255,255,255,0.6)' }}>{fmtDuration(a.runDurationSeconds!)}</div>
                    <div style={{ textAlign: 'right', color: 'rgba(255,255,255,0.5)', fontSize: 11 }}>{a.runPaceSecondsPerKm ? fmtPace(a.runPaceSecondsPerKm) : '—'}</div>
                  </div>
                ))}
              </>
            )}
          </div>
        );
      })()}

      {/* Admin: no-shows */}
      {report.viewerIsAdmin && report.noShows.length > 0 && (
        <div style={card}>
          <div style={{ fontWeight: 700, fontSize: 13, marginBottom: 10, color: 'rgba(255,255,255,0.7)' }}>
            Didn't make it ({report.noShows.length})
          </div>
          {report.noShows.map((a, i) => (
            <div key={a.userId} style={{
              display: 'flex', alignItems: 'center', gap: 12,
              padding: '8px 0',
              borderBottom: i < report.noShows.length - 1 ? '1px solid rgba(255,255,255,0.05)' : 'none',
              opacity: 0.65,
            }}>
              {a.avatarUrl ? (
                <img src={a.avatarUrl} alt="" style={{ width: 30, height: 30, borderRadius: '50%', objectFit: 'cover' }} />
              ) : (
                <div style={{
                  width: 30, height: 30, borderRadius: '50%',
                  background: 'rgba(255,255,255,0.1)',
                  display: 'flex', alignItems: 'center', justifyContent: 'center',
                  fontSize: 12, fontWeight: 700,
                }}>{((a.realName || a.alias) || '?').charAt(0).toUpperCase()}</div>
              )}
              <div style={{ flex: 1, fontSize: 13, fontWeight: 600, display: 'flex', alignItems: 'center', gap: 6 }}>
                {a.realName || a.alias}
                {a.managed && <span style={{ fontSize: 9, fontWeight: 800, color: '#8b5cf6', background: 'rgba(139,92,246,0.15)', padding: '1px 5px', borderRadius: 4, textTransform: 'uppercase', letterSpacing: '0.04em' }}>Kid</span>}
              </div>
              <div style={{ color: 'rgba(255,255,255,0.25)', fontSize: 11 }}>no-show</div>
            </div>
          ))}
        </div>
      )}

      {/* Generate evidence post */}
      <button onClick={() => setShowEvidence(true)} style={{
        margin: '6px 20px 0', width: 'calc(100% - 40px)',
        background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
        border: 'none', borderRadius: 16,
        color: '#fff', fontFamily: "'DM Sans', sans-serif",
        fontSize: 15, fontWeight: 700, padding: 16, cursor: 'pointer',
        boxShadow: '0 8px 28px rgba(252,76,2,0.35)',
        display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
      }}>
        🏆 &nbsp; Generate Evidence Post
      </button>

      {showEvidence && (
        <EvidencePost
          circleName={report.circleName || report.title}
          location={report.locationName || ''}
          sessionNumber={1}
          memberCount={report.totalCheckedIn}
          streakDays={report.streakDays}
          time={fmtTime(report.startTime)}
          date={fmtDate(report.startTime)}
          members={report.attendees.map(a => a.alias)}
          onClose={() => setShowEvidence(false)}
        />
      )}
    </div>
  );
};
