import express from 'express';
import path from 'path';
import fs from 'fs';
import crypto from 'crypto';
import { fileURLToPath } from 'url';
import { XMLParser } from 'fast-xml-parser';
import JSZip from 'jszip';
import { createServer as createViteServer } from 'vite';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ANDROID_PROJECT_DIR = path.resolve(__dirname, 'android-project');

interface NewsSourceDef {
  id: string;
  displayName: string;
  bengaliName: string;
  feedUrl: string;
  isBreakingCandidateFeed: boolean;
}

const NEWS_SOURCES: NewsSourceDef[] = [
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
    feedUrl:
      'https://news.google.com/rss/search?q=%E0%A6%AC%E0%A6%BE%E0%A6%82%E0%A6%B2%E0%A6%BE+%E0%A6%AC%E0%A7%8D%E0%A6%B0%E0%A7%87%E0%A6%95%E0%A6%BF%E0%A6%82+%E0%A6%A8%E0%A6%BF%E0%A6%89%E0%A6%9C&hl=bn&gl=IN&ceid=IN:bn',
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

const PRESET_CITIES: Record<string, { name: string; lat: number; lon: number }> = {
  kolkata: { name: 'Kolkata', lat: 22.5726, lon: 88.3639 },
  howrah: { name: 'Howrah', lat: 22.5958, lon: 88.2636 },
  siliguri: { name: 'Siliguri', lat: 26.7271, lon: 88.3953 },
  durgapur: { name: 'Durgapur', lat: 23.5204, lon: 87.3119 },
  asansol: { name: 'Asansol', lat: 23.6739, lon: 86.9524 },
  kharagpur: { name: 'Kharagpur', lat: 22.346, lon: 87.232 },
  dhaka: { name: 'Dhaka', lat: 23.8103, lon: 90.4125 },
  'new delhi': { name: 'New Delhi', lat: 28.6139, lon: 77.209 },
  mumbai: { name: 'Mumbai', lat: 19.076, lon: 72.8777 },
  bengaluru: { name: 'Bengaluru', lat: 12.9716, lon: 77.5946 },
};

interface ParsedArticle {
  id: string;
  title: string;
  url: string;
  sourceId: string;
  sourceName: string;
  publishedAtMillis: number;
  publishedDisplay: string;
  breakingClassification: 'NONE' | 'CANDIDATE' | 'VERIFIED';
}

interface CachedWeatherEntry {
  cityName: string;
  temperatureCelsius: number;
  updatedAtMillis: number;
  isManualCity: boolean;
}

const xmlParser = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: '@_',
  textNodeName: '#text',
  trimValues: true,
});

const sourceCache = new Map<string, { articles: ParsedArticle[]; fetchedAt: number }>();
const weatherCache = new Map<string, CachedWeatherEntry>();
const TWO_HOURS_MS = 120 * 60 * 1000;

