/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useCallback, useEffect, useRef, useState } from 'react';
import { Download } from 'lucide-react';
import { FloatingTickerSimulator } from './components/FloatingTickerSimulator';
import { DashboardControls } from './components/DashboardControls';
import { NewsFeedPanel } from './components/NewsFeedPanel';
import { SettingsPanel } from './components/SettingsPanel';
import { AndroidProjectViewer } from './components/AndroidProjectViewer';
import { ApkDownloadModal, isSafeApkHref } from './components/ApkDownloadModal';
import type {
  ApkReleaseMetadata,
  FeedSummary,
  NewsArticle,
  NewsSourceConfig,
  RssApiResponse,
  TickerSettingsState,
  TickerThemeId,
  WeatherInfo,
} from './types/news';

type NavTab = 'dashboard' | 'headlines' | 'settings' | 'android';

const DEFAULT_SOURCES: NewsSourceConfig[] = [
  {
    id: 'abp_ananda',
    displayName: 'ABP Ananda',
    bengaliName: 'এবিপি আনন্দ',
    feedUrl: 'https://bengali.abplive.com/home/feed',
    isBreakingCandidateFeed: false,
  },
  {
    id: 'bbc_bengali',
    displayName: 'BBC Bengali',
    bengaliName: 'বিবিসি বাংলা',
    feedUrl: 'https://feeds.bbci.co.uk/bengali/rss.xml',
    isBreakingCandidateFeed: false,
  },
  {
    id: 'oneindia_bengali',
    displayName: 'Oneindia Bengali',
    bengaliName: 'ওয়ানইন্ডিয়া বাংলা',
    feedUrl: 'https://bengali.oneindia.com/rss/feeds/oneindia-bengali-fb.xml',
    isBreakingCandidateFeed: false,
  },
  {
    id: 'google_news_breaking',
    displayName: 'Google News Breaking',
    bengaliName: 'গুগল নিউজ ব্রেকিং',
    feedUrl: 'https://news.google.com/rss/search?q=বাংলা+ব্রেকিং+নিউজ&hl=bn&gl=IN&ceid=IN:bn',
    isBreakingCandidateFeed: true,
  },
  {
    id: 'google_news_wb',
    displayName: 'Google News West Bengal',
    bengaliName: 'পশ্চিমবঙ্গ সংবাদ',
    feedUrl: 'https://news.google.com/rss/search?q=West+Bengal&hl=bn&gl=IN&ceid=IN:bn',
    isBreakingCandidateFeed: false,
  },
];

const CYCLIC_THEMES: TickerThemeId[] = [
  'BREAKING_RED_YELLOW',
  'LATEST_BLUE_WHITE',
  'IMPORTANT_ORANGE_BLACK',
  'GENERAL_PURPLE_WHITE',
];

const TWO_HOURS_MS = 2 * 60 * 60 * 1000;
const SETTINGS_STORAGE_KEY = 'bengali_ticker_settings_v2';
const SEEN_BREAKING_STORAGE_KEY = 'bengali_ticker_seen_breaking_v1';
const WEATHER_STORAGE_KEY = 'bengali_ticker_weather_v1';

const DEFAULT_SETTINGS: TickerSettingsState = {
  serviceRunning: true,
  floatOverOtherApps: true,
  overlayPermissionGranted: true,
  isPaused: false,
  breakingNewsEnabled: true,
  autoStartAfterReboot: true,
  soundNotificationEnabled: false,
  theme: 'BREAKING_RED_YELLOW',
  autoThemeRotateEnabled: true,
  nextThemeChangeAtMillis: Date.now() + TWO_HOURS_MS,
  customBgColor: '#111827',
  customTextColor: '#FFFFFF',
  backgroundOpacityPercent: 94,
  speed: 'VERY_SLOW',
  fontSize: 'MEDIUM',
  tickerHeight: 'NORMAL',
  position: 'TOP',
  customYPercent: 6,
  breakingDurationSeconds: 9,
  refreshIntervalMinutes: 120,
  enabledSourceIds: DEFAULT_SOURCES.map((s) => s.id),
  manualCityName: '',
};

const EMPTY_WEATHER: WeatherInfo = {
  available: false,
  cityName: '',
  temperatureCelsius: null,
  updatedAtMillis: 0,
  isManualCity: false,
};

function nextCyclicTheme(current: TickerThemeId): TickerThemeId {
  const idx = CYCLIC_THEMES.indexOf(current);
  if (idx === -1) return CYCLIC_THEMES[0];
  return CYCLIC_THEMES[(idx + 1) % CYCLIC_THEMES.length];
}

