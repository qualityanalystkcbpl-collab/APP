import React from 'react';
import {
  Play,
  Square,
  Pause,
  Zap,
  RefreshCw,
  ShieldAlert,
  MapPin,
  Download,
  Terminal,
  ShieldCheck,
  Upload,
} from 'lucide-react';
import { isSafeApkHref } from './ApkDownloadModal';
import type {
  ApkReleaseMetadata,
  FeedSummary,
  FontSizeId,
  NewsArticle,
  NewsSourceConfig,
  TickerHeightId,
  TickerPositionId,
  TickerSettingsState,
  TickerSpeedId,
  TickerThemeId,
  WeatherInfo,
} from '../types/news';

interface DashboardControlsProps {
  settings: TickerSettingsState;
  sources: NewsSourceConfig[];
  summaries: FeedSummary[];
  articles: NewsArticle[];
  weather: WeatherInfo;
  apkMeta: ApkReleaseMetadata | null;
  activeBreaking: { article: NewsArticle; isTest: boolean; remainingSec: number } | null;
  lastRefreshMillis: number;
  isRefreshing: boolean;
  onUpdateSettings: (patch: Partial<TickerSettingsState>) => void;
  onSelectTheme: (theme: TickerThemeId) => void;
  onToggleFloatOverOtherApps: (enabled: boolean) => void;
  onToggleSource: (sourceId: string) => void;
  onManualRefresh: () => void;
  onRefreshWeather: (manualCity: string) => void;
  onRequestBrowserLocation: () => void;
  onTriggerTestBreaking: () => void;
  onOpenAndroidBuildGuide: () => void;
  onOpenApkModal: () => void;
}

const CYCLIC_THEME_OPTIONS: Array<{ id: TickerThemeId; label: string; swatch: string }> = [
  { id: 'BREAKING_RED_YELLOW', label: 'Red + Yellow', swatch: 'bg-red-600' },
  { id: 'LATEST_BLUE_WHITE', label: 'Blue + White', swatch: 'bg-blue-600' },
  { id: 'IMPORTANT_ORANGE_BLACK', label: 'Orange + Black', swatch: 'bg-orange-500' },
  { id: 'GENERAL_PURPLE_WHITE', label: 'Purple + White', swatch: 'bg-purple-700' },
];

const SPEED_OPTIONS: Array<{ id: TickerSpeedId; label: string; mult: number }> = [
  { id: 'VERY_SLOW', label: 'Very Slow', mult: 2.35 },
  { id: 'SLOW', label: 'Slow', mult: 1.55 },
  { id: 'NORMAL', label: 'Normal', mult: 1.0 },
  { id: 'FAST', label: 'Fast', mult: 0.65 },
  { id: 'VERY_FAST', label: 'Very Fast', mult: 0.42 },
];

const PRESET_CITIES = [
  'Kolkata',
  'Howrah',
  'Siliguri',
  'Durgapur',
  'Asansol',
  'Kharagpur',
  'Dhaka',
  'New Delhi',
  'Mumbai',
  'Bengaluru',
];

