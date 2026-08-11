#!/bin/bash

# Configuration
API_URL="http://localhost:8080/api"
EMAIL_PREFIX="founder_pivot_$(date +%s)"

# Colors
GREEN='\033[0;32m'
RED='\033[0;31m'
NC='\033[0m'

echo "🚀 Starting Backend Pivot Verification..."

# 1. Create User A (Organizer)
echo "------------------------------------------------"
echo "Creating User A (Organizer)..."
USER_A_EMAIL="${EMAIL_PREFIX}_a@test.com"
curl -s -X POST "$API_URL/auth/signup" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$USER_A_EMAIL\",\"password\":\"password\",\"alias\":\"OrganizerA\",\"realName\":\"Arjun Singh\"}" > /dev/null

TOKEN_A=$(curl -s -X POST "$API_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$USER_A_EMAIL\",\"password\":\"password\"}" | grep -o '"token":"[^"]*' | cut -d'"' -f4)

if [ -z "$TOKEN_A" ]; then
    echo -e "${RED}Failed to login as User A${NC}"
    exit 1
fi
echo -e "${GREEN}User A Created & Logged In${NC}"

# 2. Create User B (Joiner)
echo "------------------------------------------------"
echo "Creating User B (Joiner)..."
USER_B_EMAIL="${EMAIL_PREFIX}_b@test.com"
curl -s -X POST "$API_URL/auth/signup" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$USER_B_EMAIL\",\"password\":\"password\",\"alias\":\"JoinerB\",\"realName\":\"Rahul D\"}" > /dev/null

TOKEN_B=$(curl -s -X POST "$API_URL/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$USER_B_EMAIL\",\"password\":\"password\"}" | grep -o '"token":"[^"]*' | cut -d'"' -f4)

echo -e "${GREEN}User B Created & Logged In${NC}"

# 3. Create Circle (by User A)
echo "------------------------------------------------"
echo "User A creating 'Whitefield Badminton' Circle..."
CIRCLE_NAME="Whitefield_Badminton_$(date +%s)"
response=$(curl -s -X POST "$API_URL/circles" \
  -H "Authorization: Bearer $TOKEN_A" \
  -H "Content-Type: application/json" \
  -d "{
    \"name\": \"$CIRCLE_NAME\",
    \"description\": \"Weekly badminton for founders\",
    \"lat\": 12.9698,
    \"lon\": 77.7500,
    \"isPublic\": true
  }")

CIRCLE_ID=$(echo $response | grep -o '"id":"[^"]*' | cut -d'"' -f4)

if [ -z "$CIRCLE_ID" ] || [ "$CIRCLE_ID" == "null" ]; then
    echo -e "${RED}Failed to create circle. Response: $response${NC}"
    exit 1
fi
echo -e "${GREEN}Circle Created! ID: $CIRCLE_ID${NC}"

# 4. Join Circle (by User B)
echo "------------------------------------------------"
echo "User B joining the Circle..."
STATUS_CODE=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$API_URL/circles/$CIRCLE_ID/join" \
  -H "Authorization: Bearer $TOKEN_B")

if [ "$STATUS_CODE" -eq 200 ]; then
    echo -e "${GREEN}User B Joined Successfully!${NC}"
else
    echo -e "${RED}User B Failed to Join. Status: $STATUS_CODE${NC}"
    exit 1
fi

# 5. Verify Membership List
echo "------------------------------------------------"
echo "Verifying User B's membership..."
my_circles=$(curl -s -X GET "$API_URL/circles/my" \
  -H "Authorization: Bearer $TOKEN_B")

if [[ "$my_circles" == *"$CIRCLE_NAME"* ]]; then
    echo -e "${GREEN}Verification Passed: User B sees the circle in 'My Circles'.${NC}"
else
    echo -e "${RED}Verification Failed: Circle not found in response.${NC}"
    echo "Response: $my_circles"
    exit 1
fi

echo "------------------------------------------------"
echo -e "${GREEN}✅ SUCCESS: Pivot Backend Logic Verified!${NC}"
echo "Entities Created: User -> Circle -> Membership"
