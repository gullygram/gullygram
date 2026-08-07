# Admin Access & Credentials

## Test/Development Admin Credentials

### Option 1: Use the Bot Account (Easiest for Testing)

**Account Created by Seed Service:**
```
Email:    community@gullygram.com
Password: Start123!
Phone:    +919999999999
Alias:    GullyGuide
```

**To create this account:**
```bash
# Call the seed endpoint (no auth required)
curl -X POST http://localhost:8080/api/admin/seed/koramangala

# This creates the bot user with the credentials above
```

Then promote this user to ADMIN role (see below).

---

### Option 2: Create Admin User via Database

**Step 1: Create user in database**

```bash
psql -U $(whoami) -d gullygram << 'EOF'
-- Create an admin user directly
INSERT INTO "user" (id, email, password_hash, phone, status, created_at, updated_at)
VALUES (
  '12345678-1234-1234-1234-123456789abc',
  'admin@gullygram.com',
  '$2a$10$xyz...', -- bcrypt hash of "Admin@123"
  '+919876543210',
  'ACTIVE',
  NOW(),
  NOW()
)
ON CONFLICT (email) DO NOTHING;

-- Grant ADMIN role (if role_list column exists)
UPDATE "user" SET role = 'ADMIN' WHERE email = 'admin@gullygram.com';

-- OR create role association (depends on your User entity structure)
EOF
```

**Then use:**
```
Email:    admin@gullygram.com
Password: Admin@123
```

---

## How Admin Role Works

The system has **three user roles:**
- `USER` — Regular community member
- `COACH` — Can mark attendance, manage classes
- `ADMIN` — Can manage societies, sports, members, coaches, and attendance

### Admin Endpoints Require `@PreAuthorize("hasRole('ADMIN')")`

```
/api/admin/societies/**
/api/admin/coaches/**
/api/admin/seed/**
```

### Security Configuration

From `SecurityConfig.java`:
```java
.requestMatchers("/api/admin/**").hasRole("ADMIN")
.requestMatchers("/api/coach/**").hasAnyRole("COACH", "ADMIN")
```

---

## Production Admin Setup

**⚠️ For production (Render/Vercel):**

1. **DO NOT commit hardcoded admin credentials**
2. **Create first admin via:**
   - Direct database access to production DB (via Render dashboard)
   - OR create via signup + manually update role to ADMIN
   - OR create a one-time secure setup endpoint

3. **Store sensitive creds in:**
   - Render environment variables
   - GitHub Secrets (for CI/CD admin tasks)
   - NOT in code or `.env.local`

---

## Testing Admin Endpoints Locally

### 1. Get JWT Token

Gullygram uses **JWT** for API auth. You need:
```bash
# Option A: Firebase Phone Auth (frontend)
# Login on http://localhost:3000 with verified phone

# Option B: Direct JWT creation (for testing)
# Add a test endpoint or create manually via Auth service
```

### 2. Call Admin Endpoint with Token

```bash
curl -X POST http://localhost:8080/api/admin/societies/SOCIETY_ID/sports/SPORT_ID/classes \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Swimming Class",
    "dayOfWeek": "MONDAY",
    "startTime": "10:00:00",
    "endTime": "11:00:00",
    "maxStudents": 20
  }'
```

### 3. If 403 Forbidden

→ Your JWT token doesn't have `ADMIN` role. Update user role in database:
```bash
psql -U $(whoami) -d gullygram << 'EOF'
UPDATE "user" SET role = 'ADMIN' WHERE email = 'your-email@gmail.com';
EOF
```

---

## User Entity Role Column

From `User.java`:
```java
public enum UserRole {
    USER,   // Regular member
    COACH,  // Can mark attendance
    ADMIN   // Can manage system
}

@Column(name = "role", nullable = false)
private UserRole role = UserRole.USER;  // Default: USER
```

---

## How to Promote User to Admin

### Via Database (Quickest)

```bash
psql -U $(whoami) -d gullygram << 'EOF'
UPDATE "user" SET role = 'ADMIN' WHERE email = 'someone@gmail.com';
EOF
```

### Via Java (if adding an endpoint)

```java
@PostMapping("/promote-admin")
public void promoteToAdmin(@RequestParam String email) {
    User user = userRepository.findByEmail(email).orElseThrow();
    user.setRole(User.UserRole.ADMIN);
    userRepository.save(user);
}
```

---

## Troubleshooting

### "403 Forbidden" on `/api/admin/**`

1. Check JWT token is valid: `curl -H "Authorization: Bearer TOKEN" http://localhost:8080/api/health`
2. Check user role: `psql -d gullygram -c "SELECT email, role FROM \"user\" WHERE email='your@email.com';"`
3. Refresh token if expired

### Bot Account Not Created

```bash
# Manually create bot user
curl -X POST http://localhost:8080/api/admin/seed/koramangala
# or
curl -X POST "http://localhost:8080/api/admin/seed/custom?lat=12.97&lon=77.64"
```

### Can't Connect to Local DB

```bash
brew services start postgresql@15
createdb gullygram
psql gullygram -c "SELECT 1;"  # should return 1
```

---

## Summary

| Scenario | Credentials |
|----------|-------------|
| **Local testing (quick)** | Use seed endpoint → `community@gullygram.com` / `Start123!` |
| **Local testing (custom)** | Create user → promote via DB → `UPDATE user SET role='ADMIN'` |
| **Production** | Create via signup → promote via secure DB access only |

**Never hardcode credentials in code.** Use environment variables + secure DB access.
