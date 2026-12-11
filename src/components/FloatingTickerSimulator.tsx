import React, { useRef, useState } from 'react';
import {
  GripVertical,
  Smartphone,
  RotateCw,
  Zap,
} from 'lucide-react';
import type { NewsArticle, TickerSettingsState, WeatherInfo } from '../types/news';

interface FloatingTickerSimulatorProps {
  settings: TickerSettingsState;
  articles: NewsArticle[];
  weather: WeatherInfo;
  activeBreaking: { article: NewsArticle; isTest: boolean; remainingSec: number } | null;
  onUpdateSettings: (patch: Partial<TickerSettingsState>) => void;
  onTriggerTestBreaking: () => void;
}

type SimulatedAppId = 'whatsapp' | 'youtube' | 'chrome' | 'facebook';

function hexToRgba(hex: string, alpha: number): string {
  const clean = hex.replace('#', '').trim();
  const full =
    clean.length === 3
      ? clean
          .split('')
          .map((c) => c + c)
          .join('')
      : clean;
  if (!/^[0-9a-fA-F]{6}$/.test(full)) {
    return `rgba(17, 24, 39, ${alpha})`;
  }
  const r = parseInt(full.slice(0, 2), 16);
  const g = parseInt(full.slice(2, 4), 16);
  const b = parseInt(full.slice(4, 6), 16);
  return `rgba(${r}, ${g}, ${b}, ${alpha})`;
}

const THEME_STYLES: Record<
  TickerSettingsState['theme'],
  {
    stops: [[number, number, number], [number, number, number], [number, number, number]];
    textColor: string;
    badgeBg: string;
    badgeText: string;
    borderRgb: string;
    glowRgb: string;
  }
> = {
  BREAKING_RED_YELLOW: {
    stops: [
      [153, 27, 27],
      [200, 30, 30],
      [127, 29, 29],
    ],
    textColor: '#FEF08A',
    badgeBg: '#FACC15',
    badgeText: '#7F1D1D',
    borderRgb: '253, 224, 71',
    glowRgb: '253, 224, 71',
  },
  LATEST_BLUE_WHITE: {
    stops: [
      [15, 41, 92],
      [29, 78, 216],
      [30, 58, 138],
    ],
    textColor: '#FFFFFF',
    badgeBg: '#0B1F47',
    badgeText: '#FFFFFF',
    borderRgb: '147, 197, 253',
    glowRgb: '147, 197, 253',
  },
  IMPORTANT_ORANGE_BLACK: {
    stops: [
      [234, 88, 12],
      [251, 146, 60],
      [249, 115, 22],
    ],
    textColor: '#09090B',
    badgeBg: '#09090B',
    badgeText: '#FDBA74',
    borderRgb: '254, 215, 170',
    glowRgb: '254, 215, 170',
  },
  GENERAL_PURPLE_WHITE: {
    stops: [
      [76, 29, 149],
      [126, 34, 206],
      [59, 7, 100],
    ],
    textColor: '#FFFFFF',
    badgeBg: '#2E1065',
    badgeText: '#FFFFFF',
    borderRgb: '216, 180, 254',
    glowRgb: '216, 180, 254',
  },
  CUSTOM: {
    stops: [
      [17, 24, 39],
      [31, 41, 55],
      [17, 24, 39],
    ],
    textColor: '#FFFFFF',
    badgeBg: '#1E293B',
    badgeText: '#FFFFFF',
    borderRgb: '148, 163, 184',
    glowRgb: '148, 163, 184',
  },
};

const SPEED_MULTIPLIER: Record<TickerSettingsState['speed'], number> = {
  VERY_SLOW: 2.35,
  SLOW: 1.55,
  NORMAL: 1.0,
  FAST: 0.65,
  VERY_FAST: 0.42,
};

