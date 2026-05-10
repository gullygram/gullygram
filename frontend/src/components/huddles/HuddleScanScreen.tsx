import React, { useEffect, useRef, useState } from 'react';
import { Capacitor } from '@capacitor/core';
import { checkinService, CheckInResponse } from '../../services/checkinService';

// Native scanner — only imported on native platforms to avoid web crash
const isNative = Capacitor.isNativePlatform();
const WEB_SCANNER_ELEMENT_ID = 'web-qr-scanner-region';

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
  const [webCameraOn, setWebCameraOn] = useState(false);
  const webScannerRef = useRef<any>(null);
  const submittedRef = useRef(false);

  // Cleanup any active scanner on unmount
  useEffect(() => {
    return () => {
      if (isNative) {
        import('@capacitor-mlkit/barcode-scanning').then(({ BarcodeScanner }) => {
          BarcodeScanner.stopScan().catch(() => {});
        });
      }
      if (webScannerRef.current) {
        webScannerRef.current.stop().catch(() => {});
        webScannerRef.current = null;
      }
    };
  }, []);

  const submitToken = async (token: string) => {
    if (submittedRef.current) return;
    submittedRef.current = true;
    try {
      const result = await checkinService.checkIn(huddleId, token);
      onSuccess(result);
    } catch (e: any) {
      submittedRef.current = false;
      const msg = e?.response?.data?.message ?? e?.message ?? 'Check-in failed';
      setError(msg);
    }
  };

  // Effect: when webCameraOn flips to true, the element is mounted — start the scanner
  useEffect(() => {
    if (!webCameraOn) return;
    let cancelled = false;

    (async () => {
      try {
        // Pre-flight: getUserMedia is unavailable on insecure (non-HTTPS) origins
        if (!window.isSecureContext) {
          throw new Error('Camera requires HTTPS. Open this app over https:// (or use the paste-token fallback below).');
        }
        if (!navigator.mediaDevices?.getUserMedia) {
          throw new Error('Your browser does not support camera access. Use the paste-token fallback.');
        }

        const { Html5Qrcode } = await import('html5-qrcode');
        if (cancelled) return;

        const scanner = new Html5Qrcode(WEB_SCANNER_ELEMENT_ID, /* verbose */ false);
        webScannerRef.current = scanner;

        await scanner.start(
          { facingMode: 'environment' },
          { fps: 10, qrbox: { width: 220, height: 220 } },
          async (decodedText: string) => {
            if (submittedRef.current) return;
            try { await scanner.stop(); } catch { /* noop */ }
            webScannerRef.current = null;
            setScanning(false);
            setWebCameraOn(false);
            await submitToken(decodedText.trim());
          },
          () => { /* per-frame decode failures — ignore */ },
        );
      } catch (e: any) {
        if (cancelled) return;
        const name = e?.name ?? '';
        let msg = e?.message ?? 'Could not start camera.';
        if (name === 'NotAllowedError') msg = 'Camera permission denied. Allow it in your browser settings or use the paste-token fallback.';
        else if (name === 'NotFoundError') msg = 'No camera found on this device.';
        else if (name === 'NotReadableError') msg = 'Camera is busy or blocked by another app.';
        setError(msg);
        setScanning(false);
        setWebCameraOn(false);
      }
    })();

    return () => { cancelled = true; };
  }, [webCameraOn]);

  const startWebCamera = () => {
    setError('');
    setScanning(true);
    setWebCameraOn(true); // triggers useEffect above; element is in DOM by then
  };

  const startScan = async () => {
    setError('');
    try {
      if (!isNative) {
        // If user already started camera and it failed/cancelled, allow manual entry
        if (webToken.trim()) {
          setScanning(true);
          await submitToken(webToken.trim());
          setScanning(false);
          return;
        }
        // Otherwise start the web camera
        await startWebCamera();
        return;
      }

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
        <button onClick={onClose} style={{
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
        borderRadius: 20, overflow: 'hidden',
        height: 260, position: 'relative',
        background: '#000',
        display: 'flex', alignItems: 'center', justifyContent: 'center',
      }}>
        {/* Live web camera mounts here. Always rendered — html5-qrcode needs
            a visible, sized container. We just hide the video visually when
            the camera isn't running. */}
        <div
          id={WEB_SCANNER_ELEMENT_ID}
          style={{
            position: 'absolute', inset: 0,
            visibility: webCameraOn ? 'visible' : 'hidden',
            background: '#000',
          }}
        />

        {/* Scan frame corners */}
        {['tl','tr','bl','br'].map(pos => (
          <div key={pos} style={{
            position: 'absolute',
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
        {scanning && (
          <div style={{
            position: 'absolute',
            left: 'calc(50% - 70px)', right: 'calc(50% - 70px)',
            height: 2,
            background: 'linear-gradient(90deg, transparent, #fc4c02, transparent)',
            animation: 'scanMove 2s ease-in-out infinite',
            pointerEvents: 'none',
          }} />
        )}

        {!webCameraOn && (
          <div style={{
            color: 'rgba(255,255,255,0.4)',
            fontSize: 13, fontWeight: 600, textAlign: 'center',
            padding: '0 40px',
          }}>
            {scanning ? '🔍 Scanning...' : 'Tap the button below to open camera'}
          </div>
        )}

        <div style={{
          position: 'absolute', bottom: 14, left: 0, right: 0,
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

      {/* Web fallback: manual token input (in case camera is denied) */}
      {!isNative && (
        <div style={{ margin: '0 20px 12px' }}>
          <input
            value={webToken}
            onChange={e => setWebToken(e.target.value)}
            placeholder="Or paste the QR token here"
            style={{
              width: '100%', padding: '14px 16px',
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
          margin: '0 20px 12px',
          background: 'rgba(239,68,68,0.1)',
          border: '1px solid rgba(239,68,68,0.25)',
          borderRadius: 12, padding: '12px 16px',
          color: '#ef4444', fontSize: 13, fontWeight: 600, textAlign: 'center',
        }}>{error}</div>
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
        📷 &nbsp; {scanning
          ? (webCameraOn ? 'Point at QR code...' : 'Checking in...')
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
