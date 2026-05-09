import React, { useEffect, useRef, useState, useCallback } from 'react';
import QRCode from 'qrcode';
import { checkinService, QRResponse } from '../../services/checkinService';

interface Props {
  huddleId: string;
  huddleTitle: string;
  circleName: string;
  locationName: string;
  onClose: () => void;
}

const REFRESH_MS = 15 * 60 * 1000; // 15 minutes

export const HuddleQRScreen: React.FC<Props> = ({
  huddleId, huddleTitle, circleName, locationName, onClose,
}) => {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const [qr, setQr] = useState<QRResponse | null>(null);
  const [secondsLeft, setSecondsLeft] = useState(0);
  const [error, setError] = useState('');
  const refreshTimer = useRef<ReturnType<typeof setTimeout>>();
  const countdownTimer = useRef<ReturnType<typeof setInterval>>();
  const pollTimer = useRef<ReturnType<typeof setInterval>>();

  const loadQR = useCallback(async () => {
    try {
      const data = await checkinService.generateQR(huddleId);
      setQr(data);
      const expires = new Date(data.expiresAt).getTime();
      setSecondsLeft(Math.max(0, Math.floor((expires - Date.now()) / 1000)));
      if (canvasRef.current) {
        await QRCode.toCanvas(canvasRef.current, data.token, {
          width: 220,
          margin: 1,
          color: { dark: '#111111', light: '#ffffff' },
        });
      }
    } catch {
      setError('Could not load QR. Are you the circle owner?');
    }
  }, [huddleId]);

  const pollStatus = useCallback(async () => {
    try {
      const data = await checkinService.getCheckinStatus(huddleId);
      setQr(data);
    } catch { /* ignore */ }
  }, [huddleId]);

  useEffect(() => {
    loadQR();

    // Refresh QR every 15 min
    refreshTimer.current = setInterval(loadQR, REFRESH_MS);

    // Poll check-in count every 10s
    pollTimer.current = setInterval(pollStatus, 10_000);

    return () => {
      clearInterval(refreshTimer.current);
      clearInterval(countdownTimer.current);
      clearInterval(pollTimer.current);
    };
  }, [loadQR, pollStatus]);

  // Countdown tick
  useEffect(() => {
    countdownTimer.current = setInterval(() => {
      setSecondsLeft(s => (s > 0 ? s - 1 : 0));
    }, 1000);
    return () => clearInterval(countdownTimer.current);
  }, []);

  const formatTime = (s: number) => {
    const m = String(Math.floor(s / 60)).padStart(2, '0');
    const sec = String(s % 60).padStart(2, '0');
    return `${m}:${sec}`;
  };

  const avatarColors = ['#8b5cf6', '#06b6d4', '#10b981', '#f59e0b', '#ef4444', '#ec4899'];

  return (
    <div style={{
      position: 'fixed', inset: 0, zIndex: 1000,
      background: '#12111a',
      display: 'flex', flexDirection: 'column',
      fontFamily: "'DM Sans', sans-serif",
    }}>
      {/* Top bar */}
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '52px 20px 12px',
      }}>
        <button onClick={onClose} style={{
          width: 36, height: 36, borderRadius: '50%',
          background: 'rgba(255,255,255,0.08)', border: 'none',
          color: '#fff', fontSize: 18, cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>←</button>
        <span style={{ color: '#fff', fontWeight: 700, fontSize: 16 }}>Check-in QR</span>
        <div style={{ width: 36 }} />
      </div>

      {/* Huddle banner */}
      <div style={{
        margin: '0 20px 20px',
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
          <div style={{ color: '#fff', fontWeight: 700, fontSize: 14 }}>{huddleTitle}</div>
          <div style={{ color: 'rgba(255,255,255,0.4)', fontSize: 11, marginTop: 2 }}>
            {circleName} · {locationName}
          </div>
        </div>
        <div style={{
          display: 'flex', alignItems: 'center', gap: 5,
          background: 'rgba(39,174,96,0.12)',
          border: '1px solid rgba(39,174,96,0.25)',
          borderRadius: 20, padding: '5px 10px',
        }}>
          <div style={{
            width: 7, height: 7, borderRadius: '50%', background: '#27ae60',
            animation: 'blink 1.5s ease-in-out infinite',
          }} />
          <span style={{ color: '#27ae60', fontSize: 10, fontWeight: 700 }}>LIVE</span>
        </div>
      </div>

      {/* QR code */}
      <div style={{ textAlign: 'center', padding: '0 20px' }}>
        <p style={{
          color: 'rgba(255,255,255,0.35)', fontSize: 10, fontWeight: 700,
          letterSpacing: '2px', textTransform: 'uppercase', marginBottom: 14,
        }}>Show this to your warriors</p>

        {error ? (
          <div style={{ color: '#ef4444', fontSize: 14, padding: 20 }}>{error}</div>
        ) : (
          <div style={{
            background: '#fff', borderRadius: 20, padding: 16,
            display: 'inline-block',
            boxShadow: '0 20px 60px rgba(0,0,0,0.5)',
            position: 'relative',
          }}>
            <canvas ref={canvasRef} style={{ display: 'block', borderRadius: 8 }} />
            {/* G logo overlay */}
            <div style={{
              position: 'absolute', inset: 0,
              display: 'flex', alignItems: 'center', justifyContent: 'center',
              pointerEvents: 'none',
            }}>
              <div style={{
                width: 40, height: 40, borderRadius: 10,
                background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
                display: 'flex', alignItems: 'center', justifyContent: 'center',
                fontWeight: 800, fontSize: 18, color: '#fff',
                border: '3px solid #fff',
              }}>G</div>
            </div>
          </div>
        )}

        {/* Countdown */}
        <div style={{ marginTop: 16, marginBottom: 20 }}>
          <div style={{
            fontFamily: "'Bebas Neue', sans-serif",
            fontSize: 34, color: secondsLeft < 60 ? '#ef4444' : '#fc4c02', lineHeight: 1,
          }}>{formatTime(secondsLeft)}</div>
          <div style={{ color: 'rgba(255,255,255,0.3)', fontSize: 10, fontWeight: 700, letterSpacing: '1.5px', textTransform: 'uppercase' }}>
            QR refreshes in
          </div>
        </div>
      </div>

      {/* Check-in count */}
      <div style={{
        margin: '0 20px 12px',
        background: 'rgba(255,255,255,0.04)',
        border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 14, padding: '14px 16px',
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          {/* Mini avatars */}
          <div style={{ display: 'flex' }}>
            {Array.from({ length: Math.min(qr?.checkedInCount ?? 0, 4) }).map((_, i) => (
              <div key={i} style={{
                width: 28, height: 28, borderRadius: '50%',
                background: avatarColors[i % avatarColors.length],
                border: '2px solid #12111a',
                marginLeft: i === 0 ? 0 : -8,
                display: 'flex', alignItems: 'center', justifyContent: 'center',
                fontSize: 11, fontWeight: 700, color: '#fff',
              }}>{String.fromCharCode(65 + i)}</div>
            ))}
            {(qr?.checkedInCount ?? 0) === 0 && (
              <div style={{
                width: 28, height: 28, borderRadius: '50%',
                background: 'rgba(255,255,255,0.1)',
                border: '2px dashed rgba(255,255,255,0.2)',
              }} />
            )}
          </div>
          <div>
            <div style={{ color: '#fff', fontWeight: 700, fontSize: 15 }}>
              {qr?.checkedInCount ?? 0} checked in
            </div>
            <div style={{ color: 'rgba(255,255,255,0.35)', fontSize: 10, fontWeight: 600 }}>
              of {qr?.totalParticipants ?? 0} members
            </div>
          </div>
        </div>
        <button onClick={pollStatus} style={{
          width: 32, height: 32, borderRadius: '50%',
          background: 'rgba(252,76,2,0.1)',
          border: '1px solid rgba(252,76,2,0.2)',
          color: '#fc4c02', fontSize: 16, cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>↻</button>
      </div>

      <button onClick={loadQR} style={{
        margin: '0 20px',
        background: 'rgba(255,255,255,0.04)',
        border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 14, color: 'rgba(255,255,255,0.4)',
        fontFamily: "'DM Sans', sans-serif",
        fontSize: 13, fontWeight: 600, padding: 13, cursor: 'pointer',
      }}>
        ⟳ &nbsp; Refresh QR manually
      </button>
    </div>
  );
};
