import React, { useState } from 'react';
import type {
  FontSizeId,
  NewsSourceConfig,
  TickerHeightId,
  TickerSettingsState,
  TickerSpeedId,
} from '../types/news';

interface SettingsPanelProps {
  settings: TickerSettingsState;
  sources: NewsSourceConfig[];
  onUpdateSettings: (patch: Partial<TickerSettingsState>) => void;
  onToggleSource: (sourceId: string) => void;
  onRefreshWeather: (manualCity: string) => void;
}

const PRESET_BG = ['#111827', '#B91C1C', '#1D4ED8', '#EA580C', '#581C87', '#064E3B'];
const PRESET_TEXT = ['#FFFFFF', '#FEF08A', '#09090B', '#E2E8F0'];

const SPEED_OPTIONS: Array<{ id: TickerSpeedId; label: string }> = [
  { id: 'VERY_SLOW', label: 'Very Slow' },
  { id: 'SLOW', label: 'Slow' },
  { id: 'NORMAL', label: 'Normal' },
  { id: 'FAST', label: 'Fast' },
  { id: 'VERY_FAST', label: 'Very Fast' },
];

export const SettingsPanel: React.FC<SettingsPanelProps> = ({
  settings,
  sources,
  onUpdateSettings,
  onToggleSource,
  onRefreshWeather,
}) => {
  const [cityInput, setCityInput] = useState(settings.manualCityName);

  return (
    <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
      {/* 1, 2, 3: Speed (Very Slow first), Font Size, Slim Ticker Height */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-5">
        <h2 className="text-base font-semibold text-white">Display &amp; Playback Preferences</h2>

        <div>
          <label className="mb-2 block text-xs font-medium text-slate-300">
            1. Scrolling Speed (Very Slow Default)
          </label>
          <div className="flex flex-wrap gap-2">
            {SPEED_OPTIONS.map((s) => (
              <button
                key={s.id}
                type="button"
                onClick={() => onUpdateSettings({ speed: s.id })}
                className={`rounded-lg px-3.5 py-2 text-xs font-medium transition-colors ${
                  settings.speed === s.id
                    ? 'bg-red-600 text-white'
                    : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                }`}
              >
                {s.label}
              </button>
            ))}
          </div>
        </div>

        <div>
          <label className="mb-2 block text-xs font-medium text-slate-300">
            2. Font Size (Noto Sans Bengali)
          </label>
          <div className="flex gap-2">
            {(['SMALL', 'MEDIUM', 'LARGE'] as FontSizeId[]).map((fs) => (
              <button
                key={fs}
                type="button"
                onClick={() => onUpdateSettings({ fontSize: fs })}
                className={`rounded-lg px-4 py-2 text-xs font-medium transition-colors ${
                  settings.fontSize === fs
                    ? 'bg-red-600 text-white'
                    : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                }`}
              >
                {fs === 'SMALL' ? 'Small' : fs === 'MEDIUM' ? 'Medium' : 'Large'}
              </button>
            ))}
          </div>
        </div>

        <div>
          <label className="mb-2 block text-xs font-medium text-slate-300">
            3. Ticker Height (Slim Broadcast Ribbon)
          </label>
          <div className="flex flex-wrap gap-2">
            {(['COMPACT', 'NORMAL', 'LARGE'] as TickerHeightId[]).map((th) => (
              <button
                key={th}
                type="button"
                onClick={() => onUpdateSettings({ tickerHeight: th })}
                className={`rounded-lg px-4 py-2 text-xs font-medium transition-colors ${
                  settings.tickerHeight === th
                    ? 'bg-red-600 text-white'
                    : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                }`}
              >
                {th === 'COMPACT' ? 'Compact (34dp)' : th === 'NORMAL' ? 'Normal (38dp)' : 'Large (40dp)'}
              </button>
            ))}
          </div>
        </div>

        <div>
          <div className="mb-1.5 flex items-center justify-between text-xs font-medium text-slate-300">
            <span>Scrolling Box Transparency / Background Opacity</span>
            <span className="font-mono-tabular text-amber-300">
              {settings.backgroundOpacityPercent}%
            </span>
          </div>
          <p className="mb-2 text-[11px] text-slate-400">
            Slide left for more transparent glass look, or right for solid colour.
          </p>
          <input
            type="range"
            min={15}
            max={100}
            value={settings.backgroundOpacityPercent}
            onChange={(e) => onUpdateSettings({ backgroundOpacityPercent: Number(e.target.value) })}
            className="w-full accent-red-600"
          />
          <div className="mt-2 flex flex-wrap gap-1.5">
            {[25, 50, 75, 94, 100].map((pct) => (
              <button
                key={pct}
                type="button"
                onClick={() => onUpdateSettings({ backgroundOpacityPercent: pct })}
                className={`rounded-lg px-2.5 py-1 text-xs font-medium transition-colors ${
                  settings.backgroundOpacityPercent === pct
                    ? 'bg-red-600 text-white'
                    : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                }`}
              >
                {pct === 100 ? '100% Solid' : `${pct}%`}
              </button>
            ))}
          </div>
        </div>

        {/* 4 & 5: Custom Background & Text Colour */}
        <div className="border-t border-slate-800 pt-4 space-y-4">
          <div>
            <label className="mb-2 block text-xs font-medium text-slate-300">
              4. Custom Background Colour
            </label>
            <div className="flex flex-wrap items-center gap-2.5">
              {PRESET_BG.map((hex) => (
                <button
                  key={hex}
                  type="button"
                  onClick={() => onUpdateSettings({ customBgColor: hex, theme: 'CUSTOM' })}
                  style={{ backgroundColor: hex }}
                  aria-label={`Background ${hex}`}
                  className={`h-7 w-7 rounded-full border-2 ${
                    settings.theme === 'CUSTOM' && settings.customBgColor === hex
                      ? 'border-amber-300'
                      : 'border-slate-700'
                  }`}
                />
              ))}
              <input
                type="color"
                value={settings.customBgColor}
                onChange={(e) => onUpdateSettings({ customBgColor: e.target.value, theme: 'CUSTOM' })}
                className="h-7 w-10 cursor-pointer rounded border border-slate-700 bg-transparent"
              />
            </div>
          </div>

          <div>
            <label className="mb-2 block text-xs font-medium text-slate-300">
              5. Custom Text Colour
            </label>
            <div className="flex flex-wrap items-center gap-2.5">
              {PRESET_TEXT.map((hex) => (
                <button
                  key={hex}
                  type="button"
                  onClick={() => onUpdateSettings({ customTextColor: hex, theme: 'CUSTOM' })}
                  style={{ backgroundColor: hex }}
                  aria-label={`Text colour ${hex}`}
                  className={`h-7 w-7 rounded-full border-2 ${
                    settings.theme === 'CUSTOM' && settings.customTextColor === hex
                      ? 'border-red-500'
                      : 'border-slate-700'
                  }`}
                />
              ))}
              <input
                type="color"
                value={settings.customTextColor}
                onChange={(e) => onUpdateSettings({ customTextColor: e.target.value, theme: 'CUSTOM' })}
                className="h-7 w-10 cursor-pointer rounded border border-slate-700 bg-transparent"
              />
            </div>
          </div>
        </div>
      </div>

      {/* 6, 7, 8, 9, 10, 11 + App Version */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-5">
        <h2 className="text-base font-semibold text-white">Timing, Weather &amp; Feed Sources</h2>

        <div>
          <div className="mb-2 flex items-center justify-between text-xs font-medium text-slate-300">
            <span>6. Highlight Animation Duration</span>
            <span className="font-mono-tabular text-amber-300">
              {settings.breakingDurationSeconds} seconds
            </span>
          </div>
          <input
            type="range"
            min={6}
            max={15}
            value={settings.breakingDurationSeconds}
            onChange={(e) => onUpdateSettings({ breakingDurationSeconds: Number(e.target.value) })}
            className="w-full accent-red-600"
          />
        </div>

        <div>
          <label className="mb-2 block text-xs font-medium text-slate-300">
            7. Automatic News &amp; Temperature Refresh Interval
          </label>
          <div className="flex flex-wrap gap-2">
            {[
              { mins: 5, label: '5 Min' },
              { mins: 10, label: '10 Min (Default)' },
              { mins: 15, label: '15 Min' },
              { mins: 30, label: '30 Min' },
              { mins: 60, label: '1 Hour' },
              { mins: 120, label: '2 Hours' },
            ].map((opt) => (
              <button
                key={opt.mins}
                type="button"
                onClick={() => onUpdateSettings({ refreshIntervalMinutes: opt.mins })}
                className={`rounded-lg px-3.5 py-2 text-xs font-medium transition-colors ${
                  settings.refreshIntervalMinutes === opt.mins
                    ? 'bg-red-600 text-white'
                    : 'bg-[#161B26] text-slate-300 hover:bg-slate-800'
                }`}
              >
                {opt.label}
              </button>
            ))}
          </div>
        </div>

        <div className="border-t border-slate-800 pt-4">
          <label className="mb-2 block text-xs font-medium text-slate-300">
            Temperature Location (Ticker shows °C only; leave blank for auto-detection)
          </label>
          <div className="flex gap-2">
            <input
              type="text"
              value={cityInput}
              onChange={(e) => setCityInput(e.target.value)}
              placeholder="e.g. Kolkata, Siliguri, Dhaka..."
              className="flex-1 rounded-lg border border-slate-700 bg-[#090B10] px-3 py-1.5 text-xs text-slate-100 placeholder:text-slate-500 focus:border-red-500 focus:outline-none"
            />
            <button
              type="button"
              onClick={() => {
                const trimmed = cityInput.trim();
                onUpdateSettings({ manualCityName: trimmed });
                onRefreshWeather(trimmed);
              }}
              className="rounded-lg bg-red-600 px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-red-500 transition-colors"
            >
              Save Location
            </button>
          </div>
        </div>

        <div className="border-t border-slate-800 pt-4">
          <div className="mb-2 text-xs font-medium text-slate-300">
            8. Enable or Disable Individual RSS Sources
          </div>
          <div className="space-y-2">
            {sources.map((src) => (
              <label key={src.id} className="flex items-center gap-2.5 text-sm text-slate-200 cursor-pointer">
                <input
                  type="checkbox"
                  checked={settings.enabledSourceIds.includes(src.id)}
                  onChange={() => onToggleSource(src.id)}
                  className="h-4 w-4 accent-red-600"
                />
                <span>{src.displayName}</span>
                <span className="text-slate-500">·</span>
                <span className="font-bengali text-slate-400 text-xs">{src.bengaliName}</span>
              </label>
            ))}
          </div>
        </div>

        <div className="space-y-3 border-t border-slate-800 pt-4">
          <label className="flex items-center justify-between gap-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">9. Sound Notification</div>
              <div className="text-xs text-slate-400">Play subtle alert chime on breaking news</div>
            </div>
            <input
              type="checkbox"
              checked={settings.soundNotificationEnabled}
              onChange={(e) => onUpdateSettings({ soundNotificationEnabled: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>

          <label className="flex items-center justify-between gap-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">10. Automatic Startup After Reboot</div>
              <div className="text-xs text-slate-400">Restart Foreground Service via BootReceiver</div>
            </div>
            <input
              type="checkbox"
              checked={settings.autoStartAfterReboot}
              onChange={(e) => onUpdateSettings({ autoStartAfterReboot: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>

          <label className="flex items-center justify-between gap-3 cursor-pointer">
            <div>
              <div className="text-sm font-medium text-slate-200">11. Auto-Cycle 4 Themes Every 2 Hours</div>
              <div className="text-xs text-slate-400">Red+Yellow, Blue+White, Orange+Black, Purple+White</div>
            </div>
            <input
              type="checkbox"
              checked={settings.autoThemeRotateEnabled}
              onChange={(e) => onUpdateSettings({ autoThemeRotateEnabled: e.target.checked })}
              className="h-4 w-4 accent-red-600"
            />
          </label>
        </div>

        {/* App Version & Upgrade Compatibility */}
        <div className="rounded-lg border border-slate-800 bg-[#090B10] p-3.5 text-xs text-slate-400 space-y-2">
          <div className="inline-flex rounded-lg p-[1.5px] animate-credit-border">
            <div className="rounded-[7px] bg-[#0B0F17] px-3 py-1">
              <span className="text-[11px] font-extrabold tracking-wider animate-credit-text">
                APP CREDIT BY KALYAN SARKAR
              </span>
            </div>
          </div>
          <div className="font-semibold text-slate-100">App Version: 1.1.0</div>
          <div className="font-mono-tabular">Package: com.bengalilivenews.ticker · Build 2</div>
          <div>
            Modular RSS, theme, animation, and DataStore migration layers preserve user settings and cached news across updates.
          </div>
        </div>
      </div>
    </div>
  );
};
