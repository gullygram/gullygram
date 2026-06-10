import React, { useEffect, useRef, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { checkinService, CheckInResponse } from '../../services/checkinService';

const isNative = Capacitor.isNativePlatform();
const isAndroid = Capacitor.getPlatform() === 'android';

interface Props {
  huddleId: string;
  huddleTitle: string;
  circleName: string;
  locationName: string;
  onSuccess: (result: CheckInResponse) => void;
  onClose: () => void;
}

export const HuddleScanScreen: React.FC<Props> = ({
  huddleId, huddleTitle, circleName, locationName, onSuccess, onClose,
}) => {
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');
  const [webToken, setWebToken] = useState('');
  const [cameraActive, setCameraActive] = useState(false);
  const [detected, setDetected] = useState(false); // flashes green when QR found, before API returns

  const videoRef = useRef<HTMLVideoElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number | null>(null);
  const submittedRef = useRef(false);

  // Stop camera and scanning loop
  const stopCamera = () => {
    if (rafRef.current) { cancelAnimationFrame(rafRef.current); rafRef.current = null; }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach(t => t.stop());
      streamRef.current = null;
    }
    if (videoRef.current) videoRef.current.srcObject = null;
    setCameraActive(false);
    setScanning(false);
  };

  useEffect(() => {
    return () => {
      if (isAndroid) {
        import('@capacitor-mlkit/barcode-scanning').then(({ BarcodeScanner }) => {
          BarcodeScanner.stopScan().catch(() => {});
        });
      }
      stopCamera();
    };
  // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const submitToken = async (token: string) => {
    if (submittedRef.current) return;
    submittedRef.current = true;
    setDetected(true);
    stopCamera();
    console.log('[QR Scan] Token detected:', token.substring(0, 8) + '...');
    try {
      console.log('[QR Scan] Calling checkIn API with huddleId:', huddleId);
      const result = await checkinService.checkIn(huddleId, token);
      console.log('[QR Scan] Success:', result);
      onSuccess(result);
    } catch (e: any) {
      submittedRef.current = false;
      setDetected(false);
      const msg = e?.response?.data?.message ?? e?.message ?? e?.toString?.() ?? 'Check-in failed';
      console.error('[QR Scan] Error:', msg, e);
      setError(msg);
    }
  };

  const startScanLoop = async () => {
    const video = videoRef.current;
    const canvas = canvasRef.current;
    if (!video || !canvas) return;

    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    // Import once before the loop — don't await inside rAF callback
    const { default: jsQR } = await import('jsqr');

    const tick = () => {
      if (submittedRef.current) return;
      if (video.readyState === video.HAVE_ENOUGH_DATA) {
        // Scale down to 400px wide — faster decode, still accurate
        const scale = Math.min(1, 400 / video.videoWidth);
        canvas.width = Math.round(video.videoWidth * scale);
        canvas.height = Math.round(video.videoHeight * scale);
        ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
        const imageData = ctx.getImageData(0, 0, canvas.width, canvas.height);

        const code = jsQR(imageData.data, imageData.width, imageData.height, {
          inversionAttempts: 'attemptBoth',
        });

        if (code && code.data) {
          submitToken(code.data.trim());
          return;
        }
      }
      rafRef.current = requestAnimationFrame(tick);
    };

    rafRef.current = requestAnimationFrame(tick);
  };

  const startWebCamera = async () => {
    setError('');
    setScanning(true);

    if (!window.isSecureContext) {
      setError('Camera requires HTTPS. Use the paste-token fallback below.');
      setScanning(false);
      return;
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      setError('Your browser does not support camera access. Use the paste-token fallback.');
      setScanning(false);
      return;
    }

    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: 'environment' },
        audio: false,
      });
      streamRef.current = stream;

      const video = videoRef.current!;
      video.srcObject = stream;
      video.setAttribute('playsinline', 'true');
      await video.play();

      setCameraActive(true);
      startScanLoop();
    } catch (e: any) {
      setScanning(false);
      const name = e?.name ?? '';
      let msg = e?.message ?? 'Could not start camera.';
      if (name === 'NotAllowedError') msg = 'Camera permission denied. Allow it in browser settings or use the paste-token fallback.';
      else if (name === 'NotFoundError') msg = 'No camera found on this device.';
      else if (name === 'NotReadableError') msg = 'Camera is busy or blocked by another app.';
      setError(msg);
    }
  };

  const startScan = async () => {
    setError('');
    if (!isAndroid) {
      if (webToken.trim()) {
        setScanning(true);
        await submitToken(webToken.trim());
        setScanning(false);
        return;
      }
      await startWebCamera();
      return;
    }

    try {
      const { BarcodeScanner } = await import('@capacitor-mlkit/barcode-scanning');
      const { camera } = await BarcodeScanner.checkPermissions();
      if (camera !== 'granted') {
        const { camera: granted } = await BarcodeScanner.requestPermissions();
        if (granted !== 'granted') {
          setError('Camera permission is required to scan the QR code.');
          return;
        }
      }
      setScanning(true);
      const { barcodes } = await BarcodeScanner.scan();
      setScanning(false);
      if (!barcodes.length || !barcodes[0].rawValue) {
        setError('No QR code detected. Try again.');
        return;
      }
      await submitToken(barcodes[0].rawValue);
    } catch (e: any) {
      setScanning(false);
      const msg = e?.response?.data?.message ?? e?.message ?? 'Something went wrong';
      setError(msg);
    }
  };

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
        <button onClick={() => { stopCamera(); onClose(); }} style={{
          width: 36, height: 36, borderRadius: '50%',
          background: 'rgba(255,255,255,0.08)', border: 'none',
          color: '#fff', fontSize: 18, cursor: 'pointer',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
        }}>←</button>
        <span style={{ color: '#fff', fontWeight: 700, fontSize: 16 }}>Scan to Check In</span>
        <div style={{ width: 36 }} />
      </div>

      {/* Scanner viewport */}
      <div style={{
        margin: '12px 20px 20px',
        borderRadius: 20,
        height: 260, position: 'relative',
        background: '#000',
        overflow: 'hidden',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
      }}>
        {/* Native <video> element — always in DOM, hidden until camera starts */}
        <video
          ref={videoRef}
          muted
          playsInline
          style={{
            position: 'absolute', inset: 0,
            width: '100%', height: '100%',
            objectFit: 'cover',
            display: cameraActive ? 'block' : 'none',
          }}
        />
        {/* Off-screen canvas for frame decode — never shown */}
        <canvas ref={canvasRef} style={{ display: 'none' }} />

        {/* Scan frame corners */}
        {(['tl','tr','bl','br'] as const).map(pos => (
          <div key={pos} style={{
            position: 'absolute', zIndex: 2,
            width: 28, height: 28,
            top: pos.startsWith('t') ? 40 : undefined,
            bottom: pos.startsWith('b') ? 40 : undefined,
            left: pos.endsWith('l') ? 'calc(50% - 70px)' : undefined,
            right: pos.endsWith('r') ? 'calc(50% - 70px)' : undefined,
            borderColor: '#fc4c02',
            borderStyle: 'solid',
            borderWidth: pos === 'tl' ? '3px 0 0 3px' : pos === 'tr' ? '3px 3px 0 0' : pos === 'bl' ? '0 0 3px 3px' : '0 3px 3px 0',
            borderRadius: pos === 'tl' ? '4px 0 0 0' : pos === 'tr' ? '0 4px 0 0' : pos === 'bl' ? '0 0 0 4px' : '0 0 4px 0',
            pointerEvents: 'none',
          }} />
        ))}

        {/* Scan line animation */}
        {scanning && cameraActive && (
          <div style={{
            position: 'absolute', zIndex: 2,
            left: 'calc(50% - 70px)', right: 'calc(50% - 70px)',
            height: 2,
            background: 'linear-gradient(90deg, transparent, #fc4c02, transparent)',
            animation: 'scanMove 2s ease-in-out infinite',
            pointerEvents: 'none',
          }} />
        )}

        {detected && (
          <div style={{
            position: 'absolute', inset: 0, zIndex: 3,
            background: 'rgba(39,174,96,0.25)',
            display: 'flex', alignItems: 'center', justifyContent: 'center',
            flexDirection: 'column', gap: 8,
          }}>
            <div style={{ fontSize: 40 }}>✅</div>
            <div style={{ color: '#27ae60', fontWeight: 800, fontSize: 16 }}>QR Detected!</div>
            <div style={{ color: 'rgba(255,255,255,0.6)', fontSize: 12 }}>Checking you in...</div>
          </div>
        )}

        {!cameraActive && !detected && (
          <div style={{
            color: 'rgba(255,255,255,0.4)',
            fontSize: 13, fontWeight: 600, textAlign: 'center',
            padding: '0 40px', zIndex: 1,
          }}>
            {scanning ? '🔍 Starting camera...' : 'Tap the button below to open camera'}
          </div>
        )}

        <div style={{
          position: 'absolute', bottom: 14, left: 0, right: 0, zIndex: 2,
          textAlign: 'center',
          color: 'rgba(255,255,255,0.35)', fontSize: 11, fontWeight: 600,
          pointerEvents: 'none',
        }}>
          Point at the owner's QR code
        </div>
      </div>

      {/* Huddle info */}
      <div style={{
        margin: '0 20px 16px',
        background: 'rgba(255,255,255,0.04)',
        border: '1px solid rgba(255,255,255,0.08)',
        borderRadius: 16, padding: 16,
        display: 'flex', alignItems: 'center', gap: 14,
      }}>
        <div style={{
          width: 44, height: 44, borderRadius: 12,
          background: 'linear-gradient(135deg, #e85d00, #fc4c02)',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          fontSize: 20, flexShrink: 0,
        }}>🏃</div>
        <div>
          <div style={{ color: '#fff', fontWeight: 700, fontSize: 14 }}>{huddleTitle}</div>
          <div style={{ color: 'rgba(255,255,255,0.35)', fontSize: 11, marginTop: 2 }}>
            {circleName} · {locationName}
          </div>
        </div>
      </div>

      {/* Web fallback: manual token input */}
      {!isNative && (
        <div style={{ margin: '0 20px 12px' }}>
          <input
            value={webToken}
            onChange={e => setWebToken(e.target.value)}
            placeholder="Or paste the QR token here"
            style={{
              width: '100%', padding: '14px 16px', boxSizing: 'border-box',
              borderRadius: 14, border: '1px solid rgba(255,255,255,0.12)',
              background: 'rgba(255,255,255,0.06)',
              color: '#fff', fontFamily: "'DM Sans', sans-serif",
              fontSize: 13, fontWeight: 500, outline: 'none',
            }}
          />
          <div style={{ color: 'rgba(255,255,255,0.25)', fontSize: 11, marginTop: 6, textAlign: 'center' }}>
            Camera not working? Paste the token above as a fallback
          </div>
        </div>
      )}

      {error && (
        <div style={{
          position: 'fixed', top: 0, left: 0, right: 0, bottom: 0, zIndex: 2000,
          background: 'rgba(0,0,0,0.8)', backdropFilter: 'blur(4px)',
          display: 'flex', alignItems: 'center', justifyContent: 'center',
          padding: '20px',
        }}>
          <div style={{
            background: 'linear-gradient(135deg, rgba(239,68,68,0.15), rgba(239,68,68,0.05))',
            border: '2px solid #ef4444',
            borderRadius: 20, padding: '40px 30px',
            textAlign: 'center', maxWidth: '90%',
          }}>
            <div style={{ fontSize: 48, marginBottom: 16 }}>⚠️</div>
            <div style={{
              color: '#ef4444', fontSize: 18, fontWeight: 700, marginBottom: 12,
            }}>Check-in Failed</div>
            <div style={{
              color: 'rgba(255,255,255,0.7)', fontSize: 14, lineHeight: 1.5, marginBottom: 24,
            }}>
              {error}
            </div>
            <button onClick={() => { setError(''); setDetected(false); }} style={{
              background: '#ef4444', border: 'none', borderRadius: 10,
              color: '#fff', padding: '12px 24px', fontSize: 14, fontWeight: 600,
              cursor: 'pointer',
            }}>
              Try Again
            </button>
          </div>
        </div>
      )}

      <button onClick={startScan} disabled={scanning} style={{
        margin: '0 20px',
        background: scanning
          ? 'rgba(252,76,2,0.4)'
          : 'linear-gradient(135deg, #e85d00, #fc4c02)',
        border: 'none', borderRadius: 16,
        color: '#fff', fontFamily: "'DM Sans', sans-serif",
        fontSize: 15, fontWeight: 700, padding: 17, cursor: scanning ? 'not-allowed' : 'pointer',
        boxShadow: '0 8px 28px rgba(252,76,2,0.35)',
        display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 8,
      }}>
        📷 &nbsp;{detected
          ? 'Checking in...'
          : scanning
            ? (cameraActive ? 'Point at QR code...' : 'Starting...')
            : webToken.trim() ? 'Check In with Token' : 'Open Camera to Scan'}
      </button>

      <style>{`
        @keyframes scanMove {
          0% { top: 40px; }
          50% { top: calc(100% - 44px); }
          100% { top: 40px; }
        }
      `}</style>
    </div>
  );
};
