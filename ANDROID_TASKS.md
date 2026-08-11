# GullyGram Android Project Plan & Task List

## 🟢 Phase 1: Project Setup & Configuration (P0 - High Priority)
**Owner: DevOps / Lead Developer**

- [ ] **[GitHub] Configure Repository & Workflow**
    - Create new repo on GitHub
    - Push local code to `main` (Production) and `dev` (Staging) branches
    - Configure Branch Protection Rules (Require 1 approval for `main`)
    - Document Workflow for team (`feature` -> `dev` -> `main`)
- [ ] **[Backend] Select & Set up Cloud Provider** (Render/Railway/AWS)
    - Decision: Choose provider
    - Task: Create account & project
    - Task: Configure PostgreSQL database with PostGIS
- [ ] **[Backend] Configure Environment Variables**
    - Task: Set PROD_DB_URL, JWT_SECRET, AWS_S3 keys
- [ ] **[Frontend] Install Capacitor Dependencies**
    - `npm install @capacitor/core @capacitor/cli @capacitor/android`
    - `npm install @capacitor/camera @capacitor/geolocation @capacitor/push-notifications @capacitor/share @capacitor/network`
- [ ] **[Frontend] Initialize Android Project**
    - `npx cap init GullyGram com.rupeshsingh.gullygram`
    - `npx cap add android`
- [ ] **[Frontend] Configure Build Settings**
    - Update `capacitor.config.ts` (webDir: 'dist')
    - Update `vite.config.ts` (proxies, build outDir)

## 🟡 Phase 2: Core Native Features (P1 - High Priority)
**Owner: Frontend Developer**

- [ ] **[Frontend] Implement Native Camera**
    - Create `useCamera` hook using `@capacitor/camera`
    - Update `CreatePost.tsx` to use native camera on mobile
    - Fallback to file input on web
- [ ] **[Frontend] Implement Native Geolocation**
    - Update `LocationService` to use `@capacitor/geolocation`
    - Handle permission requests (Android specific)
    - Test accuracy settings
- [ ] **[Frontend] Implement Push Notifications**
    - Set up Firebase Console project
    - Add `google-services.json` to Android project
    - Implement `@capacitor/push-notifications` listeners in App.tsx
- [ ] **[Frontend] Implement Native Sharing**
    - Add share button to Post component
    - Use `@capacitor/share` for system share sheet

## 🔵 Phase 3: Android UI/UX Polish (P1 - Medium Priority)
**Owner: Frontend / UI Designer**

- [ ] **[UI] Responsive Design Check**
    - Verify layout on 360px width (small Android)
    - Verify layout on 412px width (Pixel / standard)
- [ ] **[UI] Touch Optimization**
    - Increase touch targets to min 48px
    - Remove hover states on mobile
    - Add active states for touch feedback
- [ ] **[UI] Safe Area Handling**
    - Add padding for status bar and notch (`env(safe-area-inset-top)`)
    - Configure status bar color in `styles.xml`
- [ ] **[UI] App Icons & Splash Screen**
    - Generate adaptive icons (foreground/background)
    - Configure splash screen duration and background

## 🟣 Phase 4: Production Readiness (P0 - Critical)
**Owner: Full Stack Developer**

- [ ] **[Backend] API Production Endpoint**
    - Verify API is accessible via public HTTPS
    - Configure CORS to allow mobile app origin (capacitor://localhost)
- [ ] **[Frontend] Production Build Config**
    - Create `.env.production` with live API URL
    - Verify no `localhost` references remain
- [ ] **[App] Offline Handling**
    - Implement `@capacitor/network` to detect connection status
    - specific "You are offline" UI banner
    - Cache feed data (React Query persistence)

## 🔴 Phase 5: Google Play Store Submission (P2 - Launch)
**Owner: Project Manager / Lead**

- [ ] **[Admin] Google Play Console Setup**
    - Create Developer Account ($25 fee)
    - Verify identity
- [ ] **[App] Generate Signed Bundle (.aab)**
    - Generate Keystore file
    - Create release build in Android Studio (`Build > Generate Signed Bundle`)
- [ ] **[Marketing] Prepare Store Listing**
    - App Title (30 chars)
    - Short Description (80 chars)
    - Full Description (4000 chars)
    - Screenshots (Phone: 2, Tablet: 1)
    - Feature Graphic (1024x500)
    - App Icon (512x512)
- [ ] **[Compliance] Privacy Policy**
    - Create Privacy Policy URL (hosted page)
    - Requirements: Camera, Location, Data usage declarations
- [ ] **[Release] Submit for Review**
    - Upload AAB to Closed Testing or Production
    - Complete Content Rating questionnaire
    - Target Audience & Content settings

## 🧪 Phase 6: Testing & QA
**Owner: QA / All Devs**

- [ ] **[QA] Functional Testing**
    - Login/Signup flow
    - Post creation with Camera
    - Feed loading & scrolling
    - Location updates
- [ ] **[QA] Edge Case Testing**
    - Airplane mode (Offline behavior)
    - App background/foreground resume
    - Permission denial handling
- [ ] **[QA] Performance**
    - App launch time (<3s)
    - Scroll performance
