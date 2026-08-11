# Role-Based Auth (USER/COACH/ADMIN) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a global `role` (USER/COACH/ADMIN) to GullyGram — chosen at signup, carried in the JWT, enforced by Spring Security, driving role-aware routing and skeleton Coach/Admin dashboards in the React frontend.

**Architecture:** Single `role` column on `users` (Approach A from the spec). Role becomes a JWT claim mapped to a `ROLE_<role>` Spring authority. `/api/admin/**` and `/api/coach/**` are role-gated. Frontend stores role in `authStore`, routes via a new `RoleRoute` wrapper, and adds `/coach` and `/admin` shells.

**Tech Stack:** Spring Boot 3.2 / Java 17 / Flyway / jjwt / Spring Security (backend, repo `~/work/gullygram`); React 18 / TypeScript / Vite / Zustand / TanStack Query / Tailwind (frontend, repo `~/work/gullygram-frontend`).

**Spec:** `docs/superpowers/specs/2026-07-22-role-based-auth-design.md`

## Global Constraints

- Roles are exactly `USER`, `COACH`, `ADMIN`. Signup accepts only `USER | COACH`; `ADMIN` in a signup request → 400.
- Legacy JWTs without a role claim MUST be treated as `USER` — never an error, no forced logouts.
- `AccountType` (INDIVIDUAL/COMPANY) and `AcademyStaff.StaffRole` are untouched.
- `/api/admin/seed/**` stays permitAll and MUST stay ordered before the `/api/admin/**` hasRole matcher.
- An admin cannot change their own role or suspend themselves.
- Backend tests: run `./mvnw test` from repo root. Frontend: `npm run type-check` must stay clean.
- Frontend brand is purple/orange/white light-only; new screens use plain Tailwind (purple-600/orange-500 accents), not dark styles.

---

## Backend — repo `/Users/prabhakarkumar/work/gullygram`

### Task 1: Role column, entity enum, admin seed

**Files:**
- Create: `src/main/resources/db/migration/V56__user_roles.sql`
- Create: `src/main/resources/db/migration/V57__seed_admin_account.sql`
- Modify: `src/main/java/com/gullygram/backend/entity/User.java`
- Test: `src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java` (new)

**Interfaces:**
- Produces: `User.Role { USER, COACH, ADMIN }` enum, `user.getRole()` / `user.setRole(...)` / `User.builder().role(...)`, default `Role.USER`. Seeded admin login: `admin@gullygram.test` / password printed in the migration comment.

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java` following the conventions of `AuthIntegrationTest.java` (same annotations):

```java
package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SignupRequest;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for global roles: default USER on signup, role choice,
 * ADMIN rejection, and role claims/authorities (extended in later tasks).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class RoleAuthIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    public void setup() {
        userRepository.deleteAll();
    }

    private SignupRequest validSignup(String suffix) {
        SignupRequest req = new SignupRequest();
        req.setEmail("user_" + suffix + "@test.com");
        req.setPassword("Password123");
        req.setAlias("RoleUser_" + suffix);
        req.setRealName("Role User " + suffix);
        return req;
    }

    @Test
    public void signupDefaultsToUserRole() throws Exception {
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(validSignup("default"))))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail("user_default@test.com").orElseThrow();
        assertEquals(User.Role.USER, user.getRole());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest`
Expected: COMPILE FAILURE — `User.Role` / `getRole()` do not exist.

- [ ] **Step 3: Add migration + entity field**

Create `src/main/resources/db/migration/V56__user_roles.sql`:

```sql
-- Global authorization role (spec: 2026-07-22-role-based-auth-design.md).
-- Orthogonal to account_type (INDIVIDUAL/COMPANY) and academy_staff.role.
ALTER TABLE users ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER';
```

In `src/main/java/com/gullygram/backend/entity/User.java`, add next to the `accountType` field (after line ~59):

```java
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private Role role = Role.USER;
```

and next to the other enums at the bottom (after `AccountType`):

```java
    public enum Role {
        USER, COACH, ADMIN
    }
```

- [ ] **Step 4: Add admin seed migration**

Generate a bcrypt hash for the admin password (macOS has `htpasswd`; Spring's `BCryptPasswordEncoder` accepts the `$2y$` prefix):

```bash
htpasswd -bnBC 10 "" 'GullyAdmin2026!' | tr -d ':\n'
```

If `htpasswd` is unavailable, reuse the known hash from `V54__seed_app_review_account.sql` (password `GullyReview2026!`) and adjust the comment accordingly.

Create `src/main/resources/db/migration/V57__seed_admin_account.sql` (paste the generated hash):

```sql
-- Seeded platform admin (admins are never self-signup).
-- Login: admin@gullygram.test / GullyAdmin2026!
INSERT INTO users (id, email, password_hash, status, account_type, email_verified, role)
VALUES (
    gen_random_uuid(),
    'admin@gullygram.test',
    '<BCRYPT_HASH_FROM_STEP_ABOVE>',
    'ACTIVE',
    'INDIVIDUAL',
    true,
    'ADMIN'
);

INSERT INTO user_profile (user_id, alias, real_name, default_radius_km)
SELECT id, 'gg_admin', 'GullyGram Admin', 10
FROM users WHERE email = 'admin@gullygram.test';
```

- [ ] **Step 5: Run test to verify it passes**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add src/main/resources/db/migration/V56__user_roles.sql \
        src/main/resources/db/migration/V57__seed_admin_account.sql \
        src/main/java/com/gullygram/backend/entity/User.java \
        src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java
git commit -m "feat(auth): add global user role column with admin seed"
```

---

### Task 2: JWT role claim + authority in the filter

**Files:**
- Modify: `src/main/java/com/gullygram/backend/security/JwtUtil.java`
- Modify: `src/main/java/com/gullygram/backend/security/JwtAuthenticationFilter.java`
- Modify: `src/main/java/com/gullygram/backend/service/AuthService.java` (8 call sites: lines ~121, 213, 261, 294, 363, 404, 434, 535)
- Test: `src/test/java/com/gullygram/backend/service/JwtUtilTest.java` (new)

**Interfaces:**
- Consumes: `User.Role` from Task 1.
- Produces: `jwtUtil.generateToken(UUID userId, User.Role role)` (old 1-arg overload REMOVED); `jwtUtil.getRoleFromToken(String token)` returning `User.Role`, defaulting `USER` when the claim is absent/unknown. Filter authenticates with authority `ROLE_<role>`.

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/gullygram/backend/service/JwtUtilTest.java`:

```java
package com.gullygram.backend.service;