function decodeHtmlEntities(input: string): string {
  return input
    .replace(/<[^>]*>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&apos;/g, "'")
    .replace(/&nbsp;/g, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

function extractText(val: unknown): string {
  if (typeof val === 'string') return val;
  if (typeof val === 'number') return String(val);
  if (val && typeof val === 'object') {
    const record = val as Record<string, unknown>;
    if (typeof record['#text'] === 'string') return record['#text'];
    if (typeof record['@_href'] === 'string') return record['@_href'];
  }
  return '';
}

function extractAtomLink(linkField: unknown): string {
  if (typeof linkField === 'string') return linkField;
  if (Array.isArray(linkField)) {
    const alt = linkField.find(
      (item) => typeof item === 'object' && item && (item as Record<string, unknown>)['@_rel'] === 'alternate'
    ) as Record<string, unknown> | undefined;
    if (alt && typeof alt['@_href'] === 'string') return alt['@_href'];
    const first = linkField[0] as Record<string, unknown> | string | undefined;
    return extractText(first);
  }
  if (linkField && typeof linkField === 'object') {
    const obj = linkField as Record<string, unknown>;
    if (typeof obj['@_href'] === 'string') return obj['@_href'];
  }
  return extractText(linkField);
}

function classifyBreaking(title: string, source: NewsSourceDef): 'NONE' | 'CANDIDATE' | 'VERIFIED' {
  const lower = title.toLowerCase();
  const hasExplicitMarker =
    title.includes('ব্রেকিং') ||
    lower.includes('breaking news') ||
    lower.includes('flash:') ||
    lower.includes('just in');

  if (source.isBreakingCandidateFeed && hasExplicitMarker) return 'VERIFIED';
  if (source.isBreakingCandidateFeed || hasExplicitMarker) return 'CANDIDATE';
  return 'NONE';
}

function parseRssOrAtom(xml: string, source: NewsSourceDef): ParsedArticle[] {
  const doc = xmlParser.parse(xml);
  const rawItems: Array<Record<string, unknown>> = [];

  const rssChannel = doc?.rss?.channel;
  if (rssChannel?.item) {
    const list = Array.isArray(rssChannel.item) ? rssChannel.item : [rssChannel.item];
    rawItems.push(...list);
  }

  const atomFeed = doc?.feed;
  if (atomFeed?.entry) {
    const list = Array.isArray(atomFeed.entry) ? atomFeed.entry : [atomFeed.entry];
    rawItems.push(...list);
  }

  const articles: ParsedArticle[] = [];
  for (const item of rawItems) {
    const rawTitle = decodeHtmlEntities(extractText(item.title));
    const url = extractAtomLink(item.link).trim();
    if (!rawTitle || !url.startsWith('http')) continue;

    const itemSource = decodeHtmlEntities(extractText(item.source));
    const resolvedSource = itemSource || source.displayName;
    const suffix = ` - ${resolvedSource}`;
    const cleanTitle =
      rawTitle.toLowerCase().endsWith(suffix.toLowerCase()) && rawTitle.length > suffix.length + 10
        ? rawTitle.slice(0, -suffix.length).trim()
        : rawTitle;

    const dateStr = extractText(item.pubDate || item.published || item.updated || item['dc:date']);
    const parsedTime = dateStr ? Date.parse(dateStr) : NaN;
    const publishedAtMillis = Number.isFinite(parsedTime) ? parsedTime : Date.now();
    const publishedDisplay = new Date(publishedAtMillis).toLocaleString('en-IN', {
      day: '2-digit',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
    });

    const id = crypto
      .createHash('sha256')
      .update(`${cleanTitle}|${url}`)
      .digest('hex')
      .slice(0, 16);

    articles.push({
      id,
      title: cleanTitle,
      url,
      sourceId: source.id,
      sourceName: resolvedSource,
      publishedAtMillis,
      publishedDisplay,
      breakingClassification: classifyBreaking(cleanTitle, source),
    });
  }

  return articles;
}

async function fetchSourceWithRetry(source: NewsSourceDef) {
  let lastError: string | undefined;

  for (let attempt = 0; attempt < 2; attempt++) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 9000);
    try {
      const res = await fetch(source.feedUrl, {
        signal: controller.signal,
        headers: {
          'User-Agent': 'Mozilla/5.0 (compatible; BengaliLiveNewsTicker/1.0)',
          Accept: 'application/rss+xml, application/atom+xml, application/xml, text/xml;q=0.9',
        },
      });
      clearTimeout(timer);

      if (!res.ok) {
        lastError = `HTTP ${res.status}`;
      } else {
        const xml = await res.text();
        const parsed = parseRssOrAtom(xml, source);
        if (parsed.length > 0) {
          sourceCache.set(source.id, { articles: parsed, fetchedAt: Date.now() });
          return {
            summary: {
              sourceId: source.id,
              sourceName: source.displayName,
              bengaliName: source.bengaliName,
              itemCount: parsed.length,
              success: true,
              fromCache: false,
            },
            articles: parsed,
          };
        }
        lastError = 'Feed returned 0 items';
      }
    } catch (err) {
      clearTimeout(timer);
      lastError = err instanceof Error ? err.message : 'Network error';
    }

    if (attempt === 0) {
      await new Promise((r) => setTimeout(r, 500));
    }
  }

  const cached = sourceCache.get(source.id);
  if (cached) {
    return {
      summary: {
        sourceId: source.id,
        sourceName: source.displayName,
        bengaliName: source.bengaliName,
        itemCount: cached.articles.length,
        success: true,
        fromCache: true,
        errorMessage: `Serving cached (${lastError})`,
      },
      articles: cached.articles,
    };
  }

  return {
    summary: {
      sourceId: source.id,
      sourceName: source.displayName,
      bengaliName: source.bengaliName,
      itemCount: 0,
      success: false,
      fromCache: false,
      errorMessage: lastError || 'Unavailable',
    },
    articles: [] as ParsedArticle[],
  };
}

