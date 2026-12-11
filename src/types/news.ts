export type BreakingClassification = 'NONE' | 'CANDIDATE' | 'VERIFIED';

export interface NewsSourceConfig {
  id: string;
  displayName: string;
  bengaliName: string;
  feedUrl: string;
  isBreakingCandidateFeed: boolean;
}

export interface NewsArticle {
  id: string;
  title: string;
  url: string;
  sourceId: string;
  sourceName: string;
  publishedAtMillis: number;
  publishedDisplay: string;
  breakingClassification: BreakingClassification;
}

export interface FeedSummary {
  sourceId: string;
  sourceName: string;
  bengaliName: string;
  itemCount: number;
  success: boolean;
  fromCache?: boolean;
  errorMessage?: string;
}

export interface RssApiResponse {
  articles: NewsArticle[];
  summaries: FeedSummary[];
  fetchedAtMillis: number;
  fromCacheOnly: boolean;
}

export interface WeatherInfo {
  available: boolean;
  cityName: string;
  temperatureCelsius: number | null;
  updatedAtMillis: number;
  isManualCity: boolean;
}

export type TickerThemeId =
  | 'BREAKING_RED_YELLOW'
  | 'LATEST_BLUE_WHITE'
  | 'IMPORTANT_ORANGE_BLACK'
  | 'GENERAL_PURPLE_WHITE'
  | 'CUSTOM';

export type TickerSpeedId = 'VERY_SLOW' | 'SLOW' | 'NORMAL' | 'FAST' | 'VERY_FAST';
export type FontSizeId = 'SMALL' | 'MEDIUM' | 'LARGE';
export type TickerHeightId = 'COMPACT' | 'NORMAL' | 'LARGE';
export type TickerPositionId = 'TOP' | 'MIDDLE' | 'BOTTOM' | 'CUSTOM';

export interface TickerSettingsState {
  serviceRunning: boolean;
  floatOverOtherApps: boolean;
  overlayPermissionGranted: boolean;
  isPaused: boolean;
  breakingNewsEnabled: boolean;
  autoStartAfterReboot: boolean;
  soundNotificationEnabled: boolean;
  theme: TickerThemeId;
  autoThemeRotateEnabled: boolean;
  nextThemeChangeAtMillis: number;
  customBgColor: string;
  customTextColor: string;
  backgroundOpacityPercent: number;
  speed: TickerSpeedId;
  fontSize: FontSizeId;
  tickerHeight: TickerHeightId;
  position: TickerPositionId;
  customYPercent: number;
  breakingDurationSeconds: number;
  refreshIntervalMinutes: number;
  enabledSourceIds: string[];
  manualCityName: string;
}

export interface AndroidProjectFile {
  path: string;
  size: number;
}

export interface ApkReleaseMetadata {
  available: boolean;
  source: 'local-file' | 'external-url' | 'unavailable';
  downloadUrl: string | null;
  projectZipUrl: string;
  fileName: string;
  applicationId: string;
  versionName: string;
  versionCode: number;
  sizeBytes: number | null;
  builtAtMillis: number | null;
  signedRelease: boolean;
  reason: string | null;
}