function loadInitialSettings(): TickerSettingsState {
  try {
    const raw = localStorage.getItem(SETTINGS_STORAGE_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    const parsed = JSON.parse(raw);
    const merged: TickerSettingsState = {
      ...DEFAULT_SETTINGS,
      ...parsed,
      backgroundOpacityPercent:
        typeof parsed?.backgroundOpacityPercent === 'number'
          ? Math.max(15, Math.min(100, parsed.backgroundOpacityPercent))
          : 94,
    };
    // Evaluate 2-hour scheduled theme rotation without changing theme on news refresh
    const now = Date.now();
    if (!merged.nextThemeChangeAtMillis || merged.nextThemeChangeAtMillis <= 0) {
      merged.nextThemeChangeAtMillis = now + TWO_HOURS_MS;
    } else if (merged.autoThemeRotateEnabled && merged.theme !== 'CUSTOM' && now >= merged.nextThemeChangeAtMillis) {
      merged.theme = nextCyclicTheme(merged.theme);
      merged.nextThemeChangeAtMillis = now + TWO_HOURS_MS;
    }
    return merged;
  } catch {
    return DEFAULT_SETTINGS;
  }
}

function loadCachedWeather(): WeatherInfo {
  try {
    const raw = localStorage.getItem(WEATHER_STORAGE_KEY);
    if (!raw) return EMPTY_WEATHER;
    return { ...EMPTY_WEATHER, ...JSON.parse(raw) };
  } catch {
    return EMPTY_WEATHER;
  }
}

function loadSeenIds(): Set<string> {
  try {
    const raw = localStorage.getItem(SEEN_BREAKING_STORAGE_KEY);
    if (!raw) return new Set();
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? new Set(parsed) : new Set();
  } catch {
    return new Set();
  }
}

function saveSeenIds(ids: Set<string>) {
  try {
    const trimmed = Array.from(ids).slice(-400);
    localStorage.setItem(SEEN_BREAKING_STORAGE_KEY, JSON.stringify(trimmed));
  } catch {
    // Ignore storage quota issues
  }
}

function playBreakingChime() {
  try {
    const AudioCtx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioCtx) return;
    const ctx = new AudioCtx();
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = 'sine';
    osc.frequency.setValueAtTime(880, ctx.currentTime);
    osc.frequency.setValueAtTime(1174, ctx.currentTime + 0.12);
    gain.gain.setValueAtTime(0.08, ctx.currentTime);
    gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + 0.35);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start();
    osc.stop(ctx.currentTime + 0.36);
  } catch {
    // Audio playback blocked before user gesture
  }
}

