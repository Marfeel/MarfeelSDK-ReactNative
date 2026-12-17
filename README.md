# @marfeel/react-native-sdk

React Native bridge for the Marfeel Compass SDK. Provides analytics tracking capabilities for React Native apps.

## Installation

```bash
npm install @marfeel/react-native-sdk
# or
yarn add @marfeel/react-native-sdk
```

### iOS

The native iOS SDK is no longer published to the CocoaPods trunk (its last version there is 2.19.1). Add its git tag to the target of your app in `ios/Podfile`, so CocoaPods can install the version this package needs:

```ruby
pod 'MarfeelSDK-iOS', :git => 'https://github.com/Marfeel/MarfeelSDK-iOS.git', :tag => '2.21.0'
```

```bash
cd ios && pod install
```

If your `Podfile.lock` has an earlier version, run `pod update MarfeelSDK-iOS` in the `ios` folder. The tag must be the version of `MarfeelSDK-iOS` that the installed package needs: change it when you update the package.

`MarfeelSDK-iOS` declares iOS 11.0, and Xcode versions that accept only 15.0 or later refuse to build it. If your build fails for that reason, raise the target of the pods in the `post_install` block of your `ios/Podfile` (add the inner loop to the block you already have):

```ruby
post_install do |installer|
  installer.pods_project.targets.each do |target|
    target.build_configurations.each do |config|
      if config.build_settings[IPHONEOS_DEPLOYMENT_TARGET].to_f < 15.0
        config.build_settings[IPHONEOS_DEPLOYMENT_TARGET] = 15.0
      end
    end
  end
end
```

### Android

Autolinking adds the package. Add the Marfeel Maven repository to your app, so Gradle can find the native SDK. In `android/build.gradle`:

```gradle
allprojects {
    repositories {
        maven { url "https://maven.mrf.io/" }
    }
}
```

If your app declares its repositories in `android/settings.gradle` (`dependencyResolutionManagement`), add the same line there. In a Kotlin file (`.gradle.kts`), the line is `maven { url = uri("https://maven.mrf.io/") }`.

If your app has `https://repositories.mrf.io/nexus/repository/mvn-marfeel-public/`, replace it with the URL above. The earlier repository will stop being public, and it does not have the version of the native SDK that this package needs.

## Usage

### Initialization

Initialize the SDK once at app startup:

```typescript
import { CompassTracking } from '@marfeel/react-native-sdk';

// In your App.tsx or entry point
useEffect(() => {
  CompassTracking.initialize('YOUR_ACCOUNT_ID');
}, []);
```

