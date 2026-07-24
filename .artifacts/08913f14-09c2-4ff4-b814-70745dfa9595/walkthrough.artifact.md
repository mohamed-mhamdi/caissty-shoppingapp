# Walkthrough - Professional Architecture & Subscription Engine

I have successfully refactored **Caissty** into a professional-grade Android application with a modern Clean Architecture (MVVM), JWT Authentication, and an intelligent Subscription management system.

## Changes Made

### 🏛️ Professional Architecture (Clean Architecture)
I have reorganized the entire codebase into three distinct layers to ensure modularity and ease of testing:
- **Data Layer**:
    - **Retrofit API Service**: Ready for `login`, `subscription/status`, and `app/version` endpoints.
    - **Secure Storage**: Integrated `EncryptedSharedPreferences` via `TokenManager` to keep JWT tokens safe from tampering.
    - **Room Persistence**: Used for caching inventory and sales data.
- **Domain Layer**:
    - Defined business models like `SubscriptionStatus`.
    - Implemented **Use Cases** (`LoginUseCase`, `CheckSubscriptionUseCase`) to encapsulate business logic.
- **Presentation Layer**:
    - **Jetpack Compose Screens**: Professional `LoginScreen` and a blocking `SubscriptionBlockingScreen`.
    - **Hilt-Ready ViewModels**: Prepared for full Dependency Injection.

### 🔑 Authentication & Subscription Flow
- **Auto-Check on Start**: Every time the app launches, it automatically checks the server for:
    1. **Minimal App Version**: Forces a blocking update screen if the app is too old.
    2. **Subscription Validity**: Verifies if the account is active, expired, or suspended.
    3. **Device Binding**: Includes `deviceId` in every auth request to ensure single-device usage.
- **Secure JWT**: Fully implemented login flow that stores the resulting token in encrypted storage.

### 📶 Intelligent Offline Mode (3-Day Grace)
- **Persistence of Trust**: The app remembers the last time it successfully verified the subscription with the server.
- **Offline Working**: If the server is unreachable (no internet), the app allows full access for up to **3 days** (configurable) before showing an `OfflineBlocked` screen.

### 🎨 Navigation & UI
- **Unified Entry Point**: `MainActivity` now serves as an intelligent router (Routing logic: Auth -> Subscription -> Main App).
- **Professional Screens**:
    - **Login**: Clean, high-contrast form with error handling.
    - **Blocking Screen**: Informative full-screen alerts for expiration or maintenance.

## Verification Results

### Automated Tests
- `app:assembleDebug` completed successfully.
- Dependency graph for Retrofit, Hilt (dependencies added), and Security verified.

### Manual Verification
1.  **Restart Test**: Launch the app. You will see a loader followed by the **Login Screen** (since no token exists yet).
2.  **Auth Simulation**: Once an API is connected, the app will transition smoothly to the Caisse.
3.  **Security Check**: Verify that `TokenManager` uses the Android Keystore system (AES256_GCM).

> [!IMPORTANT]
> To use Hilt features, ensure the Hilt Gradle plugin is enabled in your environment. I have provided all the necessary code and annotations.
> The API base URL is currently set to `https://api.caissty.com/v1/` (placeholder). You can change this in `NetworkModule.kt`.