async function fetchOpenMeteoTemp(lat: number, lon: number): Promise<number | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 7000);
  try {
    const url = `https://api.open-meteo.com/v1/forecast?latitude=${lat}&longitude=${lon}&current=temperature_2m&timezone=auto`;
    const res = await fetch(url, { signal: controller.signal });
    clearTimeout(timer);
    if (!res.ok) return null;
    const data = (await res.json()) as { current?: { temperature_2m?: number } };
    if (typeof data?.current?.temperature_2m !== 'number') return null;
    return Math.round(data.current.temperature_2m);
  } catch {
    clearTimeout(timer);
    return null;
  }
}

async function resolveCityCoords(city: string): Promise<{ name: string; lat: number; lon: number } | null> {
  const preset = PRESET_CITIES[city.trim().toLowerCase()];
  if (preset) return preset;

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 7000);
  try {
    const url = `https://geocoding-api.open-meteo.com/v1/search?name=${encodeURIComponent(city.trim())}&count=1&language=en&format=json`;
    const res = await fetch(url, { signal: controller.signal });
    clearTimeout(timer);
    if (!res.ok) return null;
    const data = (await res.json()) as {
      results?: Array<{ name: string; latitude: number; longitude: number }>;
    };
    const first = data.results?.[0];
    if (!first) return null;
    return { name: first.name, lat: first.latitude, lon: first.longitude };
  } catch {
    clearTimeout(timer);
    return null;
  }
}

async function reverseGeocodeCity(lat: number, lon: number): Promise<string | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 6000);
  try {
    const url = `https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=${lat}&longitude=${lon}&localityLanguage=en`;
    const res = await fetch(url, { signal: controller.signal });
    clearTimeout(timer);
    if (!res.ok) return null;
    const data = (await res.json()) as { city?: string; locality?: string; principalSubdivision?: string };
    return data.city || data.locality || data.principalSubdivision || null;
  } catch {
    clearTimeout(timer);
    return null;
  }
}

async function detectCityByIp(clientIp: string): Promise<{ name: string; lat: number; lon: number } | null> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 6000);
  try {
    const isLocal =
      !clientIp ||
      clientIp === '::1' ||
      clientIp.startsWith('127.') ||
      clientIp.startsWith('10.') ||
      clientIp.startsWith('192.168.');
    const endpoint = isLocal ? 'https://ipapi.co/json/' : `https://ipapi.co/${encodeURIComponent(clientIp)}/json/`;
    const res = await fetch(endpoint, { signal: controller.signal });
    clearTimeout(timer);
    if (!res.ok) return null;
    const data = (await res.json()) as {
      city?: string;
      latitude?: number;
      longitude?: number;
    };
    if (data.city && typeof data.latitude === 'number' && typeof data.longitude === 'number') {
      return { name: data.city, lat: data.latitude, lon: data.longitude };
    }
    return null;
  } catch {
    clearTimeout(timer);
    return null;
  }
}

const EXCLUDED_PROJECT_NAMES = new Set([
  '.git',
  '.gradle',
  '.idea',
  'build',
  'local.properties',
  'keystore.properties',
]);

function isSensitiveSigningArtifact(name: string): boolean {
  const lower = name.toLowerCase();
  return (
    EXCLUDED_PROJECT_NAMES.has(name) ||
    lower.endsWith('.jks') ||
    lower.endsWith('.keystore') ||
    lower.endsWith('.p12') ||
    lower.endsWith('.apk') ||
    lower.endsWith('.aab')
  );
}

function walkDirectory(dir: string, baseDir: string): Array<{ path: string; size: number }> {
  if (!fs.existsSync(dir)) return [];
  const entries = fs.readdirSync(dir, { withFileTypes: true });
  const files: Array<{ path: string; size: number }> = [];

  for (const entry of entries) {
    if (isSensitiveSigningArtifact(entry.name)) continue;
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      files.push(...walkDirectory(fullPath, baseDir));
    } else if (entry.isFile()) {
      const stat = fs.statSync(fullPath);
      files.push({
        path: path.relative(baseDir, fullPath).replace(/\\/g, '/'),
        size: stat.size,
      });
    }
  }
  return files.sort((a, b) => a.path.localeCompare(b.path));
}