export const FloatingTickerSimulator: React.FC<FloatingTickerSimulatorProps> = ({
  settings,
  articles,
  weather,
  activeBreaking,
  onUpdateSettings,
  onTriggerTestBreaking,
}) => {
  const [orientation, setOrientation] = useState<'portrait' | 'landscape'>('portrait');
  const [simulatedApp, setSimulatedApp] = useState<SimulatedAppId>('whatsapp');
  const [isDragging, setIsDragging] = useState(false);

  const screenRef = useRef<HTMLDivElement | null>(null);
  const dragStartRef = useRef<{ startY: number; startPercent: number }>({ startY: 0, startPercent: 6 });

  const minSafeTopPercent = orientation === 'portrait' ? 7 : 10;
  const maxSafeTopPercent = orientation === 'portrait' ? 84 : 78;

  const resolvedTopPercent = (() => {
    if (settings.position === 'TOP') return minSafeTopPercent;
    if (settings.position === 'MIDDLE') return 46;
    if (settings.position === 'BOTTOM') return maxSafeTopPercent;
    return Math.max(minSafeTopPercent, Math.min(maxSafeTopPercent, settings.customYPercent));
  })();

  const handlePointerDown = (e: React.PointerEvent) => {
    e.preventDefault();
    (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
    setIsDragging(true);
    dragStartRef.current = {
      startY: e.clientY,
      startPercent: resolvedTopPercent,
    };
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    if (!isDragging || !screenRef.current) return;
    const rect = screenRef.current.getBoundingClientRect();
    const deltaY = e.clientY - dragStartRef.current.startY;
    const deltaPercent = (deltaY / rect.height) * 100;
    const nextPercent = Math.max(
      minSafeTopPercent,
      Math.min(maxSafeTopPercent, dragStartRef.current.startPercent + deltaPercent)
    );
    onUpdateSettings({
      position: 'CUSTOM',
      customYPercent: Math.round(nextPercent),
    });
  };

  const handlePointerUp = () => {
    if (!isDragging) return;
    setIsDragging(false);
  };

  const themeCfg = THEME_STYLES[settings.theme];
  const bgOpacity = Math.max(0.15, Math.min(1, (settings.backgroundOpacityPercent ?? 94) / 100));
  const midOpacity = Math.min(1, bgOpacity + 0.02);
  const [s1, s2, s3] = themeCfg.stops;
  const barGradient =
    settings.theme === 'CUSTOM'
      ? `linear-gradient(110deg, ${hexToRgba(settings.customBgColor, bgOpacity)}, ${hexToRgba(settings.customBgColor, midOpacity)})`
      : `linear-gradient(110deg, rgba(${s1[0]},${s1[1]},${s1[2]},${bgOpacity}), rgba(${s2[0]},${s2[1]},${s2[2]},${midOpacity}), rgba(${s3[0]},${s3[1]},${s3[2]},${bgOpacity}))`;
  const borderColor = `rgba(${themeCfg.borderRgb}, ${(0.4 + 0.4 * bgOpacity).toFixed(2)})`;
  const glowShadow = `0 6px 18px rgba(0, 0, 0, ${(0.48 * bgOpacity).toFixed(2)}), 0 0 12px rgba(${themeCfg.glowRgb}, ${(0.28 * bgOpacity).toFixed(2)})`;
  const barTextColor =
    settings.theme === 'CUSTOM' ? settings.customTextColor : themeCfg.textColor;

  // Slim 34–40dp ticker heights (38dp default) with full vertical clearance for Bengali matras
  const heightClass =
    settings.tickerHeight === 'COMPACT'
      ? 'h-[34px]'
      : settings.tickerHeight === 'LARGE'
        ? 'h-[40px]'
        : 'h-[38px]';

  const fontSizeClass =
    settings.fontSize === 'SMALL'
      ? 'text-[12.5px]'
      : settings.fontSize === 'LARGE'
        ? 'text-[15.5px]'
        : 'text-[14px]';

  const baseSeconds = Math.max(26, Math.min(95, articles.length * 4));
  const marqueeDurationSec = Math.round(baseSeconds * SPEED_MULTIPLIER[settings.speed]);
  const visibleHeadlines = articles.slice(0, 20);

  const showFloatingOverlay =
    settings.serviceRunning &&
    settings.floatOverOtherApps &&
    settings.overlayPermissionGranted;

  // Temperature-only display (no city name, no icons)
  const tempLabel =
    weather.available && weather.temperatureCelsius !== null
      ? `${weather.temperatureCelsius}°C`
      : '';

  return (
    <section className="rounded-xl border border-slate-800 bg-[#11151E] p-5">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-base font-semibold text-slate-100">
            Interactive Floating Overlay Preview
          </h2>
          <p className="text-xs text-slate-400">
            Slim broadcast ribbon with 2-hour colour cycling, °C-only temperature, and smooth transitions.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex items-center gap-1 rounded-lg border border-slate-800 bg-[#090B10] p-1">
            {(['whatsapp', 'youtube', 'chrome', 'facebook'] as SimulatedAppId[]).map((appId) => (
              <button
                key={appId}
                type="button"
                onClick={() => setSimulatedApp(appId)}
                className={`rounded-md px-2.5 py-1 text-xs font-medium capitalize transition-colors whitespace-nowrap shrink-0 ${
                  simulatedApp === appId
                    ? 'bg-slate-800 text-white'
                    : 'text-slate-400 hover:text-slate-200'
                }`}
              >
                {appId}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={() => setOrientation((o) => (o === 'portrait' ? 'landscape' : 'portrait'))}
            className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#161B26] px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
          >
            <RotateCw className="h-3.5 w-3.5" />
            {orientation === 'portrait' ? 'Landscape' : 'Portrait'}
          </button>

          <button
            type="button"
            onClick={onTriggerTestBreaking}
            className="inline-flex items-center gap-1.5 rounded-lg border border-amber-400/50 bg-red-950/70 px-3 py-1.5 text-xs font-semibold text-amber-300 hover:bg-red-900/70 transition-colors whitespace-nowrap shrink-0"
          >
            <Zap className="h-3.5 w-3.5" />
            Test Highlight
          </button>
        </div>
      </div>

      {/* Simulated Android Device Screen */}
      <div className="flex justify-center py-2">
        <div
          ref={screenRef}
          className={`relative overflow-hidden rounded-[26px] border-4 border-slate-800 bg-[#0B0E14] shadow-2xl transition-all duration-200 ${
            orientation === 'portrait'
              ? 'h-[470px] w-full max-w-[360px]'
              : 'h-[310px] w-full max-w-[640px]'
          }`}
        >
          {/* Android Status Bar */}
          <div className="flex items-center justify-between bg-black/60 px-5 py-1.5 text-[11px] text-slate-300 font-mono-tabular">
            <span>23:32</span>
            <div className="flex items-center gap-2">
              <span>5G</span>
              <span>92%</span>
            </div>
          </div>

          {/* Simulated Host App Content underneath the overlay */}
          <SimulatedHostApp appId={simulatedApp} />

          {/* Full-Width Edge-to-Edge Slim Rounded Floating WindowManager Overlay (touch-passthrough) */}
          {showFloatingOverlay ? (
            <div
              style={{ top: `${resolvedTopPercent}%` }}
              className="pointer-events-none absolute left-0 right-0 z-30 w-full select-none transition-opacity duration-300"
            >
              <div
                style={{
                  backgroundImage: barGradient,
                  color: barTextColor,
                  borderColor,
                  boxShadow: activeBreaking
                    ? `${glowShadow}, 0 0 18px rgba(255,255,255,${(0.28 * bgOpacity).toFixed(2)})`
                    : glowShadow,
                }}
                className={`pointer-events-none relative flex w-full items-center gap-1.5 overflow-hidden rounded-[16px] border-[1.25px] px-2 backdrop-blur-md animate-broadcast-gradient transition-all duration-700 ease-in-out ${heightClass}`}
              >
                {/* Soft glass specular reflection (strictly behind text) */}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-x-0 top-0 z-0 h-1/2 bg-gradient-to-b from-white/20 via-white/5 to-transparent"
                />

                {/* Subtle diagonal animated shine sweep across the rounded box (strictly behind text) */}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-y-0 left-0 z-0 w-1/4 bg-gradient-to-r from-transparent via-white/20 to-transparent animate-ticker-shine"
                />

                {/* Compact Vertical Drag Handle (left) */}
                <button
                  type="button"
                  onPointerDown={handlePointerDown}
                  onPointerMove={handlePointerMove}
                  onPointerUp={handlePointerUp}
                  aria-label="Drag floating ticker vertically"
                  className="pointer-events-auto relative z-10 flex h-full shrink-0 cursor-ns-resize touch-none items-center px-0.5 opacity-80 hover:opacity-100"
                  title="Drag up or down"
                >
                  <GripVertical className="h-3.5 w-3.5" />
                </button>

                {/* Scrolling Bengali Marquee (non-clickable headlines, full matra clearance) */}
                <div className="relative z-10 flex flex-1 items-center overflow-hidden h-full">
                  {activeBreaking ? (
                    <div
                      key={activeBreaking.article.id}
                      className={`flex w-full items-center justify-between gap-2 truncate font-bengali font-semibold leading-normal tracking-[0.01em] animate-headline-highlight ${fontSizeClass}`}
                    >
                      <span className="truncate">{activeBreaking.article.title}</span>
                      <span className="shrink-0 font-mono-tabular text-[10px] bg-black/25 px-1.5 py-0.5 rounded-[8px]">
                        {activeBreaking.remainingSec}s
                      </span>
                    </div>
                  ) : visibleHeadlines.length === 0 ? (
                    <span className={`font-bengali opacity-90 truncate leading-normal ${fontSizeClass}`}>
                      বাংলা লাইভ সংবাদ লোড হচ্ছে...
                    </span>
                  ) : (
                    <div
                      key={visibleHeadlines[0]?.id}
                      className="w-full overflow-hidden whitespace-nowrap animate-headline-highlight"
                    >
                      <div
                        className="inline-flex items-center whitespace-nowrap"
                        style={{
                          animation: `ticker-marquee ${marqueeDurationSec}s linear infinite`,
                          animationPlayState: settings.isPaused ? 'paused' : 'running',
                        }}
                      >
                        {[0, 1].map((loopIdx) => (
                          <div key={loopIdx} className="inline-flex items-center">
                            {visibleHeadlines.map((item) => (
                              <span
                                key={`${loopIdx}-${item.id}`}
                                className={`inline-flex items-center gap-1.5 pr-6 font-bengali font-medium leading-normal tracking-[0.01em] ${fontSizeClass}`}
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
                    </div>
                  )}
                </div>

                {/* Compact Rounded Temperature-Only Badge (right side, no city name, no icons) */}
                {tempLabel && (
                  <div
                    style={{
                      backgroundColor: themeCfg.badgeBg,
                      color: themeCfg.badgeText,
                    }}
                    className="relative z-10 flex shrink-0 items-center justify-center rounded-[11px] px-2 py-0.5 text-[11px] font-bold leading-none whitespace-nowrap font-mono-tabular transition-colors duration-700"
                  >
                    {tempLabel}
                  </div>
                )}
              </div>
            </div>
          ) : (
            <div className="pointer-events-none absolute inset-x-4 top-12 z-20 rounded-lg border border-dashed border-slate-700 bg-slate-900/85 px-3 py-2.5 text-center text-xs text-slate-300">
              {!settings.serviceRunning
                ? 'Background ticker stopped'
                : !settings.floatOverOtherApps
                  ? 'FLOAT OVER OTHER APPS is OFF — Hidden over WhatsApp/YouTube/Chrome, active inside main app'
                  : 'Overlay permission needed — grant SYSTEM_ALERT_WINDOW to float over other apps'}
            </div>
          )}

          {/* Simulated Android Navigation Gesture Bar */}
          <div className="absolute bottom-2 left-1/2 h-1 w-24 -translate-x-1/2 rounded-full bg-slate-600/70" />
        </div>
      </div>
    </section>
  );
};

const SimulatedHostApp: React.FC<{ appId: SimulatedAppId }> = ({ appId }) => {
  if (appId === 'whatsapp') {
    return (
      <div className="flex h-full flex-col bg-[#0B141A] text-slate-200">
        <div className="flex items-center justify-between bg-[#1F2C34] px-4 py-3 text-sm font-semibold">
          <span>WhatsApp</span>
          <span className="text-xs text-slate-400">Chats</span>
        </div>
        <div className="space-y-3 p-3.5 text-xs">
          <div className="rounded-lg bg-[#1F2C34] p-2.5">
            <div className="font-semibold text-emerald-400">Kolkata News Group</div>
            <div className="mt-0.5 text-slate-300 font-bengali">
              আজকের গুরুত্বপূর্ণ খবরগুলো ওপরের সরু টিকারে দেখতে পাচ্ছি।
            </div>
          </div>
          <div className="ml-auto w-4/5 rounded-lg bg-[#005C4B] p-2.5 text-white">
            Slim ticker shows only °C and automatically changes colour theme every 2 hours.
          </div>
          <div className="rounded-lg bg-[#1F2C34] p-2.5">
            <div className="font-semibold text-sky-400">Anirban</div>
            <div className="mt-0.5 text-slate-300">
              Bengali fonts remain crisp and readable across all 4 themes.
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (appId === 'youtube') {
    return (
      <div className="flex h-full flex-col bg-[#0F0F0F] text-slate-200">
        <div className="flex h-40 items-center justify-center bg-gradient-to-br from-slate-800 to-slate-950 text-xs text-slate-400">
          <div className="flex flex-col items-center gap-2">
            <Smartphone className="h-7 w-7 text-red-500" />
            <span>YouTube Video Player Running</span>
          </div>
        </div>
        <div className="space-y-2 p-4 text-xs">
          <div className="text-sm font-semibold text-white">
            Kolkata Live City Walk &amp; Evening Commentary
          </div>
          <div className="text-slate-400">124K views · 2 hours ago</div>
          <div className="mt-3 rounded-lg bg-neutral-900 p-3 text-slate-300">
            The slim Bengali news ribbon occupies minimal screen height over video playback.
          </div>
        </div>
      </div>
    );
  }

  if (appId === 'chrome') {
    return (
      <div className="flex h-full flex-col bg-slate-900 text-slate-200">
        <div className="m-3 rounded-full bg-slate-800 px-3.5 py-2 text-xs text-slate-300">
          https://bengali.abplive.com
        </div>
        <div className="space-y-2.5 px-4 text-xs">
          <div className="h-4 w-3/4 rounded bg-slate-800" />
          <div className="h-3 w-full rounded bg-slate-800/70" />
          <div className="h-3 w-5/6 rounded bg-slate-800/70" />
          <div className="mt-4 rounded-lg border border-slate-800 bg-slate-950/60 p-3 text-slate-400">
            Scrolling headlines stay strictly non-clickable so accidental taps never open unwanted pages.
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col bg-[#18191A] text-slate-200">
      <div className="border-b border-slate-800 px-4 py-3 text-sm font-bold text-blue-500">
        facebook
      </div>
      <div className="space-y-3 p-3.5 text-xs">
        <div className="rounded-lg bg-[#242526] p-3">
          <div className="font-semibold text-slate-100">West Bengal Updates</div>
          <div className="mt-1 text-slate-400">
            Overlay stays hidden when Float Over Other Apps is OFF, while the in-app ticker keeps running.
          </div>
        </div>
      </div>
    </div>
  );
};