The CDP subsystem (see [CDP](#cdp)) needs no option here: the SDK turns it on when CDP is enabled for the site in Marfeel.

#### Upgrading to 0.3.0

The `enableCdp` option of `initialize` does not exist any more: delete it from your `initialize` call. This version requires the native Android SDK 1.21.0 and the native iOS SDK 2.21.0 (change the tag of `MarfeelSDK-iOS` in your `ios/Podfile`, see [iOS](#ios)).

### Page Tracking

```typescript
import { CompassTracking, CompassScrollView } from '@marfeel/react-native-sdk';

function ArticleScreen({ article }) {
  useEffect(() => {
    CompassTracking.trackNewPage(article.url);
    return () => CompassTracking.stopTracking();
  }, [article.url]);

  return (
    <CompassScrollView>
      <Text>{article.title}</Text>
      <Text>{article.body}</Text>
    </CompassScrollView>
  );
}
```

### Screen Tracking (without URL)

```typescript
CompassTracking.trackScreen('HomeScreen');
```

### User Management

```typescript
import { CompassTracking, UserType } from '@marfeel/react-native-sdk';

CompassTracking.setSiteUserId('user-123');
CompassTracking.setUserType(UserType.Logged);

const userId = await CompassTracking.getUserId();
const sessionId = await CompassTracking.getSessionId();
const rfv = await CompassTracking.getRFV();
```

### Conversions

```typescript
import { CompassTracking, ConversionScope } from '@marfeel/react-native-sdk';

// Simple conversion
CompassTracking.trackConversion('signup');

// With options
CompassTracking.trackConversion('purchase', {
  id: 'order-123',
  value: '99.99',
  meta: { currency: 'USD' },
  scope: ConversionScope.User,
});
```

### Custom Variables

```typescript
CompassTracking.setPageVar('author', 'John Doe');
CompassTracking.setPageMetric('wordCount', 1500);
CompassTracking.setSessionVar('campaign', 'summer2024');
CompassTracking.setUserVar('preferredLanguage', 'en');
```

### User Segments

```typescript
CompassTracking.addUserSegment('premium');
CompassTracking.setUserSegments(['premium', 'newsletter']);
CompassTracking.removeUserSegment('premium');
CompassTracking.clearUserSegments();

const segments = await CompassTracking.getUserSegments();       // as a beacon sends them
const current = await CompassTracking.getUserSegmentsAsync();   // after resolving identity
```

`getUserSegments` returns the device-owned segments unioned with the Server Segments the
CDP asserts (server first, deduplicated) and capped at 100. When the union overflows, the
user var `mrf_tooManySegments` is set and device-owned segments are the ones dropped.
`getUserVars` / `getUserVarsAsync` likewise return the device-owned vars followed by the
CDP's Server Properties (device-owned wins on a collision).

### Sign-out

```typescript
await CompassTracking.resetUser();
CompassTracking.trackScreen('home');
```

`resetUser` turns the device into a new visitor: the site user id is dropped, a new
internal user id, first visit and session are minted, user vars and segments are emptied
and the whole local CDP state (master id, cached rfv/cohorts, mirrors, meters, anonymous
consent memory) is wiped. The local rotation happens before the promise is created; the
promise settles once a best-effort remote CDP reset finishes (bounded to five seconds).
It never rejects and never re-resolves identity — the next `trackNewPage` / `trackScreen`
does, so call one after signing out. Concurrent calls share one run.

### Multimedia Tracking

```typescript
import { MultimediaTracking, MultimediaType, MultimediaEvent } from '@marfeel/react-native-sdk';

MultimediaTracking.initializeItem('video-1', 'youtube', 'abc123', MultimediaType.Video, {
  title: 'My Video',
  duration: 300,
});

MultimediaTracking.registerEvent('video-1', MultimediaEvent.Play, 0);
MultimediaTracking.registerEvent('video-1', MultimediaEvent.Pause, 45);
```

### Consent

```typescript
CompassTracking.setConsent(true);  // User gave consent
CompassTracking.setConsent(false); // User revoked consent
```

### CDP

The Customer Data Platform (CDP) assigns a stable visitor `masterId`, carries
read-only RFV + cohorts, lets you push segments, and exposes server-authoritative
meters (e.g. metered paywalls).

The CDP is gated behind two conditions: CDP is enabled for the site in Marfeel
**and** personalization consent (`CompassTracking.setConsent(true)`).
Until both are satisfied, every call is inert and no network request is made.
Identity resolution is automatic — there is no method to call for it.

The SDK reads the site setting from Marfeel by itself; there is nothing to pass to
`initialize`. On the first launch the CDP is off until the answer arrives, then it turns
on in the same session. Later launches start from the stored answer. The SDK asks again
at most every 30 minutes. When CDP is turned off for the site, that applies at the next
app start.

```typescript
import { Cdp, CdpIdentityTypes } from '@marfeel/react-native-sdk';

// Link a known identifier (login, CRM id, email hash…)
await Cdp.setIdentity(CdpIdentityTypes.REGISTERED_USER_ID, 'user-123', true);
await Cdp.setIdentity(CdpIdentityTypes.EMAIL_SHA256, await Cdp.hashEmail('user@example.com'));
await Cdp.deleteIdentity(CdpIdentityTypes.CRM_ID); // every crm_id the master owns

// Read the current identity contribution
const { masterId, rfv, cohorts, identityFresh } = await Cdp.getUserProfile();
const id = await Cdp.getMasterId();

// Segments and properties the CDP asserts server-side (never re-asserted by this device)
const serverSegments = await Cdp.listServerSegments();
const serverProperties = await Cdp.listServerProperties();

// Segments (publisher-assigned labels; written locally first, synced when allowed)
Cdp.addSegment('sports_fan');
Cdp.setSegments(['sports_fan', 'newsletter_subscriber']);
Cdp.removeSegment('sports_fan');
Cdp.clearSegments();
const segments = await Cdp.getSegments();

// Meters (stale-while-revalidate, fail-open)
const meters = await Cdp.getMeterSnapshot(); // network refresh
const cached = await Cdp.listMeters();       // in-memory mirror
const paywall = await Cdp.getMeter('paywall');

try {
  const updated = await Cdp.incrementMeter('paywall');
} catch (e) {
  // rejects with code METER_NOT_FOUND when the meter is not configured for the site
}
```

A `MeterState` is `{ name, count, threshold?, reached?, remaining?, startedAt?,
expiresAt?, window }`. The `threshold` / `reached` / `remaining` fields are present
only when the meter has a threshold configured; `startedAt` / `expiresAt` are ISO-8601
strings.

`setIdentity` rejects with a `TypeError` on an empty type or value instead of posting
them. `CdpIdentityTypes` lists the well-known types: the stable ones (`email`,
`email_sha256`, `phone`, `phone_sha256`, `external_id`, `customer_id`,
`registered_user_id`) make the user registered; the device-bound ones (`login_id`,
`crm_id`, `cookie`, `device_id`, `maid`, `idfa`, `idfv`, `rampid`, `push_token`) leave
them anonymous. `hashEmail` / `hashPhone` normalise (`trim` + lower-case for emails,
`trim` only for phones) and SHA-256 the value on the device. `linkIdentity` and
`getData` remain as deprecated aliases.

#### Publisher consents

Publisher consents (a privacy policy, a newsletter opt-in) are recorded in the CDP. They
are gated only on the CDP being enabled for the site, **not** on `setConsent`: a visitor who declines tracking and
accepts the privacy policy has still accepted it.

```typescript
const definition = await Cdp.getConsent({ consentId: 'privacy-policy' });
// { consentId, name, purpose, mandatory, acceptMethod, showPolicy, version }

const accepted = await Cdp.hasConsent({ consentId: 'privacy-policy', versionId: definition?.version?.versionId });
if (definition?.showPolicy === 'if-not-accepted' && accepted) {
  // nothing to show
}

const result = await Cdp.trackConsent({
  consentId: 'privacy-policy',
  versionId: definition?.version?.versionId ?? '1',
  status: 'accepted',
  metadata: { source: 'onboarding' },
  email: 'user@example.com', // optional; hashed on the device
});
```

`acceptMethod` is one of `check-box`, `pre-checked` or `form-submit` (show no box at
all). `showPolicy` is `always` or `if-not-accepted`; pair the latter with `hasConsent`.
A decision recorded before the device has a master id is remembered locally and replayed
once one exists; `hasConsent` answers from that memory in the meantime. `trackConsent`
and `getConsent` resolve `null` on failure; `hasConsent` resolves `false`.

### Newsletters

List the newsletters of your site, show a sample edition and subscribe the reader. The answers are the same as in the web SDK.

```typescript
import { Newsletters, NewsletterError } from '@marfeel/react-native-sdk';

try {
  // id, name, slug, description, image, brand, category, subscribersOnly, tags, schedule, timezone, state
  const newsletters = await Newsletters.getNewsletters();

  // The HTML of the latest sent edition. Show it in a WebView with JavaScript turned off
  const html = await Newsletters.getSampleEdition(newsletters[0].id);

  // Subscribe the reader. The consents are optional (10 at most)
  const results = await Newsletters.subscribe([newsletters[0].id], 'reader@example.com', [
    { id: 'newsletter-terms', versionId: '<placement-id>' },
  ]);
  // One answer for each newsletter: accepted or not_found
} catch (error) {
  if (error instanceof NewsletterError) {
    console.warn(`status ${error.status}: ${error.message}`);
  }
}
```

- `state` is `subscribed` or `not_subscribed`. It is there only when the SDK already has the reader's Master ID: CDP must be enabled for the site, and you must track a page or a screen first. The SDK does not wait for it.
- `subscribersOnly` is display data only. `subscribe` does not check membership: for newsletters reserved to members, subscribe from your server.
- `accepted` does not confirm that the reader is subscribed: call `getNewsletters` again.
- Each call has a limit of 3 seconds. A failed call rejects with a `NewsletterError` that has the HTTP `status` (`400`, `403`, `404`, `429`, `503`) and a `message`. `status` is `null` for a timeout (message `timeout`), a network error, or an SDK that is not initialized.
- Unsubscribing is not in the SDK: use the subscribe and unsubscribe API from your server.

### Experiences and experiments

`Experiences.fetchExperiences()` returns the experiences that apply to the current page. Experiments are evaluated on the device: losing variants are dropped, and each returned experience says whether it belongs to an experiment through `experimentation`.

```typescript
import { Experiences } from '@marfeel/react-native-sdk';

const experiences = await Experiences.fetchExperiences();

experiences.forEach((experience) => {
  if (experience.experimentation?.isControl) {
    // Control arm: keep your own module instead of rendering the experience.
    renderOwnModule();
  } else {
    renderExperience(experience);
  }
  // Track both arms so the experiment can compare them.
  Experiences.trackEligible(experience, links);
});
```

`experimentation` is `null` when the experience is not part of an experiment. Otherwise it is `{ isControl, name }`, where `name` is the test version sent with the tracking events. Since 0.2.4 the control arm is included in the list, so check `isControl` before rendering.

## License

MIT