function readGradleReleaseConfig(): {
  applicationId: string;
  versionName: string;
  versionCode: number;
} {
  const gradlePath = path.join(ANDROID_PROJECT_DIR, 'app', 'build.gradle.kts');
  let applicationId = 'com.bengalilivenews.ticker';
  let versionName = '1.1.0';
  let versionCode = 2;

  try {
    const content = fs.readFileSync(gradlePath, 'utf8');
    const appIdMatch = content.match(/applicationId\s*=\s*"([^"]+)"/);
    const verNameMatch = content.match(/versionName\s*=\s*"([^"]+)"/);
    const verCodeMatch = content.match(/versionCode\s*=\s*(\d+)/);
    if (appIdMatch?.[1]) applicationId = appIdMatch[1];
    if (verNameMatch?.[1]) versionName = verNameMatch[1];
    if (verCodeMatch?.[1]) versionCode = Number(verCodeMatch[1]) || 2;
  } catch {
    // Keep defaults if gradle file is temporarily unreadable
  }

  return { applicationId, versionName, versionCode };
}

async function inspectReleaseApkFile(filePath: string): Promise<{
  validApk: boolean;
  signedRelease: boolean;
  sizeBytes: number;
  builtAtMillis: number;
} | null> {
  try {
    if (!fs.existsSync(filePath)) return null;
    const stat = fs.statSync(filePath);
    if (!stat.isFile() || stat.size < 1024) return null;

    const buffer = fs.readFileSync(filePath);
    const zip = await JSZip.loadAsync(buffer);
    const hasManifest = Boolean(zip.file('AndroidManifest.xml'));
    if (!hasManifest) return null;

    const hasV1Sig = Object.keys(zip.files).some(
      (name) => name.startsWith('META-INF/') && /\.(RSA|DSA|EC)$/i.test(name)
    );
    const hasV2V3SigBlock = buffer.includes(Buffer.from('APK Sig Block 42', 'ascii'));

    return {
      validApk: true,
      signedRelease: hasV1Sig || hasV2V3SigBlock,
      sizeBytes: stat.size,
      builtAtMillis: Math.round(stat.mtimeMs),
    };
  } catch {
    return null;
  }
}

const APK_RUNTIME_CONFIG_PATH = path.resolve(__dirname, '.apk-release-config.json');
const ADMIN_SESSION_TTL_MS = 2 * 60 * 60 * 1000;
const adminSessions = new Map<string, number>();

interface ApkRuntimeConfig {
  adminPasscodeHash?: string;
  adminPasscodeSalt?: string;
  externalApkUrl?: string;
  externalApkUpdatedAtMillis?: number;
}

function readApkRuntimeConfig(): ApkRuntimeConfig {
  try {
    if (!fs.existsSync(APK_RUNTIME_CONFIG_PATH)) return {};
    const parsed = JSON.parse(fs.readFileSync(APK_RUNTIME_CONFIG_PATH, 'utf8'));
    return parsed && typeof parsed === 'object' ? (parsed as ApkRuntimeConfig) : {};
  } catch {
    return {};
  }
}

function writeApkRuntimeConfig(next: ApkRuntimeConfig) {
  fs.writeFileSync(APK_RUNTIME_CONFIG_PATH, JSON.stringify(next, null, 2), {
    encoding: 'utf8',
    mode: 0o600,
  });
}

function isSafeHttpsExternalUrl(rawUrl: string): string | null {
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== 'https:') return null;
    if (parsed.username || parsed.password) return null;
    const host = parsed.hostname.toLowerCase().replace(/^\[|\]$/g, '');
    if (
      !host ||
      host === 'localhost' ||
      host.endsWith('.localhost') ||
      host.endsWith('.local') ||
      host.endsWith('.internal') ||
      host === '0.0.0.0' ||
      host === '::1' ||
      host.startsWith('127.') ||
      host.startsWith('10.') ||
      host.startsWith('192.168.') ||
      host.startsWith('169.254.') ||
      host.startsWith('fe80:') ||
      host.startsWith('fc') ||
      host.startsWith('fd')
    ) {
      return null;
    }
    const ipv4Match = host.match(/^(\d+)\.(\d+)\.\d+\.\d+$/);
    if (ipv4Match) {
      const first = Number(ipv4Match[1]);
      const second = Number(ipv4Match[2]);
      if (first === 172 && second >= 16 && second <= 31) return null;
    }
    return parsed.toString();
  } catch {
    return null;
  }
}

function pruneExpiredSessions() {
  const now = Date.now();
  for (const [token, expiresAt] of adminSessions.entries()) {
    if (expiresAt <= now) {
      adminSessions.delete(token);
    }
  }
}

function verifyBearerSession(authHeader: string | undefined): boolean {
  if (!authHeader || !authHeader.startsWith('Bearer ')) return false;
  const token = authHeader.slice(7).trim();
  if (!token) return false;
  pruneExpiredSessions();
  const expiresAt = adminSessions.get(token);
  return typeof expiresAt === 'number' && expiresAt > Date.now();
}

