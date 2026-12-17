# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
npm test                  # Run all tests (Vitest)
npx vitest run src/__tests__/CompassTracking.test.ts  # Run a single test file
npm run typescript        # Type check (tsc --noEmit)
npm run lint              # ESLint on src/**/*.{ts,tsx}
npm run prepare           # Build with react-native-builder-bob (commonjs + module + types → lib/)
```

### Example app (from `example/` directory)

```bash
npm start                 # Start Metro bundler
npm run android           # Run on Android
npm run ios               # Run on iOS (run `cd ios && pod install` first)
```

## Architecture

React Native bridge (Old Architecture / Native Modules) for the Marfeel Compass analytics SDK.

### Layer structure

```
src/CompassTracking.ts, MultimediaTracking.ts   ← Public TypeScript API (stateless objects)
src/NativeMarfeelSdk.ts                         ← Bridge interface (NativeModules.MarfeelSdk)
android/ MarfeelSdkModule.kt                    ← Android native module (Kotlin)
ios/ MarfeelSdk.swift + MarfeelSdk.m            ← iOS native module (Swift + ObjC bridge)
```

`NativeMarfeelSdk.ts` uses a Proxy to throw a descriptive linking error if the native module isn't available, rather than failing with undefined method calls.

### Native SDKs

- **Android:** `com.marfeel.compass:views` (version pinned in `android/build.gradle`) from `https://maven.mrf.io/`
  - Import model classes from `com.marfeel.compass.core.model.compass.*` and `com.marfeel.compass.core.model.multimedia.*`
  - All `@ReactMethod` calls must be dispatched to the main thread via `Handler(Looper.getMainLooper()).post {}` because the Compass SDK uses `LifecycleRegistry`
- **iOS:** `MarfeelSDK-iOS ~> 2.21.0` via CocoaPods. The trunk has no version after 2.19.1, so an app (and `example/ios/Podfile`) must add `pod 'MarfeelSDK-iOS', :git => ..., :tag => '2.21.0'` for the dependency to resolve

`UserType` crosses the bridge as its numeric value: `Anonymous = 0`, `Logged = 2`, `Paid = 3`, anything else is custom. Both bridges map `0` and `1` (the legacy anonymous value) to the native anonymous type, which the native SDKs send as `0`.

Experiments are evaluated by the native SDKs (Android ≥ 1.19.0, iOS ≥ 2.19.0). The control arm of an experiment is returned by `fetchExperiences` like any other experience, marked with `experimentation: { isControl: true, name }`; both bridges serialize that field and it is `null` outside an experiment. The bridges keep the native `Experience` objects in `experienceCache`, so `Experiences.track*` calls made from JS still send the test version (`tv`).

The CDP surface (`src/Cdp.ts`) mirrors the native `Cdp` / `CdpTracking` namespaces and is **add-only**: `src/__tests__/PublicSurface.test.ts` pins every name. Old flat names (`linkIdentity`, `getData`) stay as deprecated delegates. Complex CDP payloads (consent decisions, definitions, user profile, meters) cross the bridge as JSON strings; simple collections cross as arrays/maps. `resetUser` never rejects (the TS wrapper swallows native failures) and the native SDKs never re-resolve identity inside it.

The native SDKs (Android ≥ 1.21.0, iOS ≥ 2.21.0) turn the CDP on by themselves from the site setting they read from Marfeel; `initialize` carries no CDP option.

The newsletter surface (`src/Newsletters.ts`) mirrors the native `Newsletters` modules (Android ≥ 1.20.0, iOS ≥ 2.20.0): `getNewsletters`, `getSampleEdition`, `subscribe`. Lists cross the bridge as JSON strings. Unlike the rest of the package it rejects: both bridges reject a failure with the code `NEWSLETTER_ERROR`, or `NEWSLETTER_ERROR_<status>` when the server answered, and the TS wrapper turns it into a `NewsletterError(status, message)`.

To compile the native bridges against an **unpublished** native SDK build: Android — `./gradlew :compass:publishViewsReleasePublicationToMavenLocal` in the Android repo, then temporarily replace the `com.marfeel.compass:views` dependency in `android/build.gradle` with `implementation files("<~/.m2 path to views-x.y.z.aar>")` plus its POM dependencies, and run `./gradlew :marfeel_react-native-sdk:compileDebugKotlin` from `example/android`; iOS — temporarily add `pod 'MarfeelSDK-iOS', :path => '<local repo>'` to `example/ios/Podfile`, `pod install`, and build the `MarfeelExample` scheme. Revert every temporary edit afterwards.

### Testing

Uses **Vitest** (not Jest). The `react-native` import is aliased to `src/__tests__/react-native-mock.ts` via `resolve.alias` in `vitest.config.ts` to avoid Flow parser errors. The mock provides `vi.fn()` stubs for all native module methods.

### Example app & monorepo resolution

The `example/` app imports the SDK from the parent directory using Metro config:
- `extraNodeModules` maps `@marfeel/react-native-sdk` to the SDK root
- `blockList` prevents the SDK root's `react` and `react-native` copies from conflicting with the example's copies
- `.worktrees` directory is also blocked if present

### React lifecycle constraint

Child `useEffect` fires before parent `useEffect`. SDK initialization (`initialize`, `setLandingPage`, `trackScreen`) must all happen in the same top-level `useEffect`, not spread across parent/child components.

## Code Style

- No code comments explaining what code does — write self-explanatory code
- Only comment for: complex algorithm "why", non-obvious business logic, TODO/FIXME
