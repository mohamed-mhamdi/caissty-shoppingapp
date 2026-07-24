# Implementation Plan - Professional Architecture & Auth

This plan outlines the structural overhaul of Caissty to implement a professional MVVM architecture with JWT Authentication, Subscription Management, and Offline support.

## User Review Required

> [!IMPORTANT]
> **Hilt Integration**: This requires a full refactor of how ViewModels are instantiated. The app will now use Dependency Injection (Hilt).
> **Authentication**: Users will be required to log in via an API. Without a valid login and an active subscription, the app will be blocked.

## Proposed Architecture

I will organize the code into three main layers:
1.  **Data**: Retrofit API Service, Room Cache, EncryptedSharedPreferences (for tokens), and Repositories implementations.
2.  **Domain**: Business models and Use Cases (Login, CheckSubscription).
3.  **Presentation**: Jetpack Compose Screens and Hilt-injected ViewModels.

## Proposed Changes

### 1. Infrastructure & Dependencies

#### [MODIFY] [libs.versions.toml](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/gradle/libs.versions.toml) & [build.gradle.kts](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/build.gradle.kts)
- Add Hilt (DI).
- Add Retrofit & OkHttp (Network).
- Add AndroidX Security (EncryptedSharedPreferences).
- Add Kotlin Serialization or Gson.

### 2. Data Layer (Auth & Subscription)

#### [NEW] [ApiService.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/remote/ApiService.kt)
- Define endpoints for `login`, `checkSubscription`, and `checkVersion`.

#### [NEW] [TokenManager.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/local/TokenManager.kt)
- Secure storage for JWT using `EncryptedSharedPreferences`.

#### [NEW] [AuthRepositoryImpl.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/data/repository/AuthRepositoryImpl.kt)
- Logic to handle login, token refresh, and subscription state.
- **Offline Logic**: Implement the 3-day grace period check using the last successful server timestamp.

### 3. Domain Layer

#### [NEW] [AuthUseCases.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/domain/usecase/AuthUseCases.kt)
- `LoginUseCase`, `CheckSubscriptionUseCase`, `AppUpdateCheckUseCase`.

### 4. Presentation Layer

#### [NEW] [LoginScreen.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/presentation/auth/LoginScreen.kt)
- Professional login form with error handling.

#### [NEW] [SubscriptionBlockingScreen.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/presentation/subscription/SubscriptionBlockingScreen.kt)
- Full-screen message when subscription is expired or an update is required.

#### [MODIFY] [MainActivity.kt](file:///C:/Users/Mohammed/AndroidStudioProjects/MyApplication/app/src/main/java/com/example/myapplication/MainActivity.kt)
- Entry point logic: Check Token -> Check Update -> Check Subscription -> Navigate to Main or Login.

## API Response Examples (JSON)

### Login Success
```json
{
  "token": "eyJhbGciOiJIUzI1...",
  "user": { "id": 1, "email": "contact@shop.com", "role": "ADMIN" }
}
```

### Subscription Status
```json
{
  "isActive": true,
  "expiryDate": "2026-12-31T23:59:59Z",
  "minAppVersion": "1.0.5",
  "deviceId": "unique-uuid-123"
}
```

## Verification Plan

### Manual Verification
1.  **Authentication**: Test login with valid/invalid credentials.
2.  **Subscription**: Simulate an expired subscription response and verify the blocking screen appears.
3.  **Offline**: Open the app without internet. Verify it allows entry if the last check was < 3 days ago.
4.  **Update**: Simulate a "minAppVersion" higher than the current one and verify the update prompt.
5.  **Security**: Verify the app crashes or logs out if the token is tampered with (simulated).
