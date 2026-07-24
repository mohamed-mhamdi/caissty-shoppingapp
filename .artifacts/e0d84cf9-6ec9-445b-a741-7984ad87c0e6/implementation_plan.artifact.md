# Implementation Plan - Fix Network Connectivity Error

The app is failing to connect to the backend because `api.caissty.com` is a placeholder domain that does not currently exist. This results in a `java.net.UnknownHostException`.

## User Review Required

> [!IMPORTANT]
> I need to know the correct API endpoint. If you don't have one yet, I recommend switching to a **Mock Repository** so you can continue testing the app UI and local features (like the cash register and product management) without needing a live server.

## Proposed Changes - Option 2: Mock Authentication

I will implement a mock authentication system that doesn't require a server connection. This will allow you to bypass the "Unknown Host" error and use all the app's features.

### Credentials for Testing
- **Email:** `test@caissty.com`
- **Password:** `password123`

### Data Layer

#### [NEW] [MockAuthRepository.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/repository/MockAuthRepository.kt)
- Create an implementation of `AuthRepository` that:
    - Accepts `test@caissty.com` and `password123`.
    - Always returns `SubscriptionStatus.Active` for the subscription check.
    - Simulates success/failure locally.

#### [MODIFY] [DataModule.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/di/DataModule.kt)
- Change `@Binds` to point to `MockAuthRepository`.

## Verification Plan

### Automated Tests
- Run `./gradlew assembleDebug` to ensure no regression.

### Manual Verification
- Deploy to device and verify the app starts and proceeds past the initialization screen without the "Unknown Host" error.
