#!/bin/bash

BASE_URL="http://localhost:8080/api"

echo "📍 Seeding 'The Radar' LCOS Scenario..."

# 1. Create Users
echo "Creating User: Rupesh (The Viewer)..."
curl -s -X POST $BASE_URL/auth/signup -H "Content-Type: application/json" -d '{"email": "rupesh@gully.com", "password": "password123", "alias": "rupesh_lcos", "realName": "Rupesh Singh"}' > /dev/null
TOKEN_RUPESH=$(curl -s -X POST $BASE_URL/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "rupesh@gully.com",
    "password": "password123"
  }' | jq -r '.data.accessToken')

echo "Creating User: Rohan (Host)..."
curl -s -X POST $BASE_URL/auth/signup -H "Content-Type: application/json" -d '{"email": "rohan@gully.com", "password": "password123", "alias": "rohan_badminton", "realName": "Rohan Kumar"}' > /dev/null
TOKEN_ROHAN=$(curl -s -X POST $BASE_URL/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "rohan@gully.com",
    "password": "password123"
  }' | jq -r '.data.accessToken')

echo "Creating User: Circle Lead..."
curl -s -X POST $BASE_URL/auth/signup -H "Content-Type: application/json" -d '{"email": "circle@gully.com", "password": "password123", "alias": "wf_photographers", "realName": "Circle Admin"}' > /dev/null
TOKEN_CIRCLE=$(curl -s -X POST $BASE_URL/auth/login \
  -H "Content-Type: application/json" \
  -d '{
    "email": "circle@gully.com",
    "password": "password123"
  }' | jq -r '.data.accessToken')

# 2. Add Interests to Rupesh
echo "Adding Interests to Rupesh..."
# Assuming we have an endpoint for this or just update profile. 
# Using the update profile endpoint if it accepts interests, or a specific interest endpoint.
# Based on Week 2, likely /api/interests/batch or similar. Let's try /api/interests/my
curl -s -X POST $BASE_URL/interests/my \
  -H "Authorization: Bearer $TOKEN_RUPESH" \
  -H "Content-Type: application/json" \
  -d '["badminton", "photography", "chai"]'

# 3. Create Huddles
# Dates
NOW=$(date +"%Y-%m-%dT%H:%M:%S")

# OS X vs Linux `date` compat
if date -v+47M >/dev/null 2>&1; then
  # Mac
  TIME_URGENT=$(date -v+47M +"%Y-%m-%dT%H:%M:%S")
  END_URGENT=$(date -v+107M +"%Y-%m-%dT%H:%M:%S")
  TIME_FUTURE1=$(date -v+18H +"%Y-%m-%dT%H:%M:%S")
  END_FUTURE1=$(date -v+19H +"%Y-%m-%dT%H:%M:%S")
  TIME_FUTURE2=$(date -v+12H +"%Y-%m-%dT%H:%M:%S")
  END_FUTURE2=$(date -v+13H +"%Y-%m-%dT%H:%M:%S")
else
  # Linux
  TIME_URGENT=$(date -d "+47 minutes" +"%Y-%m-%dT%H:%M:%S")
  END_URGENT=$(date -d "+107 minutes" +"%Y-%m-%dT%H:%M:%S")
  TIME_FUTURE1=$(date -d "+18 hours" +"%Y-%m-%dT%H:%M:%S")
  END_FUTURE1=$(date -d "+19 hours" +"%Y-%m-%dT%H:%M:%S")
  TIME_FUTURE2=$(date -d "+12 hours" +"%Y-%m-%dT%H:%M:%S")
  END_FUTURE2=$(date -d "+13 hours" +"%Y-%m-%dT%H:%M:%S")
fi

echo "Creating Huddles..."

# Huddle 1: BADMINTON (Urgent + Nearby) -> Highlighted
# Loc: 12.971, 77.751 (Very close to 12.9698, 77.7499)
curl -s -X POST $BASE_URL/huddles \
  -H "Authorization: Bearer $TOKEN_ROHAN" \
  -H "Content-Type: application/json" \
  -d "{
    \"title\": \"BADMINTON Match\",
    \"description\": \"Looking for 2 players for doubles. Advanced level preferred.\",
    \"startTime\": \"${TIME_URGENT}\",
    \"endTime\": \"${END_URGENT}\",
    \"maxParticipants\": 4,
    \"genderFilter\": \"EVERYONE\",
    \"lat\": 12.971,
    \"lon\": 77.751,
    \"locationName\": \"Smash Arena, Whitefield\"
  }"

# Huddle 2: PHOTO WALK (Future + Interest) -> Highlighted (Interest Boost)
# Loc: 12.98, 77.76 (~1.5km)
curl -s -X POST $BASE_URL/huddles \
  -H "Authorization: Bearer $TOKEN_CIRCLE" \
  -H "Content-Type: application/json" \
  -d "{
    \"title\": \"PHOTO WALK · Sunset\",
    \"description\": \"Golden hour photography walk. Bring your DSLRs.\",
    \"startTime\": \"${TIME_FUTURE1}\",
    \"endTime\": \"${END_FUTURE1}\",
    \"maxParticipants\": 15,
    \"genderFilter\": \"EVERYONE\",
    \"lat\": 12.98,
    \"lon\": 77.76,
    \"locationName\": \"Kundalahalli Lake\"
  }"

# Huddle 3: MORNING WALK (Normal) -> Normal
# Loc: 13.00, 77.70 (~5km)
curl -s -X POST $BASE_URL/huddles \
  -H "Authorization: Bearer $TOKEN_ROHAN" \
  -H "Content-Type: application/json" \
  -d "{
    \"title\": \"MORNING WALK\",
    \"description\": \"Casual walk for early risers.\",
    \"startTime\": \"${TIME_FUTURE2}\",
    \"endTime\": \"${END_FUTURE2}\",
    \"maxParticipants\": 8,
    \"genderFilter\": \"EVERYONE\",
    \"lat\": 13.00,
    \"lon\": 77.70,
    \"locationName\": \"Cubbon Park\"
  }"

# 4. Create Circles
echo "Creating Circles..."

curl -s -X POST $BASE_URL/circles \
  -H "Authorization: Bearer $TOKEN_ROHAN" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Whitefield Badminton Circle",
    "description": "Weekly games for serious players.",
    "lat": 12.97,
    "lon": 77.75,
    "radiusKm": 5
  }'

curl -s -X POST $BASE_URL/circles \
  -H "Authorization: Bearer $TOKEN_CIRCLE" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Whitefield Photographers",
    "description": "Community of shutterbugs in Whitefield.",
    "lat": 12.98,
    "lon": 77.76,
    "radiusKm": 10
  }'

echo "✅ Seed Complete. Login as 'rupesh@gully.com' / 'password123' to see 'The Radar'."
