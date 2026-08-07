# Test Data Reference Guide

## ✅ Test Data Created Successfully

### Summary
- **2 Societies** (Koramangala Sports Club, Indiranagar Fitness Hub)
- **5 Sports** (Swimming, Badminton, Yoga, CrossFit, Running)
- **3 Coaches** (all with COACH role)
- **5 Students** (all with USER role)
- **5 Classes** (recurring classes with schedules)
- **5 Class Sessions** (scheduled for today + future dates)

---

## 🔐 Login Credentials

### Admin User
```
Email:    community@gullygram.com
Password: password
Role:     ADMIN ✅
```
Manage societies, sports, classes, and all student data.

### Test User (for login testing)
```
Email:    testuser@gullygram.com
Password: password
Role:     USER ✅
Phone:    +919876543210
```
Regular user account for testing attendance viewing features.

### All Coaches (for marking attendance)
```
Email:    coach1@gullygram.com
Email:    coach2@gullygram.com
Email:    coach3@gullygram.com
Email:    coach4@gullygram.com
Password: password (all coaches)
Role:     COACH ✅
```
Coach accounts for testing attendance marking functionality.

### All Students
```
Emails:   student1@gullygram.com through student5@gullygram.com
Password: password (all students)
Role:     USER ✅
```
Student accounts for testing attendance history/summary views.

---

## 📍 Key IDs for API Testing

### Societies
| Name | ID |
|------|-----|
| Koramangala Sports Club | `aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa` |
| Indiranagar Fitness Hub | `bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb` |

### Sports (under Koramangala Sports Club)
| Name | ID |
|------|-----|
| Swimming | `cccccccc-cccc-cccc-cccc-cccccccccccc` |
| Badminton | `dddddddd-dddd-dddd-dddd-dddddddddddd` |
| Yoga | `eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee` |

### Classes (Attendance Feature)
| Name | Class ID | Day | Time | Coach ID |
|------|----------|-----|------|----------|
| Swimming - Beginner | `55555555-5555-5555-5555-555555555555` | MONDAY | 10:00-11:00 | `22222222-2222-2222-2222-222222222222` |
| Swimming - Advanced | `66666666-6666-6666-6666-666666666666` | WEDNESDAY | 17:00-18:30 | `22222222-2222-2222-2222-222222222222` |
| Badminton - Mixed | `77777777-7777-7777-7777-777777777777` | TUESDAY | 18:00-19:30 | `33333333-3333-3333-3333-333333333333` |
| Yoga - Morning | `88888888-8888-8888-8888-888888888888` | MONDAY | 06:00-07:00 | `44444444-4444-4444-4444-444444444444` |
| Yoga - Evening | `99999999-9999-9999-9999-999999999999` | FRIDAY | 18:30-19:30 | `44444444-4444-4444-4444-444444444444` |

### Coaches
| Email | ID | Sport Expertise |
|-------|-----|-----------------|
| coach1@gullygram.com | `22222222-2222-2222-2222-222222222222` | Swimming |
| coach2@gullygram.com | `33333333-3333-3333-3333-333333333333` | Badminton |
| coach3@gullygram.com | `44444444-4444-4444-4444-444444444444` | Yoga |

### Students
| Email | ID |
|-------|-----|
| student1@gullygram.com | `88888888-8888-8888-8888-888888888888` |
| student2@gullygram.com | `99999999-9999-9999-9999-999999999999` |
| student3@gullygram.com | `aaaabbbb-aaaa-bbbb-aaaa-bbbbaaaabbbb` |
| student4@gullygram.com | `bbbbcccc-bbbb-cccc-bbbb-ccccbbbbcccc` |
| student5@gullygram.com | `ccccdddd-cccc-dddd-cccc-ddddccccdddd` |

---

## 🧪 Testing Admin Attendance Endpoints

### 1. List All Classes
```bash
curl -X GET "http://localhost:8080/api/admin/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/classes" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

### 2. Create a New Class
```bash
curl -X POST "http://localhost:8080/api/admin/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/classes" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Swimming - Advanced Plus",
    "dayOfWeek": "THURSDAY",
    "startTime": "19:00:00",
    "endTime": "20:30:00",
    "maxStudents": 18,
    "coachId": "22222222-2222-2222-2222-222222222222"
  }'
```

### 3. Get Class Details
```bash
curl -X GET "http://localhost:8080/api/admin/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/classes/55555555-5555-5555-5555-555555555555" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

### 4. Update a Class
```bash
curl -X PUT "http://localhost:8080/api/admin/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/classes/55555555-5555-5555-5555-555555555555" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Swimming - Beginner (Updated)",
    "maxStudents": 25
  }'
```

### 5. Delete (Soft Delete) a Class
```bash
curl -X DELETE "http://localhost:8080/api/admin/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/classes/55555555-5555-5555-5555-555555555555" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

---

## 👥 Testing User Attendance Endpoints

### 1. Get Attended Classes (User History)
```bash
curl -X GET "http://localhost:8080/api/user/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/attended-classes" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

### 2. Get Upcoming Classes
```bash
curl -X GET "http://localhost:8080/api/user/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/upcoming-classes" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

### 3. Get Attendance Summary
```bash
curl -X GET "http://localhost:8080/api/user/societies/aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa/sports/cccccccc-cccc-cccc-cccc-cccccccccccc/attendance-summary" \
  -H "Authorization: Bearer YOUR_JWT_TOKEN"
```

---

## 🚀 How to Get JWT Token

1. **Option 1: Via Frontend**
   - Open `http://localhost:3000`
   - Login with phone number (uses Firebase OTP)
   - Copy token from Network tab (Authorization header)

2. **Option 2: Via API** (if available)
   - Check if your auth endpoint supports email/password
   - Use endpoint to get JWT token

3. **Option 3: Firebase Console**
   - Go to Firebase Console → gullygram-f7c03
   - Create test user
   - Get ID token from Firebase SDK

---

## 🎯 Next Steps

1. **Get JWT Token** → one of the methods above
2. **Test Admin Endpoints** → use IDs from this guide
3. **Mark Attendance** → POST to attendance endpoint
4. **View User Attendance** → use user endpoints

---

## Database Queries (if needed)

### Check all test data
```bash
psql -U $(whoami) -d gullygram << 'EOF'
SELECT 'Societies' as entity, COUNT(*) FROM societies WHERE deleted = FALSE
UNION ALL SELECT 'Sports', COUNT(*) FROM society_sports
UNION ALL SELECT 'Coaches', COUNT(*) FROM users WHERE role = 'COACH'
UNION ALL SELECT 'Students', COUNT(*) FROM users WHERE role = 'USER'
UNION ALL SELECT 'Classes', COUNT(*) FROM society_class
UNION ALL SELECT 'Sessions', COUNT(*) FROM society_class_session;
EOF
```

---

**Status:** ✅ All test data ready for development and testing!
