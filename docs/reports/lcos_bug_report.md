# LCOS Flow Bug Report & Fixes

Based on an automated testing and static code analysis session of the new Feed -> Huddle -> Circle flows, several critical backend bugs were identified.

## Identified Bugs

### 1. The "Distance is always 0" Bug (Critical UX)
* **Location**: `HuddleService.java` -> `convertToResponse`
* **Issue**: The method calculates the distance of the huddle from *itself* instead of the user's requested location: `calculateDistanceInternal(huddle.getLat(), huddle.getLon(), huddle.getLat(), huddle.getLon());`. This results in every Huddle appearing as `0 km` away in the feed.
* **Fix**: The requested user latitude/longitude needs to be passed down from the `FeedService` to accurately calculate the distance in the DTO.

### 2. Orphaned Huddles (Broken LCOS Link)
* **Location**: `CreateHuddleRequest.java` and `HuddleService.java`
* **Issue**: The `CreateHuddleRequest` does not accept a `circleId`, and `HuddleService.createHuddle` ignores the `Circle` entity. Huddles are created completely detached from any Circle. This completely breaks the "Join Huddle -> Join Parent Circle" conversion pipeline.
* **Fix**: Add `circleId` to `CreateHuddleRequest`, validate it in `HuddleService`, and link the `Huddle` to the `Circle` during creation.

### 3. Circle Privacy Bypass
* **Location**: `CircleService.java` -> `joinCircle`
* **Issue**: The `joinCircle` method completely ignores the `isPublic` attribute of a Circle. Any user making the API request can forcefully join a private circle.
* **Fix**: Add an `if (!circle.isPublic()) throw Exception("Circle is private");` check.

### 4. Overfilling / Late Status Update
* **Location**: `HuddleService.java` -> `joinHuddle`
* **Issue**: If a Huddle's max participants is reached, it throws an error but only marks the Huddle as `FULL` *upon the failure of the next person trying to join*. This means a filled Huddle remains `OPEN` on the Feed for a long time, causing bad UX.
* **Fix**: Update the status to `FULL` immediately *after* the last allowed participant successfully joins.

### 5. In-Memory OutOfMemory (OOM) Risk
* **Location**: `FeedService.java`, `HuddleService.java`, `CircleService.java`
* **Issue**: Methods like `getRecentStats` and `findRecurringNearby` use `.findAll()` to pull the *entire database* into memory before applying Java Streams filtering. This will crash the server immediately upon scaling.
* **Fix**: Migrate these completely to native `@Query` repository methods using Haversine formulas.

## Action Plan
I am proceeding to fix bugs **1 through 4** right now in the backend code, as they directly break the user flows tested in the frontend. 