function issueAdminSession() {
  pruneExpiredSessions();
  const token = crypto.randomBytes(32).toString('hex');
  const expiresAtMillis = Date.now() + ADMIN_SESSION_TTL_MS;
  adminSessions.set(token, expiresAtMillis);
  return { token, expiresAtMillis };
}

function timingSafeCompareStrings(a: string, b: string): boolean {
  const hashA = crypto.createHash('sha256').update(a).digest();
  const hashB = crypto.createHash('sha256').update(b).digest();
  return crypto.timingSafeEqual(hashA, hashB);
}

function verifyAdminPasscode(passcode: string): boolean {
  const envPasscode = process.env.ADMIN_APK_PASSCODE?.trim();
  if (envPasscode) {
    return timingSafeCompareStrings(passcode, envPasscode);
  }
  const cfg = readApkRuntimeConfig();
  if (!cfg.adminPasscodeHash || !cfg.adminPasscodeSalt) return false;
  try {
    const derived = crypto.scryptSync(passcode, cfg.adminPasscodeSalt, 64);
    const stored = Buffer.from(cfg.adminPasscodeHash, 'hex');
    if (derived.length !== stored.length) return false;
    return crypto.timingSafeEqual(derived, stored);
  } catch {
    return false;
  }
}

async function inspectReleaseApkBuffer(buffer: Buffer): Promise<{
  validApk: boolean;
  signedRelease: boolean;
} | null> {
  try {
    if (buffer.length < 1024) return null;
    const zip = await JSZip.loadAsync(buffer);
    const hasManifest = Boolean(zip.file('AndroidManifest.xml'));
    if (!hasManifest) return null;

    const hasV1Sig = Object.keys(zip.files).some(
      (name) => name.startsWith('META-INF/') && /\.(RSA|DSA|EC)$/i.test(name)
    );
    const hasV2V3SigBlock = buffer.includes(Buffer.from('APK Sig Block 42', 'ascii'));

    return {
      validApk: true,
      signedRelease: hasV1Sig || hasV2V3SigBlock,
    };
  } catch {
    return null;
  }
}

async function resolveVerifiedReleaseApk() {
  const gradleInfo = readGradleReleaseConfig();
  const expectedFileName = `BengaliLiveNewsTicker-v${gradleInfo.versionName}-release.apk`;
  const candidates = [
    process.env.RELEASE_APK_PATH?.trim() || '',
    path.join(ANDROID_PROJECT_DIR, 'release', expectedFileName),
    path.join(ANDROID_PROJECT_DIR, 'release', 'app-release.apk'),
    path.join(ANDROID_PROJECT_DIR, 'app', 'build', 'outputs', 'apk', 'release', 'app-release.apk'),
  ].filter(Boolean);

  for (const candidate of candidates) {
    const inspected = await inspectReleaseApkFile(candidate);
    if (inspected?.validApk) {
      return {
        ...gradleInfo,
        filePath: candidate,
        fileName: expectedFileName,
        source: 'local-file' as const,
        available: true,
        downloadUrl: '/api/apk/download',
        projectZipUrl: '/api/android-project/download',
        sizeBytes: inspected.sizeBytes,
        builtAtMillis: inspected.builtAtMillis,
        signedRelease: inspected.signedRelease,
        reason: null,
      };
    }
  }

  const runtimeCfg = readApkRuntimeConfig();
  const rawExternalUrl = process.env.RELEASE_APK_URL?.trim() || runtimeCfg.externalApkUrl?.trim() || '';
  const safeExternalUrl = rawExternalUrl ? isSafeHttpsExternalUrl(rawExternalUrl) : null;
  if (safeExternalUrl) {
    return {
      ...gradleInfo,
      filePath: null,
      fileName: expectedFileName,
      source: 'external-url' as const,
      available: true,
      downloadUrl: safeExternalUrl,
      projectZipUrl: '/api/android-project/download',
      sizeBytes: null,
      builtAtMillis: runtimeCfg.externalApkUpdatedAtMillis ?? null,
      signedRelease: true,
      reason: null,
    };
  }

  return {
    ...gradleInfo,
    filePath: null,
    fileName: expectedFileName,
    source: 'unavailable' as const,
    available: false,
    downloadUrl: null,
    projectZipUrl: '/api/android-project/download',
    sizeBytes: null,
    builtAtMillis: null,
    signedRelease: false,
    reason:
      'Signed release APK has not been compiled yet in this environment (JDK 17 & Android SDK 35 are required). Download the build-ready Android Studio ZIP or publish a compiled signed APK.',
  };
}

