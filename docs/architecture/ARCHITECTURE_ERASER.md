# GullyGram — Full System Architecture (Eraser.io)

> **How to use:** Copy the code block below and paste it into [eraser.io](https://app.eraser.io/) → **New Diagram** → choose **"Diagram as Code"** → paste → click **Render**.

---

## Eraser.io Diagram-as-Code

```eraser
// ─────────────────────────────────────────────
// GULLYGRAM – FULL SYSTEM ARCHITECTURE
// Hyperlocal Community Network
// ─────────────────────────────────────────────

// ============================================
//  CLIENT LAYER
// ============================================

Mobile App [icon: smartphone, color: blue] {
  Android APK [icon: android, color: green]
  Capacitor Bridge [icon: layers, color: purple]
}

Web App [icon: monitor, color: blue] {
  React 18 + TypeScript [icon: react, color: cyan]
  Vite Build [icon: zap, color: yellow]
  TailwindCSS [icon: palette, color: teal]
}

// ============================================
//  FRONTEND INTERNALS
// ============================================

Frontend App [icon: layout, color: indigo] {

  Pages [icon: file-text, color: blue] {
    Feed [icon: rss]
    Discover [icon: compass]
    Events [icon: calendar]
    Messages / Chat [icon: message-circle]
    Notifications [icon: bell]
    Profile [icon: user]
    Search [icon: search]
    Settings [icon: settings]
    Circles [icon: users]
    Huddles [icon: map-pin]
    Marketplace [icon: shopping-bag]
    Karma History [icon: star]
    Vibe Check [icon: heart]
  }

  State Management [icon: database, color: orange] {
    Zustand Stores [icon: box] {
      authStore [icon: lock]
      locationStore [icon: map]
      messageStore [icon: mail]
      themeStore [icon: sun]
      onboardingStore [icon: flag]
      toastStore [icon: bell]
      huddleModalStore [icon: map-pin]
    }
    React Query / TanStack [icon: refresh-cw, color: red]
  }

  API Services [icon: cloud, color: green] {
    authService [icon: key]
    feedService [icon: rss]
    postService [icon: edit]
    commentService [icon: message-square]
    likeService [icon: thumbs-up]
    profileService [icon: user]
    relationshipService [icon: link]
    circleService [icon: users]
    huddleService [icon: map-pin]
    eventService [icon: calendar]
    messageService [icon: mail]
    notificationService [icon: bell]
    karmaService [icon: star]
    searchService [icon: search]
    imageService [icon: image]
    geocodingService [icon: globe]
    interestService [icon: tag]
  }

  Shared Components [icon: package, color: purple] {
    BottomNav [icon: menu]
    PostCard [icon: square]
    CommentsList [icon: list]
    ImageUpload [icon: upload]
    LikeButton [icon: heart]
    LocationSettings [icon: map]
    WebSocketListener [icon: radio]
    NotificationListener [icon: bell]
    PushNotificationListener [icon: smartphone]
    Toast [icon: info]
  }
}

// ============================================
//  HOSTING & CDN
// ============================================

Vercel [icon: vercel, color: black] {
  Frontend Hosting [icon: globe]
  Edge Network CDN [icon: cloud]
  Automatic SSL [icon: shield]
}

// ============================================
//  API GATEWAY / BACKEND
// ============================================

Spring Boot API [icon: server, color: green] {

  Security Layer [icon: shield, color: red] {
    Spring Security [icon: lock]
    JWT Auth Filter [icon: key]
    JWT Utility [icon: code]
    SecurityConfig [icon: settings]
    CORS Config [icon: globe]
  }

  REST Controllers [icon: git-branch, color: blue] {
    AuthController [icon: log-in]
    PostController [icon: edit]
    FeedController [icon: rss]
    ProfileController [icon: user]
    RelationshipController [icon: link]
    CircleController [icon: users]
    HuddleController [icon: map-pin]
    EventController [icon: calendar]
    ChatController [icon: message-circle]
    MessageController [icon: mail]
    NotificationController [icon: bell]
    KarmaController [icon: star]
    MediaController [icon: image]
    SearchController [icon: search]
    InterestController [icon: tag]
    PeopleController [icon: users]
    GrowthController [icon: trending-up]
    VibeCheckController [icon: heart]
    FcmController [icon: smartphone]
    SeedController [icon: database]
    HealthController [icon: activity]
  }

  WebSocket Layer [icon: radio, color: purple] {
    STOMP over WebSocket [icon: zap]
    JwtChannelInterceptor [icon: shield]
    WebSocketConfig [icon: settings]
  }

  Service Layer [icon: cpu, color: orange] {
    AuthService [icon: log-in]
    PostService [icon: edit]
    FeedService [icon: rss]
    CommentService [icon: message-square]
    LikeService [icon: thumbs-up]
    ProfileService [icon: user]
    RelationshipService [icon: link]
    CircleService [icon: users]
    HuddleService [icon: map-pin]
    EventService [icon: calendar]
    MessageService [icon: mail]
    NotificationService [icon: bell]
    PushNotificationService [icon: smartphone]
    KarmaService [icon: star]
    ReputationService [icon: award]
    SearchService [icon: search]
    InterestService [icon: tag]
    LocationService [icon: map]
    PeopleSuggestionService [icon: user-plus]
    AuthorViewService [icon: eye]
    VibeCheckService [icon: heart]
    MagicContentService [icon: wand]
    SeedContentService [icon: database]
    MarketplaceService [icon: shopping-bag]
    StorageService [icon: hard-drive]
  }

  Data Access Layer [icon: layers, color: teal] {
    UserRepository [icon: user]
    UserProfileRepository [icon: user]
    PostRepository [icon: edit]
    PostLikeRepository [icon: thumbs-up]
    CommentRepository [icon: message-square]
    RelationshipRepository [icon: link]
    CircleRepository [icon: users]
    CircleMemberRepository [icon: user-check]
    HuddleRepository [icon: map-pin]
    HuddleParticipantRepository [icon: user-plus]
    MessageRepository [icon: mail]
    ConversationRepository [icon: message-circle]
    NotificationRepository [icon: bell]
    KarmaTransactionRepository [icon: star]
    InterestRepository [icon: tag]
    InterestAliasRepository [icon: hash]
    FcmTokenRepository [icon: smartphone]
    OtpVerificationRepository [icon: key]
    AreaVoteRepository [icon: check-circle]
    VibeCheckRepository [icon: heart]
  }

  Entity / Domain Model [icon: box, color: yellow] {
    User [icon: user]
    UserProfile [icon: user]
    Post [icon: edit]
    PostLike [icon: thumbs-up]
    Comment [icon: message-square]
    Relationship [icon: link]
    Circle [icon: users]
    CircleMember [icon: user-check]
    Huddle [icon: map-pin]
    HuddleParticipant [icon: user-plus]
    Message [icon: mail]
    Conversation [icon: message-circle]
    Notification [icon: bell]
    KarmaTransaction [icon: star]
    Interest [icon: tag]
    InterestAlias [icon: hash]
    FcmToken [icon: smartphone]
    OtpVerification [icon: key]
    AreaVote [icon: check-circle]
    VibeCheck [icon: heart]
  }
}

// ============================================
//  CLOUD HOSTING – BACKEND
// ============================================

Render Cloud [icon: cloud, color: purple] {
  Docker Container [icon: box, color: blue]
  Health Check /api/health [icon: activity, color: green]
  Auto Deploy [icon: git-merge]
}

// ============================================
//  DATABASE LAYER
// ============================================

PostgreSQL 15 [icon: postgresql, color: blue] {
  PostGIS Extension [icon: map, color: green]
  Spatial Queries [icon: crosshair]
  Geohash Indexing [icon: hash]
  Flyway Migrations [icon: arrow-up-circle]
}

Neon Serverless DB [icon: cloud, color: green] {
  Production Database [icon: database]
  Auto-scaling [icon: maximize]
  Connection Pooling [icon: layers]
}

// ============================================
//  EXTERNAL SERVICES
// ============================================

Cloudinary [icon: cloud, color: orange] {
  Image Upload [icon: upload]
  CDN Delivery [icon: globe]
  Transformations [icon: crop]
}

Firebase [icon: firebase, color: yellow] {
  FCM Push Notifications [icon: bell]
  Cloud Messaging [icon: send]
}

GitHub [icon: github, color: black] {
  Source Repository [icon: git-branch]
  CI/CD Actions [icon: play-circle]
  Branch Protection [icon: shield]
}

Google Play Store [icon: smartphone, color: green] {
  Closed Testing Track [icon: lock]
  App Distribution [icon: download]
}

// ============================================
//  LOCAL DEV TOOLS
// ============================================

Local Development [icon: terminal, color: gray] {
  Docker Compose [icon: box]
  PostGIS Container [icon: database]
  Maven Wrapper [icon: package]
  Cypress E2E Tests [icon: check-square]
  H2 In-Memory DB [icon: database]
  Postman Collections [icon: send]
}

// ============================================
//  CONNECTIONS
// ============================================

// Client → Frontend
Mobile App --> Capacitor Bridge
Capacitor Bridge --> Frontend App
Web App --> Frontend App

// Frontend Internals
Pages --> State Management
Pages --> API Services
Pages --> Shared Components
API Services --> React Query / TanStack

// Frontend → Hosting
Frontend App --> Vercel

// Frontend → Backend (REST + WS)
API Services --> Spring Boot API: REST API (HTTPS)
WebSocketListener --> WebSocket Layer: STOMP/WS

// Backend Internals
REST Controllers --> Service Layer
WebSocket Layer --> Service Layer
Service Layer --> Data Access Layer
Data Access Layer --> Entity / Domain Model
Security Layer --> REST Controllers
Security Layer --> WebSocket Layer

// Backend → Hosting
Spring Boot API --> Render Cloud
Render Cloud --> Docker Container

// Backend → Database
Data Access Layer --> PostgreSQL 15
PostgreSQL 15 --> Neon Serverless DB: Production

// Backend → External Services
Service Layer --> Cloudinary: Media Storage
Service Layer --> Firebase: Push Notifications

// CI/CD
GitHub --> Render Cloud: Auto Deploy Backend
GitHub --> Vercel: Auto Deploy Frontend

// Distribution
Render Cloud --> Health Check /api/health
Frontend App --> Google Play Store: APK via Capacitor

// Local Dev
Local Development --> Docker Compose
Docker Compose --> PostGIS Container
Local Development --> Maven Wrapper
Local Development --> Cypress E2E Tests
```

---

## Quick Reference: Layer Summary

| Layer | Technology | Purpose |
|:------|:-----------|:--------|
| **Mobile Client** | Capacitor + Android | Hybrid native Android app |
| **Web Client** | React 18, TypeScript, Vite, TailwindCSS | SPA with 26 pages |
| **State Mgmt** | Zustand + React Query | Client-side stores & server cache |
| **Frontend Hosting** | Vercel | CDN, SSL, Edge deployment |
| **API Server** | Spring Boot 3.2 (Java 21) | 21 REST controllers + WebSocket |
| **Security** | Spring Security + JWT | Authentication & authorization |
| **ORM** | Spring Data JPA + Flyway | 20 repositories, 21 entities |
| **Database** | PostgreSQL 15 + PostGIS | Spatial/geolocation queries |
| **Prod DB** | Neon Serverless | Managed PostgreSQL |
| **Media** | Cloudinary | Image upload & CDN |
| **Push** | Firebase FCM | Mobile push notifications |
| **Backend Hosting** | Render (Docker) | Containerized deployment |
| **CI/CD** | GitHub Actions | Automated build & test |
| **Testing** | JUnit + Cypress + Postman | Unit, E2E, API tests |
| **Distribution** | Google Play Store | Android app distribution |