export default function App() {
  const [activeTab, setActiveTab] = useState<NavTab>('dashboard');
  const [settings, setSettings] = useState<TickerSettingsState>(loadInitialSettings);
  const [sources] = useState<NewsSourceConfig[]>(DEFAULT_SOURCES);
  const [articles, setArticles] = useState<NewsArticle[]>([]);
  const [summaries, setSummaries] = useState<FeedSummary[]>([]);
  const [weather, setWeather] = useState<WeatherInfo>(loadCachedWeather);
  const [lastRefreshMillis, setLastRefreshMillis] = useState<number>(0);
  const [isRefreshing, setIsRefreshing] = useState<boolean>(true);
  const [apkMeta, setApkMeta] = useState<ApkReleaseMetadata | null>(null);
  const [apkModalOpen, setApkModalOpen] = useState<boolean>(false);
  const [apkAdminToken, setApkAdminToken] = useState<string | null>(null);
  const [overlayPermissionModal, setOverlayPermissionModal] = useState<boolean>(false);
  const [activeBreaking, setActiveBreaking] = useState<{
    article: NewsArticle;
    isTest: boolean;
    remainingSec: number;
  } | null>(null);

  const seenIdsRef = useRef<Set<string>>(loadSeenIds());

  useEffect(() => {
    fetch('/api/apk/metadata')
      .then((res) => (res.ok ? res.json() : null))
      .then((data: ApkReleaseMetadata | null) => {
        if (data) setApkMeta(data);
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    try {
      localStorage.setItem(SETTINGS_STORAGE_KEY, JSON.stringify(settings));
    } catch {
      // Ignore storage errors
    }
  }, [settings]);

  const updateSettings = useCallback((patch: Partial<TickerSettingsState>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const handleSelectTheme = useCallback((theme: TickerThemeId) => {
    setSettings((prev) => ({
      ...prev,
      theme,
      nextThemeChangeAtMillis: Date.now() + TWO_HOURS_MS,
    }));
  }, []);

  // Independent 2-hour theme rotation timer (never triggered on news refreshes)
  useEffect(() => {
    if (!settings.autoThemeRotateEnabled || settings.theme === 'CUSTOM') return;
    const checkAndAdvance = () => {
      const now = Date.now();
      setSettings((prev) => {
        if (!prev.autoThemeRotateEnabled || prev.theme === 'CUSTOM') return prev;
        if (now < prev.nextThemeChangeAtMillis) return prev;
        return {
          ...prev,
          theme: nextCyclicTheme(prev.theme),
          nextThemeChangeAtMillis: now + TWO_HOURS_MS,
        };
      });
    };

    const delayMs = Math.max(5000, settings.nextThemeChangeAtMillis - Date.now());
    const timeoutId = window.setTimeout(checkAndAdvance, delayMs);
    return () => window.clearTimeout(timeoutId);
  }, [settings.autoThemeRotateEnabled, settings.theme, settings.nextThemeChangeAtMillis]);

  const handleToggleFloatOverOtherApps = useCallback((enabled: boolean) => {
    if (enabled && !settings.overlayPermissionGranted) {
      setOverlayPermissionModal(true);
      return;
    }
    setSettings((prev) => ({ ...prev, floatOverOtherApps: enabled }));
  }, [settings.overlayPermissionGranted]);

  const toggleSource = useCallback((sourceId: string) => {
    setSettings((prev) => {
      const exists = prev.enabledSourceIds.includes(sourceId);
      if (exists && prev.enabledSourceIds.length <= 1) {
        return prev;
      }
      const next = exists
        ? prev.enabledSourceIds.filter((id) => id !== sourceId)
        : [...prev.enabledSourceIds, sourceId];
      return { ...prev, enabledSourceIds: next };
    });
  }, []);

  const triggerBreakingDisplay = useCallback(
    (article: NewsArticle, isTest: boolean) => {
      if (settings.soundNotificationEnabled) {
        playBreakingChime();
      }
      setActiveBreaking({
        article,
        isTest,
        remainingSec: settings.breakingDurationSeconds,
      });
    },
    [settings.breakingDurationSeconds, settings.soundNotificationEnabled]
  );

  useEffect(() => {
    if (!activeBreaking) return;
    const timer = window.setInterval(() => {
      setActiveBreaking((curr) => {
        if (!curr) return null;
        if (curr.remainingSec <= 1) return null;
        return { ...curr, remainingSec: curr.remainingSec - 1 };
      });
    }, 1000);
    return () => window.clearInterval(timer);
  }, [activeBreaking !== null]);

  const fetchWeather = useCallback(
    async (cityOverride?: string, coords?: { lat: number; lon: number }, force = false) => {
      try {
        const city = cityOverride !== undefined ? cityOverride : settings.manualCityName;
        const params = new URLSearchParams();
        if (city) {
          params.set('city', city);
        } else if (coords) {
          params.set('lat', String(coords.lat));
          params.set('lon', String(coords.lon));
        }
        if (force) params.set('force', '1');

        const res = await fetch(`/api/weather?${params.toString()}`);
        if (!res.ok) return;
        const data: WeatherInfo = await res.json();
        if (data.available && data.temperatureCelsius !== null) {
          setWeather(data);
          try {
            localStorage.setItem(WEATHER_STORAGE_KEY, JSON.stringify(data));
          } catch {
            // Ignore storage errors
          }
        }
      } catch {
        // Keep last cached temperature silently
      }
    },
    [settings.manualCityName]
  );

  const requestBrowserLocationAndWeather = useCallback(() => {
    if (!navigator.geolocation) {
      fetchWeather('', undefined, true);
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        updateSettings({ manualCityName: '' });
        fetchWeather('', { lat: pos.coords.latitude, lon: pos.coords.longitude }, true);
      },
      () => {
        fetchWeather('', undefined, true);
      },
      { timeout: 6000, maximumAge: 600_000 }
    );
  }, [fetchWeather, updateSettings]);

  const fetchFeeds = useCallback(async () => {
    setIsRefreshing(true);
    try {
      const query = encodeURIComponent(settings.enabledSourceIds.join(','));
      const res = await fetch(`/api/rss?sources=${query}`);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const data: RssApiResponse = await res.json();

      setArticles(data.articles);
      setSummaries(data.summaries);
      setLastRefreshMillis(data.fetchedAtMillis);

      const seen = seenIdsRef.current;
      const isInitialSeed = seen.size === 0;

      if (!isInitialSeed && settings.breakingNewsEnabled && settings.serviceRunning) {
        const candidate = data.articles.find(
          (a) => !seen.has(a.id) && a.breakingClassification !== 'NONE'
        );
        if (candidate) {
          triggerBreakingDisplay(candidate, false);
        }
      }

      for (const a of data.articles) {
        seen.add(a.id);
      }
      saveSeenIds(seen);
    } catch {
      // Keep previously loaded headlines if network fails
    } finally {
      setIsRefreshing(false);
    }
  }, [
    settings.enabledSourceIds,
    settings.breakingNewsEnabled,
    settings.serviceRunning,
    triggerBreakingDisplay,
  ]);

  useEffect(() => {
    fetchFeeds();
    fetchWeather();
  }, [fetchFeeds, fetchWeather]);

  // Automatic 2-hour (120 minute) periodic refresh while service is running
  useEffect(() => {
    if (!settings.serviceRunning) return;
    const intervalMs = Math.max(30, settings.refreshIntervalMinutes) * 60 * 1000;
    const id = window.setInterval(() => {
      fetchFeeds();
      fetchWeather();
    }, intervalMs);
    return () => window.clearInterval(id);
  }, [settings.serviceRunning, settings.refreshIntervalMinutes, fetchFeeds, fetchWeather]);

  const handleManualRefresh = () => {
    fetchFeeds();
    fetchWeather(undefined, undefined, true);
  };

  const handleTestBreaking = () => {
    if (!settings.serviceRunning) {
      updateSettings({ serviceRunning: true });
    }
    const sample: NewsArticle = articles[0] || {
      id: `test-${Date.now()}`,
      title: 'ব্রেকিং নিউজ টেস্ট: আপনার বাংলা নিউজ টিকার সঠিকভাবে কাজ করছে',
      url: 'https://feeds.bbci.co.uk/bengali',
      sourceId: 'google_news_breaking',
      sourceName: 'Breaking Test',
      publishedAtMillis: Date.now(),
      publishedDisplay: 'Just now',
      breakingClassification: 'VERIFIED',
    };
    triggerBreakingDisplay(sample, true);
  };

  return (
    <div className="min-h-screen bg-[#090B10] text-slate-100">
      {/* Three-Zone Top Bar Contract */}
      <header className="sticky top-0 z-40 border-b border-slate-800/90 bg-[#090B10]/95 backdrop-blur">
        <div className="mx-auto flex max-w-[1280px] items-center justify-between gap-8 px-6 py-3.5">
          <a
            href="#dashboard"
            onClick={(e) => {
              e.preventDefault();
              setActiveTab('dashboard');
            }}
            className="text-base font-bold tracking-tight text-white whitespace-nowrap shrink-0"
          >
            Bengali Live News Ticker
          </a>

          <nav className="hidden md:flex items-center gap-6 text-sm font-medium">
            {(
              [
                { id: 'dashboard', label: 'Dashboard' },
                { id: 'headlines', label: 'Live Headlines' },
                { id: 'settings', label: 'Settings' },
                { id: 'android', label: 'Android Project' },
              ] as Array<{ id: NavTab; label: string }>
            ).map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveTab(item.id)}
                className={`whitespace-nowrap shrink-0 pb-0.5 transition-colors ${
                  activeTab === item.id
                    ? 'border-b-2 border-red-500 text-white'
                    : 'text-slate-400 hover:text-white'
                }`}
              >
                {item.label}
              </button>
            ))}
          </nav>

          <div className="flex items-center shrink-0">
            {apkMeta?.available && isSafeApkHref(apkMeta.downloadUrl) ? (
              <a
                href={isSafeApkHref(apkMeta.downloadUrl) ?? '/api/apk/download'}
                download={apkMeta.fileName}
                className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-xs font-semibold text-white hover:bg-red-500 transition-colors whitespace-nowrap shrink-0"
              >
                <Download className="h-3.5 w-3.5" />
                Download APK
              </a>
            ) : (
              <button
                type="button"
                onClick={() => setApkModalOpen(true)}
                className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-xs font-semibold text-white hover:bg-red-500 transition-colors whitespace-nowrap shrink-0"
              >
                <Download className="h-3.5 w-3.5" />
                Download APK
              </button>
            )}
          </div>
        </div>

        <div className="flex md:hidden items-center gap-4 overflow-x-auto border-t border-slate-800 px-4 py-2 text-xs font-medium">
          {(
            [
              { id: 'dashboard', label: 'Dashboard' },
              { id: 'headlines', label: 'Headlines' },
              { id: 'settings', label: 'Settings' },
              { id: 'android', label: 'Android Studio' },
            ] as Array<{ id: NavTab; label: string }>
          ).map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setActiveTab(item.id)}
              className={`whitespace-nowrap shrink-0 ${
                activeTab === item.id ? 'text-amber-300 font-semibold' : 'text-slate-400'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>
      </header>

      {/* Overlay Permission Prompt Modal */}
      {overlayPermissionModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-4">
          <div className="w-full max-w-md rounded-xl border border-slate-700 bg-[#11151E] p-5 shadow-2xl space-y-3">
            <h3 className="text-base font-semibold text-white">
              Display Over Other Apps Permission Required
            </h3>
            <p className="text-xs leading-relaxed text-slate-300">
              Android requires the <code className="text-amber-300">SYSTEM_ALERT_WINDOW</code> permission before floating the news ticker over WhatsApp, YouTube, Chrome, or other apps. When permission is unavailable, the ticker still works inside the main app.
            </p>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setOverlayPermissionModal(false)}
                className="rounded-lg border border-slate-700 px-3.5 py-2 text-xs font-medium text-slate-300 hover:bg-slate-800"
              >
                Keep In-App Only
              </button>
              <button
                type="button"
                onClick={() => {
                  updateSettings({ overlayPermissionGranted: true, floatOverOtherApps: true });
                  setOverlayPermissionModal(false);
                }}
                className="rounded-lg bg-red-600 px-3.5 py-2 text-xs font-semibold text-white hover:bg-red-500"
              >
                Grant Overlay Permission
              </button>
            </div>
          </div>
        </div>
      )}

      <main className="mx-auto max-w-[1280px] px-4 py-6 sm:px-6">
        {activeTab === 'dashboard' && (
          <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 items-start">
            <div className="lg:col-span-5">
              <FloatingTickerSimulator
                settings={settings}
                articles={articles}
                weather={weather}
                activeBreaking={activeBreaking}
                onUpdateSettings={updateSettings}
                onTriggerTestBreaking={handleTestBreaking}
              />
            </div>
            <div className="lg:col-span-7 space-y-6">
              <DashboardControls
                settings={settings}
                sources={sources}
                summaries={summaries}
                articles={articles}
                weather={weather}
                apkMeta={apkMeta}
                activeBreaking={activeBreaking}
                lastRefreshMillis={lastRefreshMillis}
                isRefreshing={isRefreshing}
                onUpdateSettings={updateSettings}
                onSelectTheme={handleSelectTheme}
                onToggleFloatOverOtherApps={handleToggleFloatOverOtherApps}
                onToggleSource={toggleSource}
                onManualRefresh={handleManualRefresh}
                onRefreshWeather={(city) => fetchWeather(city, undefined, true)}
                onRequestBrowserLocation={requestBrowserLocationAndWeather}
                onTriggerTestBreaking={handleTestBreaking}
                onOpenAndroidBuildGuide={() => setActiveTab('android')}
                onOpenApkModal={() => setApkModalOpen(true)}
              />
            </div>
          </div>
        )}

        {activeTab === 'headlines' && (
          <NewsFeedPanel articles={articles} loading={isRefreshing} />
        )}

        {activeTab === 'settings' && (
          <SettingsPanel
            settings={settings}
            sources={sources}
            onUpdateSettings={updateSettings}
            onToggleSource={toggleSource}
            onRefreshWeather={(city) => fetchWeather(city, undefined, true)}
          />
        )}

        {activeTab === 'android' && (
          <AndroidProjectViewer
            apkMeta={apkMeta}
            onOpenApkModal={() => setApkModalOpen(true)}
          />
        )}
      </main>

      <ApkDownloadModal
        open={apkModalOpen}
        apkMeta={apkMeta}
        adminToken={apkAdminToken}
        onSetAdminToken={setApkAdminToken}
        onApkUpdated={setApkMeta}
        onOpenAndroidTab={() => {
          setApkModalOpen(false);
          setActiveTab('android');
        }}
        onClose={() => setApkModalOpen(false)}
      />
    </div>
  );
}