export const DashboardControls: React.FC<DashboardControlsProps> = ({
  settings,
  sources,
  summaries,
  articles,
  weather,
  apkMeta,
  activeBreaking,
  lastRefreshMillis,
  isRefreshing,
  onUpdateSettings,
  onSelectTheme,
  onToggleFloatOverOtherApps,
  onToggleSource,
  onManualRefresh,
  onRefreshWeather,
  onRequestBrowserLocation,
  onTriggerTestBreaking,
  onOpenAndroidBuildGuide,
  onOpenApkModal,
}) => {
  const safeApkHref = isSafeApkHref(apkMeta?.downloadUrl);
  const formatApkSize = (bytes: number | null) => {
    if (!bytes || bytes <= 0) return 'Pending build';
    return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
  };

  const formatBuildDate = (ms: number | null) => {
    if (!ms || ms <= 0) return 'Pending build';
    return new Date(ms).toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  };
  const refreshLabel =
    lastRefreshMillis > 0
      ? new Date(lastRefreshMillis).toLocaleTimeString('en-IN', {
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit',
        })
      : 'Never';

  const nextThemeLabel =
    settings.nextThemeChangeAtMillis > 0
      ? new Date(settings.nextThemeChangeAtMillis).toLocaleTimeString('en-IN', {
          hour: '2-digit',
          minute: '2-digit',
        })
      : 'In 2 hours';

  // Temperature-only display (no city name, no weather icons)
  const tempLabel =
    weather.available && weather.temperatureCelsius !== null
      ? `${weather.temperatureCelsius}°C`
      : '';

  const baseSeconds = Math.max(26, Math.min(95, articles.length * 4));
  const speedMult = SPEED_OPTIONS.find((s) => s.id === settings.speed)?.mult ?? 2.35;
  const marqueeDurationSec = Math.round(baseSeconds * speedMult);

  const bgOpacity = Math.max(0.15, Math.min(1, (settings.backgroundOpacityPercent ?? 94) / 100));
  const midOpacity = Math.min(1, bgOpacity + 0.02);
  const customRgba = (() => {
    const clean = settings.customBgColor.replace('#', '').trim();
    const full =
      clean.length === 3
        ? clean
            .split('')
            .map((c) => c + c)
            .join('')
        : clean;
    if (!/^[0-9a-fA-F]{6}$/.test(full)) return `rgba(17,24,39,${bgOpacity})`;
    const r = parseInt(full.slice(0, 2), 16);
    const g = parseInt(full.slice(2, 4), 16);
    const b = parseInt(full.slice(4, 6), 16);
    return `rgba(${r},${g},${b},${bgOpacity})`;
  })();

  const inAppTheme = (() => {
    switch (settings.theme) {
      case 'LATEST_BLUE_WHITE':
        return {
          gradient: `linear-gradient(110deg, rgba(15,41,92,${bgOpacity}), rgba(29,78,216,${midOpacity}), rgba(30,58,138,${bgOpacity}))`,
          fg: '#FFFFFF',
          badgeBg: '#0B1F47',
          badgeFg: '#FFFFFF',
          border: `rgba(147, 197, 253, ${(0.38 + 0.34 * bgOpacity).toFixed(2)})`,
          shadow: `0 6px 16px rgba(0,0,0,${(0.4 * bgOpacity).toFixed(2)}), 0 0 10px rgba(147,197,253,${(0.22 * bgOpacity).toFixed(2)})`,
        };
      case 'IMPORTANT_ORANGE_BLACK':
        return {
          gradient: `linear-gradient(110deg, rgba(234,88,12,${bgOpacity}), rgba(251,146,60,${midOpacity}), rgba(249,115,22,${bgOpacity}))`,
          fg: '#09090B',
          badgeBg: '#09090B',
          badgeFg: '#FDBA74',
          border: `rgba(254, 215, 170, ${(0.4 + 0.38 * bgOpacity).toFixed(2)})`,
          shadow: `0 6px 16px rgba(0,0,0,${(0.36 * bgOpacity).toFixed(2)}), 0 0 10px rgba(254,215,170,${(0.25 * bgOpacity).toFixed(2)})`,
        };
      case 'GENERAL_PURPLE_WHITE':
        return {
          gradient: `linear-gradient(110deg, rgba(76,29,149,${bgOpacity}), rgba(126,34,206,${midOpacity}), rgba(59,7,100,${bgOpacity}))`,
          fg: '#FFFFFF',
          badgeBg: '#2E1065',
          badgeFg: '#FFFFFF',
          border: `rgba(216, 180, 254, ${(0.38 + 0.34 * bgOpacity).toFixed(2)})`,
          shadow: `0 6px 16px rgba(0,0,0,${(0.4 * bgOpacity).toFixed(2)}), 0 0 10px rgba(216,180,254,${(0.22 * bgOpacity).toFixed(2)})`,
        };
      case 'CUSTOM':
        return {
          gradient: `linear-gradient(110deg, ${customRgba}, ${customRgba})`,
          fg: settings.customTextColor,
          badgeBg: '#1E293B',
          badgeFg: settings.customTextColor,
          border: `rgba(148, 163, 184, ${(0.35 + 0.25 * bgOpacity).toFixed(2)})`,
          shadow: `0 6px 16px rgba(0,0,0,${(0.4 * bgOpacity).toFixed(2)})`,
        };
      default:
        return {
          gradient: `linear-gradient(110deg, rgba(153,27,27,${bgOpacity}), rgba(200,30,30,${midOpacity}), rgba(127,29,29,${bgOpacity}))`,
          fg: '#FEF08A',
          badgeBg: '#FACC15',
          badgeFg: '#7F1D1D',
          border: `rgba(253, 224, 71, ${(0.38 + 0.34 * bgOpacity).toFixed(2)})`,
          shadow: `0 6px 16px rgba(0,0,0,${(0.4 * bgOpacity).toFixed(2)}), 0 0 10px rgba(253,224,71,${(0.22 * bgOpacity).toFixed(2)})`,
        };
    }
  })();

  const inAppHeight =
    settings.tickerHeight === 'COMPACT'
      ? 'h-[34px]'
      : settings.tickerHeight === 'LARGE'
        ? 'h-[40px]'
        : 'h-[38px]';

  return (
    <div className="space-y-5">
      {/* Slim Rounded Embedded Internal Main-Screen News Ticker */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-3">
        <div className="mb-2 flex items-center justify-between text-xs text-slate-400">
          <span className="font-medium text-slate-200">In-App Live Bengali Ticker</span>
          <span>
            {settings.floatOverOtherApps
              ? 'Active inside app (floats over home & other apps when minimized)'
              : 'Overlay OFF — visible inside app only'}
          </span>
        </div>
        <div
          style={{
            backgroundImage: inAppTheme.gradient,
            color: inAppTheme.fg,
            borderColor: inAppTheme.border,
            boxShadow: inAppTheme.shadow,
          }}
          className={`relative flex w-full items-center gap-2 overflow-hidden rounded-[16px] border-[1.25px] px-2.5 backdrop-blur-md animate-broadcast-gradient transition-all duration-700 ease-in-out ${inAppHeight}`}
        >
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-x-0 top-0 z-0 h-1/2 bg-gradient-to-b from-white/20 via-white/5 to-transparent"
          />
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-y-0 left-0 z-0 w-1/4 bg-gradient-to-r from-transparent via-white/20 to-transparent animate-ticker-shine"
          />

          <div className="relative z-10 flex-1 overflow-hidden whitespace-nowrap select-none">
            {activeBreaking ? (
              <span
                key={activeBreaking.article.id}
                className="font-bengali text-sm font-semibold leading-normal tracking-[0.01em] animate-headline-highlight"
              >
                {activeBreaking.article.title}
              </span>
            ) : articles.length === 0 ? (
              <span className="font-bengali text-sm opacity-85">বাংলা লাইভ সংবাদ লোড হচ্ছে...</span>
            ) : (
              <div
                className="inline-flex items-center whitespace-nowrap"
                style={{
                  animation: `ticker-marquee ${marqueeDurationSec}s linear infinite`,
                  animationPlayState: settings.isPaused ? 'paused' : 'running',
                }}
              >
                {[0, 1].map((loopIdx) => (
                  <div key={loopIdx} className="inline-flex items-center">
                    {articles.slice(0, 20).map((item) => (
                      <span
                        key={`inapp-${loopIdx}-${item.id}`}
                        className="inline-flex items-center gap-1.5 pr-6 font-bengali text-[14px] font-medium leading-normal tracking-[0.01em]"
                      >
                        <span>{item.title}</span>
                        <span aria-hidden="true" className="pl-3 opacity-50">
                          •
                        </span>
                      </span>
                    ))}
                  </div>
                ))}
              </div>
            )}
          </div>

          {tempLabel && (
            <div
              style={{
                backgroundColor: inAppTheme.badgeBg,
                color: inAppTheme.badgeFg,
              }}
              className="relative z-10 flex shrink-0 items-center justify-center rounded-[11px] px-2 py-0.5 text-[11px] font-bold leading-none font-mono-tabular whitespace-nowrap transition-colors duration-700"
            >
              {tempLabel}
            </div>
          )}
        </div>
      </div>

      {/* Prominent Signed Release APK Card */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2 text-xs text-slate-400 font-mono-tabular">
              <span className="font-semibold text-emerald-400">
                {apkMeta?.available ? 'Signed Release APK Ready' : 'Release Build Pipeline Ready'}
              </span>
              <span aria-hidden="true">·</span>
              <span>v{apkMeta?.versionName ?? '1.1.0'} (Build {apkMeta?.versionCode ?? 2})</span>
              <span aria-hidden="true">·</span>
              <span>{apkMeta?.applicationId ?? 'com.bengalilivenews.ticker'}</span>
            </div>
            <h2 className="text-base font-semibold text-white">
              Android Release Package
            </h2>
            <p className="text-xs text-slate-300 leading-relaxed">
              {apkMeta?.available
                ? 'Signed with release keystore for seamless in-place upgrades over previous installations.'
                : 'Click DOWNLOAD APK to build the signed APK from the Android Studio ZIP (or GitHub Actions) or publish a compiled .apk right here.'}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2 shrink-0">
            {apkMeta?.available && safeApkHref ? (
              <>
                <a
                  href={safeApkHref}
                  download={apkMeta.fileName}
                  className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-xs font-bold text-white hover:bg-red-500 transition-colors whitespace-nowrap shrink-0"
                >
                  <Download className="h-4 w-4" />
                  DOWNLOAD APK
                </a>
                <button
                  type="button"
                  onClick={onOpenApkModal}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#161B26] px-3 py-2.5 text-xs font-semibold text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
                >
                  <Upload className="h-3.5 w-3.5 text-emerald-400" />
                  Manage APK
                </button>
              </>
            ) : (
              <>
                <button
                  type="button"
                  onClick={onOpenApkModal}
                  className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-xs font-bold text-white hover:bg-red-500 transition-colors whitespace-nowrap shrink-0"
                >
                  <Download className="h-4 w-4" />
                  DOWNLOAD APK
                </button>
                <a
                  href="/api/android-project/download"
                  className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-[#161B26] px-3.5 py-2.5 text-xs font-semibold text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
                >
                  <Download className="h-4 w-4 text-amber-300" />
                  Android Studio ZIP
                </a>
                <button
                  type="button"
                  onClick={onOpenAndroidBuildGuide}
                  className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-[#161B26] px-3.5 py-2.5 text-xs font-semibold text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
                >
                  <Terminal className="h-4 w-4 text-amber-300" />
                  APK Build Guide
                </button>
              </>
            )}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3 border-t border-slate-800 pt-3 text-xs sm:grid-cols-4">
          <div>
            <div className="text-slate-400">APK Version</div>
            <div className="mt-0.5 font-mono-tabular font-semibold text-slate-100">
              v{apkMeta?.versionName ?? '1.1.0'} ({apkMeta?.versionCode ?? 2})
            </div>
          </div>
          <div>
            <div className="text-slate-400">File Size</div>
            <div className="mt-0.5 font-mono-tabular font-semibold text-slate-100">
              {formatApkSize(apkMeta?.sizeBytes ?? null)}
            </div>
          </div>
          <div>
            <div className="text-slate-400">Build Date</div>
            <div className="mt-0.5 font-mono-tabular font-semibold text-slate-100">
              {formatBuildDate(apkMeta?.builtAtMillis ?? null)}
            </div>
          </div>
          <div>
            <div className="text-slate-400">Release Signing</div>
            <div className="mt-0.5 inline-flex items-center gap-1 font-semibold text-emerald-400">
              <ShieldCheck className="h-3.5 w-3.5" />
              {apkMeta?.signedRelease ? 'Verified Keystore' : 'External Keystore Config'}
            </div>
          </div>
        </div>
      </div>

      {/* Prominent FLOAT OVER OTHER APPS ON/OFF Toggle */}
      <div
        className={`rounded-xl border p-5 transition-colors ${
          settings.floatOverOtherApps
            ? 'border-red-600/70 bg-[#151218]'
            : 'border-slate-800 bg-[#11151E]'
        }`}
      >
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="max-w-lg">
            <div className="text-sm font-bold text-white">FLOAT OVER OTHER APPS</div>
            <p className="mt-0.5 text-xs text-slate-300">
              {settings.floatOverOtherApps
                ? 'ON — Ticker floats over WhatsApp, Facebook, YouTube, Chrome and other apps. Vertical drag enabled.'
                : 'OFF — Floating overlay is completely disabled over other apps. News ticker stays active inside this app.'}
            </p>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => onToggleFloatOverOtherApps(!settings.floatOverOtherApps)}
              className={`rounded-lg px-4 py-2 text-xs font-bold transition-colors whitespace-nowrap ${
                settings.floatOverOtherApps
                  ? 'bg-red-600 text-white hover:bg-red-500'
                  : 'bg-slate-700 text-slate-200 hover:bg-slate-600'
              }`}
            >
              {settings.floatOverOtherApps ? 'ON' : 'OFF'}
            </button>
          </div>
        </div>

        <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-slate-800/80 pt-3 text-xs">
          <span className="text-slate-400">
            Android Overlay Permission (<code className="text-slate-300">SYSTEM_ALERT_WINDOW</code>):{' '}
            <strong className={settings.overlayPermissionGranted ? 'text-emerald-400' : 'text-amber-300'}>
              {settings.overlayPermissionGranted ? 'Granted' : 'Denied'}
            </strong>
          </span>
          <button
            type="button"
            onClick={() =>
              onUpdateSettings({ overlayPermissionGranted: !settings.overlayPermissionGranted })
            }
            className="text-xs font-medium text-amber-300 hover:underline"
          >
            {settings.overlayPermissionGranted
              ? 'Simulate Permission Revoked'
              : 'Grant Overlay Permission'}
          </button>
        </div>
      </div>

      {/* Service Status & Dashboard Playback Controls */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2 text-xs font-semibold">
              <span className={settings.serviceRunning ? 'text-emerald-400' : 'text-slate-400'}>
                {settings.serviceRunning ? 'SERVICE RUNNING' : 'SERVICE STOPPED'}
              </span>
              <span className="text-slate-600">·</span>
              <span className="text-slate-400 font-mono-tabular">
                Last refresh: {refreshLabel}
              </span>
              <span className="text-slate-600">·</span>
              <span className="text-amber-300 font-mono-tabular">
                {articles.length} headlines
              </span>
            </div>
            <h2 className="mt-1 text-base font-semibold text-white">
              Your Bengali News Always On Screen (Auto-refreshes every{' '}
              {settings.refreshIntervalMinutes < 60
                ? `${settings.refreshIntervalMinutes} minutes`
                : `${settings.refreshIntervalMinutes / 60} hour${settings.refreshIntervalMinutes >= 120 ? 's' : ''}`})
            </h2>
            <div className="mt-2 inline-flex rounded-lg p-[1.5px] animate-credit-border">
              <div className="rounded-[7px] bg-[#0B0F17] px-3 py-1">
                <span className="text-[11px] font-extrabold tracking-wider animate-credit-text">
                  APP CREDIT BY KALYAN SARKAR
                </span>
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={onManualRefresh}
            disabled={isRefreshing}
            className="inline-flex items-center gap-2 rounded-lg border border-slate-700 bg-[#161B26] px-3.5 py-2 text-xs font-medium text-slate-200 hover:bg-slate-800 disabled:opacity-60 transition-colors whitespace-nowrap shrink-0"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${isRefreshing ? 'animate-spin' : ''}`} />
            {isRefreshing ? 'Refreshing...' : 'Refresh Now'}
          </button>
        </div>

        <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
          <button
            type="button"
            onClick={() => onUpdateSettings({ serviceRunning: !settings.serviceRunning })}
            className={`inline-flex items-center justify-center gap-2 rounded-lg px-4 py-2.5 text-xs font-bold transition-colors whitespace-nowrap ${
              settings.serviceRunning
                ? 'bg-slate-700 text-white hover:bg-slate-600'
                : 'bg-red-600 text-white hover:bg-red-500'
            }`}
          >
            {settings.serviceRunning ? (
              <>
                <Square className="h-3.5 w-3.5" />
                STOP NEWS TICKER
              </>
            ) : (
              <>
                <Play className="h-3.5 w-3.5" />
                START NEWS TICKER
              </>
            )}
          </button>

          <button
            type="button"
            onClick={() => onUpdateSettings({ isPaused: !settings.isPaused })}
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-slate-700 bg-[#161B26] px-4 py-2.5 text-xs font-semibold text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap"
          >
            {settings.isPaused ? (
              <>
                <Play className="h-3.5 w-3.5" />
                RESUME SCROLLING
              </>
            ) : (
              <>
                <Pause className="h-3.5 w-3.5" />
                PAUSE SCROLLING
              </>
            )}
          </button>

          <button
            type="button"
            onClick={onTriggerTestBreaking}
            className="inline-flex items-center justify-center gap-2 rounded-lg border border-amber-400/50 bg-red-950/60 px-4 py-2.5 text-xs font-bold text-amber-300 hover:bg-red-900/60 transition-colors whitespace-nowrap"
          >
            <Zap className="h-3.5 w-3.5" />
            TEST HIGHLIGHT ANIMATION
          </button>
        </div>
      </div>

      {/* Weather / Location Source Card (ticker renders ONLY °C) */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex items-center gap-2 text-sm font-semibold text-white">
            <MapPin className="h-4 w-4 text-amber-300" />
            <span>Temperature Location (Ticker displays °C only)</span>
          </div>
          <div className="text-xs font-mono-tabular text-amber-300">
            {tempLabel || 'Unavailable'}
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={onRequestBrowserLocation}
            className="rounded-lg border border-slate-700 bg-[#161B26] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800 transition-colors"
          >
            Auto-Detect Location
          </button>
          <select
            value={settings.manualCityName}
            onChange={(e) => {
              const city = e.target.value;
              onUpdateSettings({ manualCityName: city });
              onRefreshWeather(city);
            }}
            aria-label="Select city for temperature"
            className="rounded-lg border border-slate-700 bg-[#090B10] px-3 py-1.5 text-xs text-slate-200 focus:border-red-500 focus:outline-none"
          >
            <option value="">Auto-detected Location</option>
            {PRESET_CITIES.map((city) => (
              <option key={city} value={city}>
                {city}
              </option>
            ))}
          </select>
          <span className="text-xs text-slate-400">
            City name is hidden on the ticker bar to give headlines maximum width.
          </span>
        </div>
      </div>

      {/* Quick Toggles & Appearance Matrix */}
      <div className="grid grid-cols-1 gap-5 md:grid-cols-2">
        <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-4">
          <h3 className="text-sm font-semibold text-slate-100">
            Service Behaviour &amp; Position
          </h3>

          <label className="flex items-center justify-between gap-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">Auto Theme Cycle (Every 2 Hours)</div>
              <div className="text-xs text-slate-400">
                {settings.autoThemeRotateEnabled
                  ? `Cycles 4 accessible themes · Next change: ${nextThemeLabel}`
                  : 'Paused — stays on currently selected theme'}
              </div>
            </div>
            <input
              type="checkbox"
              checked={settings.autoThemeRotateEnabled}
              onChange={(e) => onUpdateSettings({ autoThemeRotateEnabled: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>

          <label className="flex items-center justify-between gap-3 border-t border-slate-800 pt-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">Breaking News Highlight</div>
              <div className="text-xs text-slate-400">
                Smoothly highlights new candidates for {settings.breakingDurationSeconds}s
              </div>
            </div>
            <input
              type="checkbox"
              checked={settings.breakingNewsEnabled}
              onChange={(e) => onUpdateSettings({ breakingNewsEnabled: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>

          <label className="flex items-center justify-between gap-3 border-t border-slate-800 pt-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">Auto Start After Reboot</div>
              <div className="text-xs text-slate-400">
                BootReceiver restores saved position, theme schedule, speed, and overlay state
              </div>
            </div>
            <input
              type="checkbox"
              checked={settings.autoStartAfterReboot}
              onChange={(e) => onUpdateSettings({ autoStartAfterReboot: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>

          <div className="border-t border-slate-800 pt-3">
            <div className="mb-2 text-xs font-medium text-slate-300">Floating Bar Position</div>
            <div className="flex flex-wrap gap-1.5">
              {(['TOP', 'MIDDLE', 'BOTTOM'] as TickerPositionId[]).map((pos) => (
                <button
                  key={pos}
                  type="button"
                  onClick={() => onUpdateSettings({ position: pos })}
                  className={`rounded-lg px-3 py-1.5 text-xs font-medium transition-colors ${
                    settings.position === pos
                      ? 'bg-red-600 text-white'
                      : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                  }`}
                >
                  {pos === 'TOP' ? 'Top' : pos === 'MIDDLE' ? 'Middle' : 'Bottom'}
                </button>
              ))}
              {settings.position === 'CUSTOM' && (
                <span className="px-2 py-1.5 text-xs text-amber-300 font-mono-tabular">
                  Dragged ({settings.customYPercent}%)
                </span>
              )}
            </div>
          </div>
        </div>

        {/* 4 Accessible Themes, 5 Speeds (Very Slow first), Font Size, Slim Height */}
        <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-4">
          <h3 className="text-sm font-semibold text-slate-100">
            Broadcast Ticker Styling
          </h3>

          <div>
            <div className="mb-2 text-xs font-medium text-slate-300">
              Colour Theme (High-Contrast Readability)
            </div>
            <div className="flex flex-wrap gap-1.5">
              {CYCLIC_THEME_OPTIONS.map((t) => (
                <button
                  key={t.id}
                  type="button"
                  onClick={() => onSelectTheme(t.id)}
                  className={`inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-medium transition-colors ${
                    settings.theme === t.id
                      ? 'border border-amber-400 bg-slate-800 text-amber-200'
                      : 'border border-slate-800 bg-[#161B26] text-slate-300 hover:bg-slate-800'
                  }`}
                >
                  <span className={`h-2.5 w-2.5 rounded-full ${t.swatch}`} />
                  <span>{t.label}</span>
                </button>
              ))}
            </div>
          </div>

          <div className="border-t border-slate-800 pt-3">
            <div className="mb-1.5 text-xs text-slate-400">Scrolling Speed (Immediate)</div>
            <div className="flex flex-wrap gap-1.5">
              {SPEED_OPTIONS.map((sp) => (
                <button
                  key={sp.id}
                  type="button"
                  onClick={() => onUpdateSettings({ speed: sp.id })}
                  className={`rounded px-2.5 py-1 text-xs font-medium transition-colors ${
                    settings.speed === sp.id
                      ? 'bg-red-600/30 text-amber-300 border border-red-500/60'
                      : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                  }`}
                >
                  {sp.label}
                </button>
              ))}
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 border-t border-slate-800 pt-3">
            <div>
              <div className="mb-1.5 text-xs text-slate-400">Text Size</div>
              <div className="flex flex-wrap gap-1">
                {(['SMALL', 'MEDIUM', 'LARGE'] as FontSizeId[]).map((fs) => (
                  <button
                    key={fs}
                    type="button"
                    onClick={() => onUpdateSettings({ fontSize: fs })}
                    className={`rounded px-2.5 py-1 text-xs font-medium ${
                      settings.fontSize === fs
                        ? 'bg-red-600/30 text-amber-300 border border-red-500/60'
                        : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                    }`}
                  >
                    {fs === 'SMALL' ? 'Small' : fs === 'MEDIUM' ? 'Medium' : 'Large'}
                  </button>
                ))}
              </div>
            </div>

            <div>
              <div className="mb-1.5 text-xs text-slate-400">Slim Ticker Height</div>
              <div className="flex flex-wrap gap-1">
                {(['COMPACT', 'NORMAL', 'LARGE'] as TickerHeightId[]).map((th) => (
                  <button
                    key={th}
                    type="button"
                    onClick={() => onUpdateSettings({ tickerHeight: th })}
                    className={`rounded px-2.5 py-1 text-xs font-medium ${
                      settings.tickerHeight === th
                        ? 'bg-red-600/30 text-amber-300 border border-red-500/60'
                        : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                    }`}
                  >
                    {th === 'COMPACT' ? 'Compact (34dp)' : th === 'NORMAL' ? 'Normal (38dp)' : 'Large (40dp)'}
                  </button>
                ))}
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* RSS Sources Selection & Live Feed Health */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5">
        <div className="mb-3 flex items-center justify-between">
          <h3 className="text-sm font-semibold text-slate-100">
            Select Bengali News RSS Sources ({settings.enabledSourceIds.length}/{sources.length} enabled)
          </h3>
          <span className="text-xs text-slate-400">
            Auto-refreshes every {settings.refreshIntervalMinutes / 60} hours
          </span>
        </div>

        <div className="divide-y divide-slate-800/80">
          {sources.map((src) => {
            const enabled = settings.enabledSourceIds.includes(src.id);
            const summary = summaries.find((s) => s.sourceId === src.id);
            return (
              <label
                key={src.id}
                className="flex flex-wrap items-center justify-between gap-3 py-2.5 cursor-pointer"
              >
                <div className="flex items-center gap-3">
                  <input
                    type="checkbox"
                    checked={enabled}
                    onChange={() => onToggleSource(src.id)}
                    className="h-4 w-4 accent-red-600"
                  />
                  <div>
                    <div className="flex items-center gap-2 text-sm font-medium text-slate-200">
                      <span>{src.displayName}</span>
                      <span className="text-slate-500">·</span>
                      <span className="font-bengali text-slate-300">{src.bengaliName}</span>
                      {src.isBreakingCandidateFeed && (
                        <>
                          <span className="text-slate-500">·</span>
                          <span className="text-xs font-medium text-amber-300">
                            Breaking Candidate Feed
                          </span>
                        </>
                      )}
                    </div>
                    <div className="text-xs text-slate-500 truncate max-w-md">{src.feedUrl}</div>
                  </div>
                </div>

                <div className="text-xs font-mono-tabular">
                  {!enabled ? (
                    <span className="text-slate-500">Disabled</span>
                  ) : summary ? (
                    summary.success ? (
                      <span className="text-emerald-400">
                        {summary.itemCount} items{summary.fromCache ? ' (cached)' : ''}
                      </span>
                    ) : (
                      <span className="text-amber-400">{summary.errorMessage || 'Unavailable'}</span>
                    )
                  ) : (
                    <span className="text-slate-400">Waiting...</span>
                  )}
                </div>
              </label>
            );
          })}
        </div>
      </div>

      {/* Android Force-Stop & OEM Battery Transparency Notice */}
      <div className="rounded-xl border border-slate-800 bg-[#141925] p-4">
        <div className="flex items-start gap-3">
          <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0 text-amber-400" />
          <div className="text-xs leading-relaxed text-slate-300">
            <span className="font-semibold text-slate-100">Android Background &amp; Upgrade Notice:</span>{' '}
            Feeds, weather, and colour theme transitions run on independent 2-hour schedules. All preferences and cached news are preserved across future app updates (1.1.0 → 1.2.0 → 2.0.0) as long as the package name and signing key remain unchanged.
          </div>
        </div>
      </div>
    </div>
  );
};