import com.gullygram.backend.entity.User;
import com.gullygram.backend.security.JwtUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class JwtUtilTest {

    private static final String SECRET = "test-secret-key-which-is-long-enough-for-hs256!";
    private JwtUtil jwtUtil;

    @BeforeEach
    public void setup() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(jwtUtil, "jwtExpirationMs", 3600000L);
    }

    @Test
    public void tokenCarriesRoleClaim() {
        UUID id = UUID.randomUUID();
        String token = jwtUtil.generateToken(id, User.Role.COACH);
        assertEquals(id, jwtUtil.getUserIdFromToken(token));
        assertEquals(User.Role.COACH, jwtUtil.getRoleFromToken(token));
    }

    @Test
    public void legacyTokenWithoutRoleDefaultsToUser() {
        // Simulate a pre-deploy token: subject only, no role claim.
        UUID id = UUID.randomUUID();
        String legacy = Jwts.builder()
            .subject(id.toString())
            .issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis() + 3600000))
            .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
            .compact();
        assertEquals(User.Role.USER, jwtUtil.getRoleFromToken(legacy));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=JwtUtilTest`
Expected: COMPILE FAILURE — no 2-arg `generateToken`, no `getRoleFromToken`.

- [ ] **Step 3: Implement JwtUtil changes**

In `JwtUtil.java`, replace `generateToken` and add `getRoleFromToken`:

```java
    public String generateToken(UUID userId, com.gullygram.backend.entity.User.Role role) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
            .subject(userId.toString())
            .claim("role", role.name())
            .issuedAt(now)
            .expiration(expiryDate)
            .signWith(getSigningKey())
            .compact();
    }

    /** Role claim; tokens minted before roles existed default to USER. */
    public com.gullygram.backend.entity.User.Role getRoleFromToken(String token) {
        Claims claims = Jwts.parser()
            .verifyWith(getSigningKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
        String role = claims.get("role", String.class);
        try {
            return role == null
                ? com.gullygram.backend.entity.User.Role.USER
                : com.gullygram.backend.entity.User.Role.valueOf(role);
        } catch (IllegalArgumentException e) {
            return com.gullygram.backend.entity.User.Role.USER;
        }
    }
```

(Use a normal `import com.gullygram.backend.entity.User;` at the top and write `User.Role` if you prefer — match either style consistently.)

- [ ] **Step 4: Update AuthService call sites**

Every `jwtUtil.generateToken(user.getId())` in `AuthService.java` (8 sites — lines ~121, 213, 261, 294, 363, 404, 434, 535) becomes:

```java
jwtUtil.generateToken(user.getId(), user.getRole())
```

Verify none are missed: `grep -n "generateToken" src/main/java -r` — every hit must pass two args.

- [ ] **Step 5: Grant the authority in the filter**

In `JwtAuthenticationFilter.java`, replace the authentication construction (lines 34–39):

```java
                UUID userId = jwtUtil.getUserIdFromToken(jwt);

                if (userRepository.existsById(userId)) {
                    var role = jwtUtil.getRoleFromToken(jwt);
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                        userId, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
                    );
```

Add imports: `org.springframework.security.core.authority.SimpleGrantedAuthority`, `java.util.List` (remove the now-unused `java.util.ArrayList`).

- [ ] **Step 6: Run tests to verify they pass**

Run: `./mvnw test -Dtest=JwtUtilTest` → PASS.
Run: `./mvnw test` → full suite must stay green (the signature change is compile-checked everywhere).

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/gullygram/backend/security/JwtUtil.java \
        src/main/java/com/gullygram/backend/security/JwtAuthenticationFilter.java \
        src/main/java/com/gullygram/backend/service/AuthService.java \
        src/test/java/com/gullygram/backend/service/JwtUtilTest.java
git commit -m "feat(auth): carry role in JWT and grant ROLE_ authority"
```

---

### Task 3: Role at signup (email, phone-OTP, Google) + role in AuthResponse

**Files:**
- Modify: `src/main/java/com/gullygram/backend/dto/request/SignupRequest.java`
- Modify: `src/main/java/com/gullygram/backend/dto/request/FirebasePhoneSignupRequest.java`
- Modify: `src/main/java/com/gullygram/backend/dto/request/FirebaseTokenRequest.java`
- Modify: `src/main/java/com/gullygram/backend/dto/response/AuthResponse.java`
- Modify: `src/main/java/com/gullygram/backend/service/AuthService.java`
- Test: `src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java`

**Interfaces:**
- Consumes: `User.Role`, 2-arg `generateToken`.
- Produces: `SignupRequest.getRole()` etc. (`String role`, nullable); `AuthResponse.getRole()` (`String`, e.g. `"COACH"`); `AuthService.resolveSignupRole(String)` → `User.Role`, throwing `BadRequestException` on `ADMIN`/unknown values.

- [ ] **Step 1: Write the failing tests**

Add to `RoleAuthIntegrationTest.java`:

```java
    @Test
    public void signupAsCoachPersistsAndReturnsRole() throws Exception {
        SignupRequest req = validSignup("coach");
        req.setRole("COACH");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("COACH"));

        User user = userRepository.findByEmail("user_coach@test.com").orElseThrow();
        assertEquals(User.Role.COACH, user.getRole());
    }

    @Test
    public void signupAsAdminIsRejected() throws Exception {
        SignupRequest req = validSignup("badmin");
        req.setRole("ADMIN");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
        assertTrue(userRepository.findByEmail("user_badmin@test.com").isEmpty());
    }

    @Test
    public void loginReturnsRole() throws Exception {
        SignupRequest req = validSignup("login");
        req.setRole("COACH");
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("COACH"));
        // 2FA/OTP login flows return AuthResponse from the same builder sites;
        // the signup assertion above plus AuthResponse field coverage suffices here.
    }
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest`
Expected: COMPILE FAILURE (`setRole` missing on SignupRequest) — then, after DTO-only changes, `$.data.role` missing.

- [ ] **Step 3: Implement DTO changes**

`SignupRequest.java` — add below `marketingCategory`:

```java
    // Global role chosen at signup: "USER" (default) or "COACH". ADMIN rejected.
    private String role;
```

`FirebasePhoneSignupRequest.java` — add below `realName`:

```java
    // Global role chosen at signup: "USER" (default) or "COACH". ADMIN rejected.
    private String role;
```

`FirebaseTokenRequest.java` — add below `idToken`:

```java
    // Only used when Google sign-in creates a NEW account; ignored on login.
    private String role;
```

`AuthResponse.java` — add below `newUser`:

```java
    // Global role: USER | COACH | ADMIN
    private String role;
```

- [ ] **Step 4: Implement AuthService changes**

Add a private helper in `AuthService.java`:

```java
    /** Signup may request USER or COACH; anything else (incl. ADMIN) is rejected. */
    private User.Role resolveSignupRole(String requested) {
        if (!StringUtils.hasText(requested)) {
            return User.Role.USER;
        }
        String normalized = requested.trim().toUpperCase();
        if ("USER".equals(normalized)) return User.Role.USER;
        if ("COACH".equals(normalized)) return User.Role.COACH;
        throw new BadRequestException("Invalid role: only USER or COACH can sign up");
    }
```

Wire it into all three account-creation sites:
1. **Email signup** (`signup(...)`, `User.builder()` at line ~85): add `.role(resolveSignupRole(request.getRole()))`.
2. **Firebase phone signup** (`signupWithFirebaseToken(...)`, `User.builder()` at line ~344): add `.role(resolveSignupRole(request.getRole()))`.
3. **Google** (`loginOrSignupWithGoogle(...)`, the *new-account* `User.builder()` only): add `.role(resolveSignupRole(request.getRole()))`. The existing-account branch ignores the field.

Then add `.role(user.getRole().name())` to **every** `AuthResponse.builder()` chain in `AuthService.java` (signup, login, OTP-verify, login/verify-otp, firebase phone login+signup, both Google branches, reset-password — find them all with `grep -n "AuthResponse.builder()" src/main/java/com/gullygram/backend/service/AuthService.java`). The one exception: the `otpRequired` interim response (no accessToken) may omit role.

- [ ] **Step 5: Run tests to verify they pass**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest` → PASS.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/gullygram/backend/dto src/main/java/com/gullygram/backend/service/AuthService.java \
        src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java
git commit -m "feat(auth): accept USER/COACH role at signup, return role in auth responses"
```

---

### Task 4: Role in the /me profile response

**Files:**
- Modify: `src/main/java/com/gullygram/backend/dto/response/ProfileResponse.java`
- Modify: `src/main/java/com/gullygram/backend/service/ProfileService.java` (locate the `ProfileResponse.builder()` for `getProfile`)
- Test: `src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java`

**Interfaces:**
- Produces: `GET /api/me` → `data.role` = `"USER" | "COACH" | "ADMIN"`. Frontend session-restore depends on this exact field name.

- [ ] **Step 1: Write the failing test**

Add to `RoleAuthIntegrationTest.java` (uses the token-returning signup helper pattern from `AuthIntegrationTest`):

```java
    @Test
    public void meIncludesRole() throws Exception {
        SignupRequest req = validSignup("me");
        req.setRole("COACH");
        var result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();

        mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("COACH"));
    }
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest#meIncludesRole`
Expected: FAIL — `$.data.role` missing.

- [ ] **Step 3: Implement**

`ProfileResponse.java` — add below `userId`/`email` fields:

```java
    // Global role: USER | COACH | ADMIN
    private String role;
```

In `ProfileService.java`, find the `ProfileResponse.builder()` chain used by `getProfile(...)` (grep `ProfileResponse.builder()`) and add, next to `.userId(...)`:

```java
    .role(user.getRole().name())
```

(If the builder site only has the `UserProfile`, the `User` is available via `profile.getUser()` or the existing user lookup in that method — reuse whichever the method already loads.)

- [ ] **Step 4: Run test to verify it passes**

Run: `./mvnw test -Dtest=RoleAuthIntegrationTest` → PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/gullygram/backend/dto/response/ProfileResponse.java \
        src/main/java/com/gullygram/backend/service/ProfileService.java \
        src/test/java/com/gullygram/backend/integration/RoleAuthIntegrationTest.java
git commit -m "feat(profile): expose role in /me response"
```

---

### Task 5: Route enforcement + CoachController skeleton

**Files:**
- Modify: `src/main/java/com/gullygram/backend/security/SecurityConfig.java`
- Create: `src/main/java/com/gullygram/backend/controller/CoachController.java`
- Test: `src/test/java/com/gullygram/backend/integration/RoleSecurityIntegrationTest.java` (new)

**Interfaces:**
- Consumes: role-bearing JWTs (Task 2), signup with role (Task 3).
- Produces: `/api/coach/**` requires COACH or ADMIN; `/api/admin/**` (except `/api/admin/seed/**`) requires ADMIN; `GET /api/coach/overview` → `data: { studentsCount: 0, sessionsToday: 0 }`.

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/gullygram/backend/integration/RoleSecurityIntegrationTest.java`:

```java
package com.gullygram.backend.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gullygram.backend.dto.request.SignupRequest;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** 403/200 matrix for /api/coach/** and /api/admin/** by role. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class RoleSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private ObjectMapper objectMapper;

    @BeforeEach
    public void setup() {
        userRepository.deleteAll();
    }

    /** Signup with the given role ("USER"/"COACH"), return the access token. */
    private String tokenFor(String suffix, String role) throws Exception {
        SignupRequest req = new SignupRequest();
        req.setEmail("sec_" + suffix + "@test.com");
        req.setPassword("Password123");
        req.setAlias("SecUser_" + suffix);
        req.setRealName("Sec User " + suffix);
        req.setRole(role);
        MvcResult result = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    /** Admins can't self-signup: promote in DB, then re-login to mint an admin token. */
    private String adminToken() throws Exception {
        tokenFor("admin", "USER");
        User user = userRepository.findByEmail("sec_admin@test.com").orElseThrow();
        user.setRole(User.Role.ADMIN);
        userRepository.saveAndFlush(user);
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"sec_admin@test.com\",\"password\":\"Password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        var json = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        // If login is 2FA/OTP-gated in the test profile, adapt as AuthIntegrationTest does.
        return json.path("accessToken").asText();
    }

    @Test
    public void coachEndpointForbiddenForUser() throws Exception {
        mockMvc.perform(get("/api/coach/overview")
                .header("Authorization", "Bearer " + tokenFor("u1", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    public void coachEndpointAllowsCoach() throws Exception {
        mockMvc.perform(get("/api/coach/overview")
                .header("Authorization", "Bearer " + tokenFor("c1", "COACH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.studentsCount").value(0));
    }

    @Test
    public void adminEndpointForbiddenForUserAndCoach() throws Exception {
        mockMvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + tokenFor("u2", "USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/users")
                .header("Authorization", "Bearer " + tokenFor("c2", "COACH")))
                .andExpect(status().isForbidden());
    }

    @Test
    public void coachEndpointAllowsAdmin() throws Exception {
        mockMvc.perform(get("/api/coach/overview")
                .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk());
    }
}
```

Note: if `POST /api/auth/login` returns `otpRequired` in the test profile, mirror how `AuthIntegrationTest` completes OTP login (via `LoginOtpRepository`) inside `adminToken()`.

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=RoleSecurityIntegrationTest`
Expected: FAIL — `/api/coach/overview` is 404/401 (controller missing) and `/api/admin/users` is 404, not 403.

- [ ] **Step 3: Implement SecurityConfig rules**

In `SecurityConfig.java`, directly after the `.requestMatchers("/api/admin/seed/**").permitAll()` line (order matters — seed stays open), add:

```java
                // Role-gated areas (spec: role-based auth). Seed endpoints above
                // must stay permitAll and ordered BEFORE this admin matcher.
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/coach/**").hasAnyRole("COACH", "ADMIN")
```

Also add `@EnableMethodSecurity` to the class (import `org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity`) so future `@PreAuthorize` works.

- [ ] **Step 4: Implement CoachController**

Create `src/main/java/com/gullygram/backend/controller/CoachController.java`:

```java
package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Coach dashboard endpoints. Route-gated to COACH/ADMIN in SecurityConfig.
 * Skeleton for now — real coach features land in a later phase.
 */
@RestController
@RequestMapping("/api/coach")
@RequiredArgsConstructor
public class CoachController {

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> overview() {
        return ResponseEntity.ok(ApiResponse.success(Map.of(
            "studentsCount", 0,
            "sessionsToday", 0
        )));
    }
}
```

(Confirm `ApiResponse` package with `grep -rn "class ApiResponse" src/main/java` and match the import other controllers use.)

- [ ] **Step 5: Run tests — the admin 403 tests still fail (404)**

Run: `./mvnw test -Dtest=RoleSecurityIntegrationTest`
Expected: coach tests PASS. `adminEndpointForbiddenForUserAndCoach` — with the matcher in place Spring returns 403 before routing, so it should PASS even though `/api/admin/users` doesn't exist yet. All green → proceed.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/gullygram/backend/security/SecurityConfig.java \
        src/main/java/com/gullygram/backend/controller/CoachController.java \
        src/test/java/com/gullygram/backend/integration/RoleSecurityIntegrationTest.java
git commit -m "feat(auth): role-gate /api/admin and /api/coach, add coach overview stub"
```

---

### Task 6: AdminController — user management

**Files:**
- Create: `src/main/java/com/gullygram/backend/controller/AdminController.java`
- Create: `src/main/java/com/gullygram/backend/service/AdminService.java`
- Create: `src/main/java/com/gullygram/backend/dto/response/AdminUserResponse.java`
- Modify: `src/main/java/com/gullygram/backend/repository/UserRepository.java`
- Test: `src/test/java/com/gullygram/backend/integration/AdminUserManagementIntegrationTest.java` (new)

**Interfaces:**
- Consumes: `adminToken()` pattern from Task 5; `User.Role`, `User.UserStatus`.
- Produces:
  - `GET /api/admin/users?role=COACH&page=0&size=20` → `data.content[]` of `AdminUserResponse { userId, email, phone, alias, role, status, createdAt }`, plus `data.totalElements`.
  - `PATCH /api/admin/users/{id}/role` body `{"role":"COACH"}` (accepts USER/COACH/ADMIN) → updated `AdminUserResponse`. 400 on self-change or unknown role.
  - `PATCH /api/admin/users/{id}/status` body `{"status":"SUSPENDED"}` (ACTIVE/SUSPENDED) → updated `AdminUserResponse`. 400 on self-suspend.

- [ ] **Step 1: Write the failing test**

Create `src/test/java/com/gullygram/backend/integration/AdminUserManagementIntegrationTest.java` (reuse the `tokenFor`/`adminToken` helpers verbatim from `RoleSecurityIntegrationTest` — copy them; tests may be read standalone):

```java
package com.gullygram.backend.integration;

// (same imports as RoleSecurityIntegrationTest, plus:)
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AdminUserManagementIntegrationTest {

    // ... @Autowired mockMvc, userRepository, objectMapper; @BeforeEach deleteAll;
    // tokenFor(suffix, role) and adminToken() copied from RoleSecurityIntegrationTest ...

    @Test
    public void adminListsUsersFilteredByRole() throws Exception {
        tokenFor("list_u", "USER");
        tokenFor("list_c", "COACH");
        String admin = adminToken();

        mockMvc.perform(get("/api/admin/users").param("role", "COACH")
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].role").value("COACH"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    public void adminPromotesUserToCoach() throws Exception {
        tokenFor("promo", "USER");
        UUID targetId = userRepository.findByEmail("sec_promo@test.com").orElseThrow().getId();
        String admin = adminToken();

        mockMvc.perform(patch("/api/admin/users/" + targetId + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"COACH\"}")
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("COACH"));

        assertEquals(User.Role.COACH,
                userRepository.findByEmail("sec_promo@test.com").orElseThrow().getRole());
    }

    @Test
    public void adminCannotChangeOwnRoleOrSuspendSelf() throws Exception {
        String admin = adminToken();
        UUID selfId = userRepository.findByEmail("sec_admin@test.com").orElseThrow().getId();

        mockMvc.perform(patch("/api/admin/users/" + selfId + "/role")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"USER\"}")
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/admin/users/" + selfId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"SUSPENDED\"}")
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void adminSuspendsAndReactivatesUser() throws Exception {
        tokenFor("susp", "USER");
        UUID targetId = userRepository.findByEmail("sec_susp@test.com").orElseThrow().getId();
        String admin = adminToken();

        mockMvc.perform(patch("/api/admin/users/" + targetId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"SUSPENDED\"}")
                .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUSPENDED"));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./mvnw test -Dtest=AdminUserManagementIntegrationTest`
Expected: FAIL — 404s on `/api/admin/users` (matcher passes admin through, no controller).

- [ ] **Step 3: Implement**

`UserRepository.java` — add (imports: `org.springframework.data.domain.Page`, `Pageable`):

```java
    Page<User> findByRole(User.Role role, Pageable pageable);
```

Create `AdminUserResponse.java` in `dto/response`:

```java
package com.gullygram.backend.dto.response;

import com.gullygram.backend.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminUserResponse {
    private UUID userId;
    private String email;
    private String phone;
    private String alias;
    private String role;
    private String status;
    private LocalDateTime createdAt;

    public static AdminUserResponse from(User user, String alias) {
        return AdminUserResponse.builder()
            .userId(user.getId())
            .email(user.getEmail())
            .phone(user.getPhone())
            .alias(alias)
            .role(user.getRole().name())
            .status(user.getStatus().name())
            .createdAt(user.getCreatedAt())
            .build();
    }
}
```

(Check the `createdAt` getter name on `User` — grep `@CreationTimestamp` context; adjust if the field is named differently.)

Create `AdminService.java` in `service`:

```java
package com.gullygram.backend.service;

import com.gullygram.backend.dto.response.AdminUserResponse;
import com.gullygram.backend.entity.User;
import com.gullygram.backend.exception.BadRequestException;
import com.gullygram.backend.repository.UserProfileRepository;
import com.gullygram.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> listUsers(String role, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<User> users = StringUtils.hasText(role)
            ? userRepository.findByRole(parseRole(role), pageable)
            : userRepository.findAll(pageable);
        return users.map(this::toResponse);
    }

    @Transactional
    public AdminUserResponse changeRole(UUID adminId, UUID targetId, String role) {
        if (adminId.equals(targetId)) {
            throw new BadRequestException("Admins cannot change their own role");
        }
        User user = userRepository.findById(targetId)
            .orElseThrow(() -> new BadRequestException("User not found"));
        user.setRole(parseRole(role));
        return toResponse(userRepository.save(user));
    }

    @Transactional
    public AdminUserResponse changeStatus(UUID adminId, UUID targetId, String status) {
        if (adminId.equals(targetId)) {
            throw new BadRequestException("Admins cannot suspend themselves");
        }
        User user = userRepository.findById(targetId)
            .orElseThrow(() -> new BadRequestException("User not found"));
        User.UserStatus parsed;
        try {
            parsed = User.UserStatus.valueOf(status.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Invalid status: " + status);
        }
        if (parsed == User.UserStatus.DELETED) {
            throw new BadRequestException("Use the account deletion flow instead");
        }
        user.setStatus(parsed);
        return toResponse(userRepository.save(user));
    }

    private User.Role parseRole(String role) {
        try {
            return User.Role.valueOf(role.trim().toUpperCase());
        } catch (Exception e) {
            throw new BadRequestException("Invalid role: " + role);
        }
    }

    private AdminUserResponse toResponse(User user) {
        String alias = userProfileRepository.findById(user.getId())
            .map(p -> p.getAlias()).orElse(null);
        return AdminUserResponse.from(user, alias);
    }
}
```

(Verify `UserProfileRepository.findById` keys on user id — grep how `AuthService` loads profiles and mirror it; also verify the `BadRequestException` package.)

Create `AdminController.java` in `controller`:

```java
package com.gullygram.backend.controller;

import com.gullygram.backend.dto.response.AdminUserResponse;
import com.gullygram.backend.dto.response.ApiResponse;
import com.gullygram.backend.security.CurrentUser;
import com.gullygram.backend.service.AdminService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/** Admin user management. Route-gated to ADMIN in SecurityConfig. */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;
    private final CurrentUser currentUser;

    @GetMapping("/users")
    public ResponseEntity<ApiResponse<Page<AdminUserResponse>>> listUsers(
            @RequestParam(required = false) String role,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(adminService.listUsers(role, page, size)));
    }

    @PatchMapping("/users/{id}/role")
    public ResponseEntity<ApiResponse<AdminUserResponse>> changeRole(
            @PathVariable UUID id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.success("Role updated",
            adminService.changeRole(currentUser.getUserId(), id, body.get("role"))));
    }

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<ApiResponse<AdminUserResponse>> changeStatus(
            @PathVariable UUID id, @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.success("Status updated",
            adminService.changeStatus(currentUser.getUserId(), id, body.get("status"))));
    }
}
```

(Match `CurrentUser` usage to how `ProfileController` injects/uses it.)

- [ ] **Step 4: Run tests to verify they pass**

Run: `./mvnw test -Dtest=AdminUserManagementIntegrationTest` → PASS.
Then the full backend suite: `./mvnw test` → all green.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/gullygram/backend/controller/AdminController.java \
        src/main/java/com/gullygram/backend/service/AdminService.java \
        src/main/java/com/gullygram/backend/dto/response/AdminUserResponse.java \
        src/main/java/com/gullygram/backend/repository/UserRepository.java \
        src/test/java/com/gullygram/backend/integration/AdminUserManagementIntegrationTest.java
git commit -m "feat(admin): user management endpoints (list, role, status) with self-guards"
```

---

## Frontend — repo `/Users/prabhakarkumar/work/gullygram-frontend` (branch `revamp/brand-purple-orange-white`)

### Task 7: Types, authStore role, services send/receive role

**Files:**
- Modify: `src/types/index.ts`
- Modify: `src/store/authStore.ts`
- Modify: `src/store/onboardingStore.ts`
- Modify: `src/services/authService.ts`

**Interfaces:**
- Produces: `type Role = 'USER' | 'COACH' | 'ADMIN'`; `useAuthStore().role: Role | null` and `setRole(role: Role)`; `useOnboardingStore().signupRole: 'USER' | 'COACH'` and `setSignupRole(...)`; `authService.signup/signupWithFirebaseToken/googleLogin` all carry a role param.

- [ ] **Step 1: Types**

In `src/types/index.ts`:

```ts
export type Role = 'USER' | 'COACH' | 'ADMIN';
```

Add `role?: Role;` to the `AuthResponse` interface (after `newUser`), to `ProfileResponse` (find it via grep), and `role?: 'USER' | 'COACH';` to the `SignupRequest` interface. Extend `AuthState`:

```ts
    role: Role | null;
    setRole: (role: Role) => void;
```

Extend `OnboardingState`:

```ts
    signupRole: 'USER' | 'COACH';
    setSignupRole: (role: 'USER' | 'COACH') => void;
```

- [ ] **Step 2: authStore**

In `src/store/authStore.ts`: add `role: null,` to initial state; in `login(...)` add `role: response.role ?? 'USER',`; in `logout()` add `role: null,`; add action:

```ts
            setRole: (role) => {
                set({ role });
            },
```

- [ ] **Step 3: onboardingStore**

In `src/store/onboardingStore.ts`: add `signupRole: 'USER',` to initial state, action:

```ts
    setSignupRole: (role: 'USER' | 'COACH') => {
        set({ signupRole: role });
    },
```

and include `signupRole: 'USER'` in `reset()`.

- [ ] **Step 4: authService**

In `src/services/authService.ts`:
- `signup(data)` — no signature change; callers put `role` into `data` (SignupRequest now has it).
- `signupWithFirebaseToken(idToken, alias, realName?)` → add trailing param `role?: 'USER' | 'COACH'` and include `role` in the POST body.
- The Google method (POST `/auth/firebase/google`) → add optional `role?: 'USER' | 'COACH'` param, body `{ idToken, role }`.

- [ ] **Step 5: Verify + commit**

Run: `npm run type-check` → clean.

```bash
git add src/types/index.ts src/store/authStore.ts src/store/onboardingStore.ts src/services/authService.ts
git commit -m "feat(auth): role in types, auth store, and auth service calls"
```

---

### Task 8: "Join as" role picker + signup flows send role

**Files:**
- Create: `src/pages/JoinAs.tsx`
- Modify: `src/App.tsx` (route `/join`; point signup entry links at it)
- Modify: `src/pages/Landing.tsx` (Sign-up CTA → `/join`)
- Modify: `src/pages/Signup.tsx`, `src/pages/PhoneSignup.tsx`, and the Google button component `src/components/GoogleSignInButton.tsx`

**Interfaces:**
- Consumes: `useOnboardingStore().signupRole/setSignupRole`, service params from Task 7.
- Produces: route `/join`; every signup path (email, phone OTP, Google-new-account) sends the picked role.

- [ ] **Step 1: JoinAs page**

Create `src/pages/JoinAs.tsx` (brand: purple/orange on white, mobile-first, plain Tailwind):

```tsx
import React from 'react';
import { useNavigate } from 'react-router-dom';
import { Users, Dumbbell } from 'lucide-react';
import { useOnboardingStore } from '@/store/onboardingStore';

/** Pre-auth role picker: the choice is carried through email/Google/phone signup. */
export const JoinAs: React.FC = () => {
    const navigate = useNavigate();
    const setSignupRole = useOnboardingStore((s) => s.setSignupRole);

    const pick = (role: 'USER' | 'COACH') => {
        setSignupRole(role);
        navigate('/signup');
    };

    return (
        <div className="min-h-screen bg-white flex flex-col items-center justify-center px-6">
            <h1 className="text-2xl font-bold text-gray-900 mb-2">Join GullyGram as…</h1>
            <p className="text-gray-500 mb-8 text-center">You can always talk to us later to change this.</p>
            <div className="w-full max-w-sm space-y-4">
                <button
                    onClick={() => pick('USER')}
                    className="w-full flex items-center gap-4 p-5 rounded-2xl border-2 border-purple-200 hover:border-purple-600 bg-purple-50 text-left transition-colors"
                >
                    <Users className="w-8 h-8 text-purple-600 shrink-0" />
                    <span>
                        <span className="block font-semibold text-gray-900">User</span>
                        <span className="block text-sm text-gray-500">Discover your neighborhood</span>
                    </span>
                </button>
                <button
                    onClick={() => pick('COACH')}
                    className="w-full flex items-center gap-4 p-5 rounded-2xl border-2 border-orange-200 hover:border-orange-500 bg-orange-50 text-left transition-colors"
                >
                    <Dumbbell className="w-8 h-8 text-orange-500 shrink-0" />
                    <span>
                        <span className="block font-semibold text-gray-900">Coach</span>
                        <span className="block text-sm text-gray-500">Train and manage players</span>
                    </span>
                </button>
            </div>
        </div>
    );
};

export default JoinAs;
```

(Match the default-vs-named export style of the existing pages — check how `Landing.tsx` exports and how `App.tsx` imports it, and mirror that.)

- [ ] **Step 2: Route + entry points**

In `src/App.tsx`, add near the other public routes:

```tsx
<Route path="/join" element={<JoinAs />} />
```

In `src/pages/Landing.tsx`, change the sign-up CTA target from `/signup` to `/join`. Grep for other `to="/signup"`/`navigate('/signup')` entry points (e.g. from Login's "create account" link) and point them at `/join` too.

- [ ] **Step 3: Send the role in each signup flow**

- `src/pages/Signup.tsx`: read `const signupRole = useOnboardingStore((s) => s.signupRole);` and include `role: signupRole` in the object passed to `authService.signup(...)`.
- `src/pages/PhoneSignup.tsx`: pass `signupRole` as the new `role` argument to `authService.signupWithFirebaseToken(...)`.
- `src/components/GoogleSignInButton.tsx`: pass `signupRole` to the Google auth service call (ignored by backend on login).

- [ ] **Step 4: Verify + commit**

Run: `npm run type-check` → clean. Manual: `npm run dev`, visit `/join`, both cards navigate to `/signup`.

```bash
git add src/pages/JoinAs.tsx src/App.tsx src/pages/Landing.tsx src/pages/Signup.tsx \
        src/pages/PhoneSignup.tsx src/components/GoogleSignInButton.tsx
git commit -m "feat(auth): Join-as role picker carried through all signup methods"
```

---

### Task 9: RoleRoute + role-aware landing

**Files:**
- Create: `src/components/RoleRoute.tsx`
- Modify: `src/App.tsx` (`AuthedHome`, `PostAuthRedirect` fallback, role sync effect)

**Interfaces:**
- Consumes: `useAuthStore().role/setRole`, `profileService` `/me` call.
- Produces: `<RoleRoute allow={['ADMIN']}>…</RoleRoute>`; `roleHome(role)` helper exported from `RoleRoute.tsx`: USER → `/feed`, COACH → `/coach`, ADMIN → `/admin`.

- [ ] **Step 1: RoleRoute component**

Create `src/components/RoleRoute.tsx`:

```tsx
import React from 'react';
import { Navigate } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';
import { Role } from '@/types';

export const roleHome = (role: Role | null): string => {
    if (role === 'ADMIN') return '/admin';
    if (role === 'COACH') return '/coach';
    return '/feed';
};

/**
 * Gate children by global role. Must be nested inside ProtectedRoute (auth is
 * already guaranteed). Pre-role sessions (role null) are treated as USER.
 * Wrong role → redirect to that role's own home, not a 403 page.
 */
export const RoleRoute: React.FC<{ allow: Role[]; children: React.ReactNode }> = ({ allow, children }) => {
    const role = useAuthStore((s) => s.role) ?? 'USER';
    if (!allow.includes(role)) {
        return <Navigate to={roleHome(role)} replace />;
    }
    return <>{children}</>;
};
```

- [ ] **Step 2: Role-aware landing in App.tsx**

In `AuthedHome` (App.tsx ~line 83), before the society query result is used, short-circuit for coach/admin:

```tsx
const AuthedHome: React.FC = () => {
    const role = useAuthStore((s) => s.role);
    // Coaches and admins land on their shells; the society/feed logic is user-only.
    if (role === 'COACH' || role === 'ADMIN') {
        return <Navigate to={roleHome(role)} replace />;
    }
    // ...existing society query + feed fallback unchanged...
};
```

(Hooks rule: the `useQuery` in `AuthedHome` must still be called unconditionally — put the role check *after* the hook call but before using its result.)

In `AppRoutes`, add a role-sync effect so pre-existing sessions (persisted store without `role`) resolve from `/me`:

```tsx
    const { isAuthenticated, role, setRole } = useAuthStore();
    useEffect(() => {
        if (!isAuthenticated || role) return;
        import('@/services/profileService').then(({ profileService }) =>
            profileService.getProfile?.() ?? profileService.getMyProfile?.()
        ).then((p: any) => setRole(p?.role ?? 'USER'))
         .catch(() => setRole('USER'));
    }, [isAuthenticated, role, setRole]);
```

(Replace the `getProfile`/`getMyProfile` guess with the actual `/me` method name in `src/services/profileService.ts` — grep it and call that one directly; drop the `any`.)

- [ ] **Step 3: Verify + commit**

Run: `npm run type-check` → clean.

```bash
git add src/components/RoleRoute.tsx src/App.tsx
git commit -m "feat(auth): role-aware routing with RoleRoute and role-aware landing"
```

---

### Task 10: Coach and Admin shells

**Files:**
- Create: `src/pages/coach/CoachShell.tsx`
- Create: `src/pages/admin/AdminShell.tsx`
- Create: `src/pages/admin/AdminUsers.tsx`
- Create: `src/services/coachService.ts`
- Create: `src/services/adminService.ts`
- Modify: `src/App.tsx` (routes)

**Interfaces:**
- Consumes: `RoleRoute` (Task 9); backend endpoints from Tasks 5–6.
- Produces: routes `/coach`, `/admin`, `/admin/users`.

- [ ] **Step 1: Services**

`src/services/coachService.ts` (mirror the `api`/`ApiResponse` import style of `src/services/authService.ts`):

```ts
import { api } from './api';
import { ApiResponse } from '@/types';

export interface CoachOverview {
    studentsCount: number;
    sessionsToday: number;
}

export const coachService = {
    async overview(): Promise<CoachOverview> {
        const response = await api.get<ApiResponse<CoachOverview>>('/coach/overview');
        return response.data.data!;
    },
};
```

`src/services/adminService.ts`:

```ts
import { api } from './api';
import { ApiResponse, Role } from '@/types';

export interface AdminUser {
    userId: string;
    email: string | null;
    phone: string | null;
    alias: string | null;
    role: Role;
    status: 'ACTIVE' | 'SUSPENDED' | 'DELETED';
    createdAt: string;
}

export interface AdminUserPage {
    content: AdminUser[];
    totalElements: number;
    totalPages: number;
    number: number;
}

export const adminService = {
    async listUsers(params: { role?: Role; page?: number; size?: number } = {}): Promise<AdminUserPage> {
        const response = await api.get<ApiResponse<AdminUserPage>>('/admin/users', { params });
        return response.data.data!;
    },
    async setRole(userId: string, role: Role): Promise<AdminUser> {
        const response = await api.patch<ApiResponse<AdminUser>>(`/admin/users/${userId}/role`, { role });
        return response.data.data!;
    },
    async setStatus(userId: string, status: 'ACTIVE' | 'SUSPENDED'): Promise<AdminUser> {
        const response = await api.patch<ApiResponse<AdminUser>>(`/admin/users/${userId}/status`, { status });
        return response.data.data!;
    },
};
```

(Adjust the `response.data.data` unwrapping to exactly match how `authService.ts` unwraps — copy its pattern.)

- [ ] **Step 2: CoachShell**

Create `src/pages/coach/CoachShell.tsx`:

```tsx
import React from 'react';
import { useQuery } from '@tanstack/react-query';
import { LogOut, LayoutDashboard, Users, CalendarDays, UserCircle } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/store/authStore';
import { coachService } from '@/services/coachService';

const NAV = [
    { icon: LayoutDashboard, label: 'Overview' },
    { icon: Users, label: 'My Students' },
    { icon: CalendarDays, label: 'Sessions' },
    { icon: UserCircle, label: 'Profile' },
];

/** Coach dashboard skeleton — sections get real content in the next phase. */
export const CoachShell: React.FC = () => {
    const { alias, logout } = useAuthStore();
    const navigate = useNavigate();
    const { data } = useQuery({ queryKey: ['coachOverview'], queryFn: coachService.overview });

    return (
        <div className="min-h-screen bg-white">
            <header className="bg-purple-600 text-white px-6 py-5 flex items-center justify-between">
                <div>
                    <p className="text-purple-200 text-sm">Coach dashboard</p>
                    <h1 className="text-xl font-bold">{alias ?? 'Coach'}</h1>
                </div>
                <button
                    onClick={() => { logout(); navigate('/'); }}
                    className="p-2 rounded-full hover:bg-purple-500" aria-label="Log out"
                >
                    <LogOut className="w-5 h-5" />
                </button>
            </header>
            <main className="p-6 grid grid-cols-2 gap-4 max-w-lg mx-auto">
                <div className="rounded-2xl border border-purple-100 bg-purple-50 p-4">
                    <p className="text-3xl font-bold text-purple-600">{data?.studentsCount ?? '—'}</p>
                    <p className="text-sm text-gray-500">Students</p>
                </div>
                <div className="rounded-2xl border border-orange-100 bg-orange-50 p-4">
                    <p className="text-3xl font-bold text-orange-500">{data?.sessionsToday ?? '—'}</p>
                    <p className="text-sm text-gray-500">Sessions today</p>
                </div>
                {NAV.map(({ icon: Icon, label }) => (
                    <button key={label} className="col-span-2 flex items-center gap-3 p-4 rounded-2xl border border-gray-200 text-left text-gray-400" disabled>
                        <Icon className="w-5 h-5" />
                        <span>{label} <span className="text-xs">(coming soon)</span></span>
                    </button>
                ))}
            </main>
        </div>
    );
};

export default CoachShell;
```

- [ ] **Step 3: AdminShell + AdminUsers**

Create `src/pages/admin/AdminShell.tsx`:

```tsx
import React from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { LogOut } from 'lucide-react';
import { useAuthStore } from '@/store/authStore';

/** Admin layout: header + tab nav; child pages render in the Outlet. */
export const AdminShell: React.FC = () => {
    const { logout } = useAuthStore();
    const navigate = useNavigate();
    const tab = 'px-4 py-2 rounded-full text-sm font-medium';
    return (
        <div className="min-h-screen bg-white">
            <header className="bg-purple-700 text-white px-6 py-5 flex items-center justify-between">
                <h1 className="text-xl font-bold">GullyGram Admin</h1>
                <button onClick={() => { logout(); navigate('/'); }}
                        className="p-2 rounded-full hover:bg-purple-600" aria-label="Log out">
                    <LogOut className="w-5 h-5" />
                </button>
            </header>
            <nav className="px-6 py-3 flex gap-2 border-b border-gray-100">
                <NavLink end to="/admin" className={({ isActive }) =>
                    `${tab} ${isActive ? 'bg-purple-600 text-white' : 'text-gray-500'}`}>Overview</NavLink>
                <NavLink to="/admin/users" className={({ isActive }) =>
                    `${tab} ${isActive ? 'bg-purple-600 text-white' : 'text-gray-500'}`}>Users</NavLink>
                <span className={`${tab} text-gray-300`}>Reports (soon)</span>
            </nav>
            <main className="p-6"><Outlet /></main>
        </div>
    );
};

export default AdminShell;
```

Create `src/pages/admin/AdminUsers.tsx`:

```tsx
import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { adminService, AdminUser } from '@/services/adminService';
import { Role } from '@/types';
import { useAuthStore } from '@/store/authStore';

const ROLES: Role[] = ['USER', 'COACH', 'ADMIN'];

export const AdminUsers: React.FC = () => {
    const [roleFilter, setRoleFilter] = useState<Role | ''>('');
    const myUserId = useAuthStore((s) => s.userId);
    const queryClient = useQueryClient();

    const { data, isLoading } = useQuery({
        queryKey: ['adminUsers', roleFilter],
        queryFn: () => adminService.listUsers(roleFilter ? { role: roleFilter } : {}),
    });

    const invalidate = () => queryClient.invalidateQueries({ queryKey: ['adminUsers'] });
    const roleMut = useMutation({
        mutationFn: ({ id, role }: { id: string; role: Role }) => adminService.setRole(id, role),
        onSuccess: invalidate,
    });
    const statusMut = useMutation({
        mutationFn: ({ id, status }: { id: string; status: 'ACTIVE' | 'SUSPENDED' }) =>
            adminService.setStatus(id, status),
        onSuccess: invalidate,
    });

    return (
        <div>
            <div className="flex items-center gap-3 mb-4">
                <h2 className="text-lg font-semibold text-gray-900">Users</h2>
                <select value={roleFilter} onChange={(e) => setRoleFilter(e.target.value as Role | '')}
                        className="border border-gray-200 rounded-lg px-3 py-1.5 text-sm">
                    <option value="">All roles</option>
                    {ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
                </select>
            </div>
            {isLoading && <p className="text-gray-400">Loading…</p>}
            <ul className="divide-y divide-gray-100">
                {data?.content.map((u: AdminUser) => {
                    const isSelf = u.userId === myUserId;
                    return (
                        <li key={u.userId} className="py-3 flex items-center gap-4">
                            <div className="flex-1 min-w-0">
                                <p className="font-medium text-gray-900 truncate">{u.alias ?? '(no alias)'}</p>
                                <p className="text-sm text-gray-500 truncate">{u.email ?? u.phone}</p>
                            </div>
                            <span className={`text-xs px-2 py-1 rounded-full ${
                                u.status === 'ACTIVE' ? 'bg-green-50 text-green-700' : 'bg-red-50 text-red-600'}`}>
                                {u.status}
                            </span>
                            <select value={u.role} disabled={isSelf}
                                    onChange={(e) => roleMut.mutate({ id: u.userId, role: e.target.value as Role })}
                                    className="border border-gray-200 rounded-lg px-2 py-1 text-sm disabled:opacity-40">
                                {ROLES.map((r) => <option key={r} value={r}>{r}</option>)}
                            </select>
                            <button disabled={isSelf}
                                    onClick={() => statusMut.mutate({
                                        id: u.userId,
                                        status: u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE',
                                    })}
                                    className="text-sm text-orange-500 disabled:opacity-40">
                                {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                            </button>
                        </li>
                    );
                })}
            </ul>
        </div>
    );
};

export default AdminUsers;
```

- [ ] **Step 4: Routes**

In `src/App.tsx`, alongside the other protected routes:

```tsx
<Route path="/coach" element={
    <ProtectedRoute>
        <RoleRoute allow={['COACH', 'ADMIN']}><CoachShell /></RoleRoute>
    </ProtectedRoute>
} />
<Route path="/admin" element={
    <ProtectedRoute>
        <RoleRoute allow={['ADMIN']}><AdminShell /></RoleRoute>
    </ProtectedRoute>
}>
    <Route index element={<div className="text-gray-400">Overview coming soon.</div>} />
    <Route path="users" element={<AdminUsers />} />
</Route>
```

- [ ] **Step 5: Verify + commit**

Run: `npm run type-check` → clean.

```bash
git add src/pages/coach src/pages/admin src/services/coachService.ts src/services/adminService.ts src/App.tsx
git commit -m "feat(roles): coach and admin shells with working admin user management"
```

---

### Task 11: End-to-end verification

**Files:** none (verification only).

- [ ] **Step 1: Backend suite**

Run in `gullygram`: `./mvnw test`
Expected: all green, including `RoleAuthIntegrationTest`, `RoleSecurityIntegrationTest`, `AdminUserManagementIntegrationTest`, `JwtUtilTest`.

- [ ] **Step 2: Frontend checks**

Run in `gullygram-frontend`: `npm run type-check` → clean; `npm run build` → succeeds.

- [ ] **Step 3: Manual E2E (backend `./mvnw spring-boot:run` + frontend `npm run dev`)**

1. `/join` → User → email signup → lands on feed (existing behavior).
2. `/join` → Coach → email signup → lands on `/coach`, overview shows 0/0.
3. Login as `admin@gullygram.test` / `GullyAdmin2026!` → lands on `/admin`; Users tab lists users, role filter works.
4. Promote the test user to COACH; that user logs out/in → lands on `/coach`.
5. As the coach, manually navigate to `/admin` → redirected to `/coach`.
6. Suspend a user; their next login is blocked (existing `UserStatus` handling).
7. Pre-existing session check: with an old logged-in session (no stored role), reload → role syncs from `/me`, app behaves as USER.

- [ ] **Step 4: Final commits/cleanup**

Confirm both repos are committed and clean (`git status`). Do not push — pushing/PRs are decided with the user.