async function startServer() {
  const app = express();
  app.set('trust proxy', true);

  app.get('/api/rss', async (req, res) => {
    const sourcesParam = typeof req.query.sources === 'string' ? req.query.sources : '';
    const requestedIds = sourcesParam
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean);

    const activeSources =
      requestedIds.length > 0
        ? NEWS_SOURCES.filter((s) => requestedIds.includes(s.id))
        : NEWS_SOURCES;

    const results = await Promise.all(activeSources.map(fetchSourceWithRetry));
    const summaries = results.map((r) => r.summary);
    const allArticles = results.flatMap((r) => r.articles);

    const seen = new Set<string>();
    const deduped = allArticles
      .sort((a, b) => b.publishedAtMillis - a.publishedAtMillis)
      .filter((article) => {
        const key = article.title
          .replace(/[\p{P}\s]+/gu, '')
          .toLowerCase()
          .slice(0, 48);
        if (!key || seen.has(key)) return false;
        seen.add(key);
        return true;
      })
      .slice(0, 120);

    res.json({
      articles: deduped,
      summaries,
      fetchedAtMillis: Date.now(),
      fromCacheOnly: summaries.every((s) => s.fromCache || !s.success),
    });
  });

  app.get('/api/weather', async (req, res) => {
    const manualCity = typeof req.query.city === 'string' ? req.query.city.trim() : '';
    const latParam = typeof req.query.lat === 'string' ? Number(req.query.lat) : NaN;
    const lonParam = typeof req.query.lon === 'string' ? Number(req.query.lon) : NaN;
    const force = req.query.force === '1';

    const cacheKey = manualCity
      ? `city:${manualCity.toLowerCase()}`
      : Number.isFinite(latParam) && Number.isFinite(lonParam)
        ? `geo:${latParam.toFixed(1)},${lonParam.toFixed(1)}`
        : 'auto-ip';

    const existing = weatherCache.get(cacheKey);
    if (!force && existing && Date.now() - existing.updatedAtMillis < TWO_HOURS_MS) {
      res.json({ available: true, ...existing });
      return;
    }

    let resolved: { name: string; lat: number; lon: number } | null = null;
    let isManual = false;

    if (manualCity) {
      isManual = true;
      resolved = await resolveCityCoords(manualCity);
    } else if (Number.isFinite(latParam) && Number.isFinite(lonParam)) {
      const cityName = (await reverseGeocodeCity(latParam, lonParam)) || 'Local';
      resolved = { name: cityName, lat: latParam, lon: lonParam };
    } else {
      const forwarded = typeof req.headers['x-forwarded-for'] === 'string'
        ? req.headers['x-forwarded-for'].split(',')[0].trim()
        : req.ip || '';
      resolved = await detectCityByIp(forwarded);
    }

    if (!resolved) {
      if (existing) {
        res.json({ available: true, ...existing });
        return;
      }
      res.json({
        available: false,
        cityName: '',
        temperatureCelsius: null,
        updatedAtMillis: 0,
        isManualCity: isManual,
      });
      return;
    }

    const tempC = await fetchOpenMeteoTemp(resolved.lat, resolved.lon);
    if (tempC === null) {
      if (existing) {
        res.json({ available: true, ...existing });
        return;
      }
      res.json({
        available: false,
        cityName: resolved.name,
        temperatureCelsius: null,
        updatedAtMillis: 0,
        isManualCity: isManual,
      });
      return;
    }

    const entry: CachedWeatherEntry = {
      cityName: resolved.name,
      temperatureCelsius: tempC,
      updatedAtMillis: Date.now(),
      isManualCity: isManual,
    };
    weatherCache.set(cacheKey, entry);
    res.json({ available: true, ...entry });
  });

  app.get('/api/sources', (_req, res) => {
    res.json({ sources: NEWS_SOURCES });
  });

  app.get('/api/android-project/tree', (_req, res) => {
    const files = walkDirectory(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);
    res.json({ files });
  });

  app.get('/api/android-project/file', (req, res) => {
    const relPath = typeof req.query.path === 'string' ? req.query.path : '';
    if (!relPath) {
      res.status(400).json({ error: 'Missing path parameter' });
      return;
    }

    const resolved = path.resolve(ANDROID_PROJECT_DIR, relPath);
    if (!resolved.startsWith(ANDROID_PROJECT_DIR + path.sep)) {
      res.status(403).json({ error: 'Invalid path' });
      return;
    }

    const relativeSegments = path.relative(ANDROID_PROJECT_DIR, resolved).split(path.sep);
    if (relativeSegments.some((segment) => isSensitiveSigningArtifact(segment))) {
      res.status(403).json({ error: 'Access to signing artifacts and binaries is restricted' });
      return;
    }

    if (!fs.existsSync(resolved) || !fs.statSync(resolved).isFile()) {
      res.status(404).json({ error: 'File not found' });
      return;
    }

    const content = fs.readFileSync(resolved, 'utf8');
    res.json({ path: relPath, content });
  });

  app.get('/api/android-project/download', async (_req, res) => {
    try {
      const zip = new JSZip();
      const rootFolder = zip.folder('BengaliLiveNewsTicker');
      const files = walkDirectory(ANDROID_PROJECT_DIR, ANDROID_PROJECT_DIR);

      for (const file of files) {
        const content = fs.readFileSync(path.join(ANDROID_PROJECT_DIR, file.path));
        rootFolder?.file(file.path, content);
      }

      const buffer = await zip.generateAsync({
        type: 'nodebuffer',
        compression: 'DEFLATE',
        compressionOptions: { level: 6 },
      });

      res.setHeader('Content-Type', 'application/zip');
      res.setHeader(
        'Content-Disposition',
        'attachment; filename="BengaliLiveNewsTicker-AndroidStudio.zip"'
      );
      res.send(buffer);
    } catch (err) {
      res.status(500).json({
        error: err instanceof Error ? err.message : 'Failed to create project zip',
      });
    }
  });

  app.get('/api/apk/metadata', async (_req, res) => {
    const resolved = await resolveVerifiedReleaseApk();
    const { filePath: _omit, ...publicMetadata } = resolved;
    res.json(publicMetadata);
  });

  app.get('/api/apk/download', async (_req, res) => {
    const resolved = await resolveVerifiedReleaseApk();
    if (resolved.source === 'local-file' && resolved.filePath) {
      res.setHeader('Content-Type', 'application/vnd.android.package-archive');
      res.setHeader('Content-Disposition', `attachment; filename="${resolved.fileName}"`);
      if (resolved.sizeBytes !== null) {
        res.setHeader('Content-Length', String(resolved.sizeBytes));
      }
      fs.createReadStream(resolved.filePath).pipe(res);
      return;
    }

    if (resolved.source === 'external-url' && resolved.downloadUrl) {
      res.redirect(302, resolved.downloadUrl);
      return;
    }

    res.status(404).json({
      error: resolved.reason || 'Signed release APK not found',
      projectZipUrl: resolved.projectZipUrl,
    });
  });

  app.get('/api/apk/admin/status', (req, res) => {
    const envConfigured = Boolean(process.env.ADMIN_APK_PASSCODE?.trim());
    const cfg = readApkRuntimeConfig();
    const claimed = Boolean(cfg.adminPasscodeHash && cfg.adminPasscodeSalt);
    const authenticated = verifyBearerSession(req.headers.authorization);
    res.json({
      configured: envConfigured || claimed,
      envManaged: envConfigured,
      authenticated,
    });
  });

  app.post('/api/apk/admin/claim', express.json({ limit: '16kb' }), (req, res) => {
    if (process.env.ADMIN_APK_PASSCODE?.trim()) {
      res.status(409).json({ error: 'Admin passcode is managed by environment secret' });
      return;
    }
    const existing = readApkRuntimeConfig();
    if (existing.adminPasscodeHash && existing.adminPasscodeSalt) {
      res.status(409).json({ error: 'Admin passcode has already been claimed' });
      return;
    }
    const passcode = typeof req.body?.passcode === 'string' ? req.body.passcode.trim() : '';
    if (passcode.length < 8 || passcode.length > 128) {
      res.status(400).json({ error: 'Passcode must be between 8 and 128 characters' });
      return;
    }
    const salt = crypto.randomBytes(16).toString('hex');
    const hash = crypto.scryptSync(passcode, salt, 64).toString('hex');
    writeApkRuntimeConfig({
      ...existing,
      adminPasscodeHash: hash,
      adminPasscodeSalt: salt,
    });
    const session = issueAdminSession();
    res.json(session);
  });

  app.post('/api/apk/admin/login', express.json({ limit: '16kb' }), (req, res) => {
    const passcode = typeof req.body?.passcode === 'string' ? req.body.passcode.trim() : '';
    if (!passcode || !verifyAdminPasscode(passcode)) {
      res.status(401).json({ error: 'Invalid admin passcode' });
      return;
    }
    const session = issueAdminSession();
    res.json(session);
  });

  app.post(
    '/api/apk/upload',
    (req, res, next) => {
      if (!verifyBearerSession(req.headers.authorization)) {
        res.status(401).json({ error: 'Admin authentication required to publish APK' });
        return;
      }
      next();
    },
    express.raw({
      type: ['application/vnd.android.package-archive', 'application/octet-stream'],
      limit: '75mb',
    }),
    async (req, res) => {
      try {
        if (!Buffer.isBuffer(req.body) || req.body.length < 1024) {
          res.status(400).json({ error: 'Empty or invalid APK upload payload' });
          return;
        }
        const inspected = await inspectReleaseApkBuffer(req.body);
        if (!inspected?.validApk) {
          res.status(400).json({
            error: 'Invalid APK file: archive must contain a valid AndroidManifest.xml',
          });
          return;
        }
        if (!inspected.signedRelease) {
          res.status(400).json({
            error: 'Unsigned APK rejected. Please upload a signed release APK.',
          });
          return;
        }

        const gradleInfo = readGradleReleaseConfig();
        const expectedFileName = `BengaliLiveNewsTicker-v${gradleInfo.versionName}-release.apk`;
        const releaseDir = path.resolve(ANDROID_PROJECT_DIR, 'release');
        fs.mkdirSync(releaseDir, { recursive: true });
        const targetPath = path.resolve(releaseDir, expectedFileName);
        if (!targetPath.startsWith(releaseDir + path.sep)) {
          res.status(400).json({ error: 'Invalid target APK path' });
          return;
        }

        fs.writeFileSync(targetPath, req.body);
        const resolved = await resolveVerifiedReleaseApk();
        const { filePath: _omit, ...publicMetadata } = resolved;
        res.json({ metadata: publicMetadata });
      } catch (err) {
        res.status(500).json({
          error: err instanceof Error ? err.message : 'Failed to store uploaded APK',
        });
      }
    }
  );

  app.post('/api/apk/link', express.json({ limit: '16kb' }), async (req, res) => {
    if (!verifyBearerSession(req.headers.authorization)) {
      res.status(401).json({ error: 'Admin authentication required to link release APK URL' });
      return;
    }
    const rawUrl = typeof req.body?.url === 'string' ? req.body.url : '';
    const safeUrl = isSafeHttpsExternalUrl(rawUrl);
    if (!safeUrl) {
      res.status(400).json({
        error: 'Provide a valid public HTTPS URL (e.g. GitHub Releases .apk URL)',
      });
      return;
    }
    const cfg = readApkRuntimeConfig();
    writeApkRuntimeConfig({
      ...cfg,
      externalApkUrl: safeUrl,
      externalApkUpdatedAtMillis: Date.now(),
    });
    const resolved = await resolveVerifiedReleaseApk();
    const { filePath: _omit, ...publicMetadata } = resolved;
    res.json({ metadata: publicMetadata });
  });

  app.delete('/api/apk/release', async (req, res) => {
    if (!verifyBearerSession(req.headers.authorization)) {
      res.status(401).json({ error: 'Admin authentication required' });
      return;
    }
    const gradleInfo = readGradleReleaseConfig();
    const expectedFileName = `BengaliLiveNewsTicker-v${gradleInfo.versionName}-release.apk`;
    const releaseDir = path.resolve(ANDROID_PROJECT_DIR, 'release');
    const targetPath = path.resolve(releaseDir, expectedFileName);
    if (targetPath.startsWith(releaseDir + path.sep) && fs.existsSync(targetPath)) {
      fs.unlinkSync(targetPath);
    }
    const cfg = readApkRuntimeConfig();
    delete cfg.externalApkUrl;
    delete cfg.externalApkUpdatedAtMillis;
    writeApkRuntimeConfig(cfg);
    const resolved = await resolveVerifiedReleaseApk();
    const { filePath: _omit, ...publicMetadata } = resolved;
    res.json({ metadata: publicMetadata });
  });

  if (process.env.NODE_ENV !== 'production') {
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.resolve(__dirname, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  const PORT = Number(process.env.PORT) || 3000;
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`Bengali Live News Ticker server listening on http://0.0.0.0:${PORT}`);
  });
}

startServer();
