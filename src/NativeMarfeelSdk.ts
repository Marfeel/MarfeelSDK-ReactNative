import { NativeModules, Platform } from 'react-native';

const LINKING_ERROR =
  `The package '@marfeel/react-native-sdk' doesn't seem to be linked. Make sure: \n\n` +
  Platform.select({ ios: "- You have run 'pod install'\n", default: '' }) +
  '- You rebuilt the app after installing the package\n' +
  '- You are not using Expo Go\n';

export interface NativeMarfeelSdkType {
  initialize(
    accountId: string,
    pageTechnology: number | null,
    enableCdp: boolean
  ): void;
  trackNewPage(url: string, rs: string | null): void;
  trackScreen(screen: string, rs: string | null): void;
  updateScrollPercentage(percentage: number): void;
  stopTracking(): void;
  setLandingPage(landingPage: string): void;
  setSiteUserId(userId: string): void;
  getUserId(): Promise<string>;
  getSessionId(): Promise<string>;
  setUserType(userType: number): void;
  getRFV(): Promise<string | null>;
  setPageVar(name: string, value: string): void;
  setPageMetric(name: string, value: number): void;
  setSessionVar(name: string, value: string): void;
  setUserVar(name: string, value: string): void;
  addUserSegment(segment: string): void;
  setUserSegments(segments: string[]): void;
  removeUserSegment(segment: string): void;
  clearUserSegments(): void;
  trackConversion(
    conversion: string,
    initiator: string | null,
    id: string | null,
    value: string | null,
    meta: Record<string, string> | null,
    scope: string | null
  ): void;
  setConsent(hasConsent: boolean): void;
  resetUser(): Promise<void>;
  getUserSegments(): Promise<string[]>;
  getUserSegmentsAsync(): Promise<string[]>;
  getUserVars(): Promise<Record<string, string>>;
  getUserVarsAsync(): Promise<Record<string, string>>;
  initializeMultimediaItem(
    id: string,
    provider: string,
    providerId: string,
    type: string,
    metadata: string
  ): void;
  registerMultimediaEvent(id: string, event: string, eventTime: number): void;

  recirculationTrackEligible(
    name: string,
    links: { url: string; position: number }[]
  ): void;
  recirculationTrackImpression(
    name: string,
    links: { url: string; position: number }[]
  ): void;
  recirculationTrackClick(
    name: string,
    link: { url: string; position: number }
  ): void;

  experiencesAddTargeting(key: string, value: string): void;
  experiencesFetch(
    filterByType: string | null,
    filterByFamily: string | null,
    resolve: boolean,
    url: string | null
  ): Promise<string>;
  experiencesResolveContent(experienceId: string): Promise<string | null>;
  experiencesTrackEligible(
    experienceId: string,
    links: { url: string; position: number }[]
  ): void;
  experiencesTrackImpression(
    experienceId: string,
    links: { url: string; position: number }[]
  ): void;
  experiencesTrackClick(
    experienceId: string,
    link: { url: string; position: number }
  ): void;
  experiencesTrackClose(experienceId: string): void;

  experiencesClearFrequencyCaps(): void;
  experiencesGetFrequencyCapCounts(
    experienceId: string
  ): Promise<Record<string, number>>;
  experiencesGetFrequencyCapConfig(): Promise<Record<string, string[]>>;
  experiencesClearReadEditorials(): void;
  experiencesGetReadEditorials(): Promise<string[]>;
  experiencesGetExperimentAssignments(): Promise<Record<string, string>>;
  experiencesSetExperimentAssignment(
    groupId: string,
    variantId: string
  ): void;
  experiencesClearExperimentAssignments(): void;

  cdpSetIdentity(
    type: string,
    value: string,
    isDeterministic: boolean
  ): Promise<void>;
  cdpDeleteIdentity(type: string, value: string | null): Promise<void>;
  cdpGetUserProfile(): Promise<string>;
  cdpGetMasterId(): Promise<string | null>;
  cdpTrackConsent(decisionJson: string): Promise<string | null>;
  cdpGetConsent(
    consentId: string,
    versionId: string | null
  ): Promise<string | null>;
  cdpHasConsent(
    consentId: string,
    versionId: string | null,
    email: string | null
  ): Promise<boolean>;
  cdpListServerSegments(): Promise<string[]>;
  cdpGetServerSegments(): Promise<string[]>;
  cdpListServerProperties(): Promise<Record<string, string>>;
  cdpGetServerProperties(): Promise<Record<string, string>>;
  cdpHashEmail(email: string): Promise<string>;
  cdpHashPhone(phone: string): Promise<string>;
  cdpAddSegment(segment: string): void;
  cdpRemoveSegment(segment: string): void;
  cdpSetSegments(segments: string[]): void;
  cdpClearSegments(): void;
  cdpGetSegments(): Promise<string[]>;
  cdpGetMeterSnapshot(): Promise<string>;
  cdpGetMeter(name: string): Promise<string | null>;
  cdpListMeters(): Promise<string>;
  cdpIncrementMeter(name: string): Promise<string | null>;
  newslettersGetNewsletters(): Promise<string>;
  newslettersGetSampleEdition(id: string): Promise<string>;
  newslettersSubscribe(
    newsletterIds: string[],
    email: string,
    consents: { id: string; versionId: string }[]
  ): Promise<string>;
}

export const NativeMarfeelSdk: NativeMarfeelSdkType = NativeModules.MarfeelSdk
  ? NativeModules.MarfeelSdk
  : new Proxy(
      {},
      {
        get() {
          throw new Error(LINKING_ERROR);
        },
      }
    );
