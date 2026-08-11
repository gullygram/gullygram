import { initializeApp, getApps } from 'firebase/app';
import {
    getAuth,
    RecaptchaVerifier,
    signInWithPhoneNumber,
    ConfirmationResult,
    GoogleAuthProvider,
    signInWithPopup,
} from 'firebase/auth';

const firebaseConfig = {
    apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
    authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
    projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
    appId: import.meta.env.VITE_FIREBASE_APP_ID,
};

// Initialise only once (Vite HMR can re-run this module)
const app = getApps().length === 0 ? initializeApp(firebaseConfig) : getApps()[0];
export const firebaseAuth = getAuth(app);

let recaptchaVerifier: RecaptchaVerifier | null = null;

/**
 * Call once before triggering phone auth.
 * Renders an invisible reCAPTCHA into the given container element id.
 */
export function setupRecaptcha(containerId: string): RecaptchaVerifier {
    if (recaptchaVerifier) {
        recaptchaVerifier.clear();
    }
    recaptchaVerifier = new RecaptchaVerifier(firebaseAuth, containerId, {
        size: 'invisible',
    });
    return recaptchaVerifier;
}

/**
 * Sends an SMS OTP to the given phone number via Firebase.
 * Returns a ConfirmationResult that you call .confirm(otp) on.
 */
export async function sendPhoneOtp(
    phoneNumber: string,
    containerId = 'recaptcha-container'
): Promise<ConfirmationResult> {
    const verifier = setupRecaptcha(containerId);
    return signInWithPhoneNumber(firebaseAuth, phoneNumber, verifier);
}

/**
 * Confirms the OTP entered by the user.
 * Returns the Firebase ID token to send to the GullyGram backend.
 */
export async function confirmPhoneOtp(
    confirmationResult: ConfirmationResult,
    otp: string
): Promise<string> {
    const credential = await confirmationResult.confirm(otp);
    const idToken = await credential.user.getIdToken();
    return idToken;
}

/**
 * Opens the Google sign-in popup and returns the Firebase ID token to send to
 * the GullyGram backend. The popup is triggered by a user tap, so it works in
 * desktop and mobile browsers (iOS Safari, Android Chrome).
 */
export async function signInWithGoogle(): Promise<string> {
    const provider = new GoogleAuthProvider();
    const credential = await signInWithPopup(firebaseAuth, provider);
    return credential.user.getIdToken();
}
