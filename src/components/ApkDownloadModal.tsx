import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Copy,
  Check,
  Download,
  FileArchive,
  KeyRound,
  Link2,
  ShieldCheck,
  Terminal,
  Trash2,
  Upload,
  X,
} from 'lucide-react';
import type { ApkReleaseMetadata } from '../types/news';

interface ApkDownloadModalProps {
  open: boolean;
  apkMeta: ApkReleaseMetadata | null;
  adminToken: string | null;
  onSetAdminToken: (token: string | null) => void;
  onApkUpdated: (meta: ApkReleaseMetadata) => void;
  onOpenAndroidTab: () => void;
  onClose: () => void;
}

interface AdminStatusResponse {
  configured: boolean;
  envManaged: boolean;
  authenticated: boolean;
}

export function isSafeApkHref(url: string | null | undefined): string | null {
  if (!url) return null;
  const trimmed = url.trim();
  if (trimmed === '/api/apk/download') return trimmed;
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol === 'https:') return parsed.toString();
  } catch {
    return null;
  }
  return null;
}

export const ApkDownloadModal: React.FC<ApkDownloadModalProps> = ({
  open,
  apkMeta,
  adminToken,
  onSetAdminToken,
  onApkUpdated,
  onOpenAndroidTab,
  onClose,
}) => {
  const [adminStatus, setAdminStatus] = useState<AdminStatusResponse | null>(null);
  const [passcodeInput, setPasscodeInput] = useState('');
  const [linkInput, setLinkInput] = useState('');
  const [busyAction, setBusyAction] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ type: 'error' | 'success'; text: string } | null>(null);
  const [copiedCmd, setCopiedCmd] = useState(false);

  const safeHref = isSafeApkHref(apkMeta?.downloadUrl);

  useEffect(() => {
    if (!open) return;
    setFeedback(null);
    const headers: Record<string, string> = {};
    if (adminToken) {
      headers.Authorization = `Bearer ${adminToken}`;
    }
    fetch('/api/apk/admin/status', { headers })
      .then((res) => (res.ok ? res.json() : null))
      .then((data: AdminStatusResponse | null) => {
        if (data) {
          setAdminStatus(data);
          if (!data.authenticated && adminToken) {
            onSetAdminToken(null);
          }
        }
      })
      .catch(() => {});
  }, [open, adminToken, onSetAdminToken]);

  if (!open) return null;

  const isAuthenticated = Boolean(adminToken && adminStatus?.authenticated);

  const handleAuthSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFeedback(null);
    const trimmed = passcodeInput.trim();
    if (!trimmed) {
      setFeedback({ type: 'error', text: 'Enter an admin passcode.' });
      return;
    }

    const endpoint = adminStatus?.configured ? '/api/apk/admin/login' : '/api/apk/admin/claim';
    setBusyAction('auth');
    try {
      const res = await fetch(endpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ passcode: trimmed }),
      });
      const data = await res.json();
      if (!res.ok) {
        setFeedback({ type: 'error', text: data.error || 'Authentication failed' });
        return;
      }
      onSetAdminToken(data.token);
      setPasscodeInput('');
      setAdminStatus((prev) =>
        prev ? { ...prev, configured: true, authenticated: true } : { configured: true, envManaged: false, authenticated: true }
      );
      setFeedback({
        type: 'success',
        text: adminStatus?.configured
          ? 'Unlocked APK Release Manager.'
          : 'Admin passcode claimed and unlocked.',
      });
    } catch {
      setFeedback({ type: 'error', text: 'Network error during authentication.' });
    } finally {
      setBusyAction(null);
    }
  };

  const handleApkFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !adminToken) return;
    if (!file.name.toLowerCase().endsWith('.apk')) {
      setFeedback({ type: 'error', text: 'Please select a compiled .apk file.' });
      return;
    }

    setBusyAction('upload');
    setFeedback(null);
    try {
      const buffer = await file.arrayBuffer();
      const res = await fetch('/api/apk/upload', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${adminToken}`,
          'Content-Type': 'application/vnd.android.package-archive',
        },
        body: buffer,
      });
      const data = await res.json();
      if (!res.ok) {
        setFeedback({ type: 'error', text: data.error || 'Upload rejected' });
        return;
      }
      if (data.metadata) {
        onApkUpdated(data.metadata);
      }
      setFeedback({
        type: 'success',
        text: 'Signed release APK verified and published. DOWNLOAD APK is now live!',
      });
    } catch {
      setFeedback({ type: 'error', text: 'Failed to upload APK file.' });
    } finally {
      setBusyAction(null);
    }
  };

  const handleLinkSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adminToken) return;
    setBusyAction('link');
    setFeedback(null);
    try {
      const res = await fetch('/api/apk/link', {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${adminToken}`,
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ url: linkInput.trim() }),
      });
      const data = await res.json();
      if (!res.ok) {
        setFeedback({ type: 'error', text: data.error || 'Could not link APK URL' });
        return;
      }
      if (data.metadata) {
        onApkUpdated(data.metadata);
      }
      setLinkInput('');
      setFeedback({
        type: 'success',
        text: 'Signed release APK URL linked. DOWNLOAD APK is now live!',
      });
    } catch {
      setFeedback({ type: 'error', text: 'Network error while saving release link.' });
    } finally {
      setBusyAction(null);
    }
  };

  const handleClearRelease = async () => {
    if (!adminToken) return;
    setBusyAction('clear');
    setFeedback(null);
    try {
      const res = await fetch('/api/apk/release', {
        method: 'DELETE',
        headers: { Authorization: `Bearer ${adminToken}` },
      });
      const data = await res.json();
      if (res.ok && data.metadata) {
        onApkUpdated(data.metadata);
        setFeedback({ type: 'success', text: 'Hosted APK reference cleared.' });
      }
    } catch {
      setFeedback({ type: 'error', text: 'Failed to clear release APK.' });
    } finally {
      setBusyAction(null);
    }
  };

  const buildCommand =
    'cp keystore.properties.example keystore.properties && ./gradlew assembleRelease || gradle assembleRelease';

  const handleCopyCmd = async () => {
    try {
      await navigator.clipboard.writeText(buildCommand);
      setCopiedCmd(true);
      setTimeout(() => setCopiedCmd(false), 1800);
    } catch {
      // Ignore clipboard failure
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 overflow-y-auto">
      <div className="w-full max-w-2xl rounded-2xl border border-slate-700 bg-[#11151E] p-6 shadow-2xl space-y-5 my-8">
        <div className="flex items-start justify-between gap-4 border-b border-slate-800 pb-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2 text-xs font-mono-tabular">
              <span className={apkMeta?.available ? 'text-emerald-400 font-semibold' : 'text-amber-300 font-semibold'}>
                {apkMeta?.available ? 'Signed APK Live' : 'APK Build / Publish Required'}
              </span>
              <span className="text-slate-600">·</span>
              <span className="text-slate-400">
                {apkMeta?.fileName ?? 'BengaliLiveNewsTicker-v1.1.0-release.apk'}
              </span>
            </div>
            <h2 className="text-lg font-bold text-white">
              Download Signed Android APK (v{apkMeta?.versionName ?? '1.1.0'})
            </h2>
            <p className="font-bengali text-xs text-slate-300">
              {apkMeta?.available
                ? 'সাইন করা রিলিজ APK প্রস্তুত — নিচের বাটনে ক্লিক করে সরাসরি ডাউনলোড করুন।'
                : 'এই সার্ভারটি Node.js-এ চলায় Android SDK ছাড়া এখানে সরাসরি .apk কম্পাইল হয় না। নিচের ZIP ডাউনলোড করে APK তৈরি করুন অথবা তৈরি করা সাইনড .apk এখানে আপলোড/লিঙ্ক করুন।'}
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close APK download dialog"
            className="rounded-lg border border-slate-700 p-1.5 text-slate-400 hover:bg-slate-800 hover:text-white transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Direct APK Download Banner when live */}
        {apkMeta?.available && safeHref ? (
          <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-emerald-600/50 bg-emerald-950/25 p-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2 text-sm font-semibold text-emerald-300">
                <CheckCircle2 className="h-4 w-4" />
                <span>Verified Signed Release APK Available</span>
              </div>
              <div className="text-xs text-slate-300 font-mono-tabular">
                App ID: {apkMeta.applicationId} · Version {apkMeta.versionName} (Code {apkMeta.versionCode})
                {apkMeta.sizeBytes ? ` · ${(apkMeta.sizeBytes / (1024 * 1024)).toFixed(2)} MB` : ''}
              </div>
            </div>
            <a
              href={safeHref}
              download={apkMeta.fileName}
              className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-xs font-bold text-white hover:bg-red-500 transition-colors whitespace-nowrap"
            >
              <Download className="h-4 w-4" />
              DOWNLOAD APK NOW
            </a>
          </div>
        ) : (
          /* Step 1: Build APK from included Android Studio ZIP */
          <div className="rounded-xl border border-slate-800 bg-[#090B10] p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-white">
                <FileArchive className="h-4 w-4 text-amber-300" />
                <span>Option 1: Generate Signed APK from Android Studio / GitHub Actions</span>
              </div>
              <div className="flex flex-wrap gap-2">
                <a
                  href="/api/android-project/download"
                  className="inline-flex items-center gap-1.5 rounded-lg bg-red-600 px-3.5 py-2 text-xs font-bold text-white hover:bg-red-500 transition-colors whitespace-nowrap"
                >
                  <Download className="h-3.5 w-3.5" />
                  Download Android Studio ZIP
                </a>
                <button
                  type="button"
                  onClick={onOpenAndroidTab}
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#161B26] px-3 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap"
                >
                  <Terminal className="h-3.5 w-3.5 text-amber-300" />
                  Full Build Guide
                </button>
              </div>
            </div>

            <div className="flex items-center justify-between gap-2 rounded-lg border border-slate-800 bg-[#11151E] px-3 py-2">
              <code className="text-[11px] text-slate-300 font-mono-tabular overflow-x-auto whitespace-nowrap">
                {buildCommand}
              </code>
              <button
                type="button"
                onClick={handleCopyCmd}
                className="shrink-0 inline-flex items-center gap-1 rounded border border-slate-700 px-2 py-1 text-[11px] text-slate-300 hover:bg-slate-800"
              >
                {copiedCmd ? <Check className="h-3 w-3 text-emerald-400" /> : <Copy className="h-3 w-3" />}
                {copiedCmd ? 'Copied' : 'Copy'}
              </button>
            </div>
            <p className="text-[11px] text-slate-400">
              Includes <code className="text-amber-300">.github/workflows/build-release-apk.yml</code> for cloud APK builds and <code className="text-amber-300">keystore.properties.example</code> for consistent release upgrades.
            </p>
          </div>
        )}

        {/* Option 2: Admin Upload / Link Signed Release APK */}
        <div className="rounded-xl border border-slate-800 bg-[#090B10] p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <ShieldCheck className="h-4 w-4 text-emerald-400" />
              <span>Option 2: Publish Signed APK to This Dashboard</span>
            </div>
            {isAuthenticated && (
              <span className="text-[11px] font-medium text-emerald-400">Admin Unlocked</span>
            )}
          </div>

          {!isAuthenticated ? (
            <form onSubmit={handleAuthSubmit} className="space-y-2.5">
              <p className="text-xs text-slate-400">
                {adminStatus?.configured
                  ? 'Enter your admin passcode to upload a signed .apk or link a GitHub Release APK URL.'
                  : 'First-run setup: set an admin passcode (8+ chars) to protect dashboard APK uploads and release links.'}
              </p>
              <div className="flex flex-wrap gap-2">
                <div className="relative flex-1 min-w-[200px]">
                  <KeyRound className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-500" />
                  <input
                    type="password"
                    value={passcodeInput}
                    onChange={(e) => setPasscodeInput(e.target.value)}
                    placeholder={
                      adminStatus?.configured ? 'Enter admin passcode' : 'Create admin passcode (min 8 chars)'
                    }
                    className="w-full rounded-lg border border-slate-700 bg-[#11151E] py-2 pl-9 pr-3 text-xs text-white placeholder:text-slate-500 focus:border-red-500 focus:outline-none"
                  />
                </div>
                <button
                  type="submit"
                  disabled={busyAction === 'auth'}
                  className="rounded-lg bg-slate-700 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-600 disabled:opacity-60 transition-colors"
                >
                  {busyAction === 'auth'
                    ? 'Verifying...'
                    : adminStatus?.configured
                      ? 'Unlock Manager'
                      : 'Set Admin Passcode'}
                </button>
              </div>
            </form>
          ) : (
            <div className="space-y-3">
              <div className="flex flex-wrap items-center gap-3">
                <label className="inline-flex cursor-pointer items-center gap-2 rounded-lg bg-emerald-700 px-3.5 py-2 text-xs font-semibold text-white hover:bg-emerald-600 transition-colors">
                  <Upload className="h-3.5 w-3.5" />
                  <span>{busyAction === 'upload' ? 'Verifying & Uploading...' : 'Upload Signed .apk File'}</span>
                  <input
                    type="file"
                    accept=".apk,application/vnd.android.package-archive"
                    disabled={busyAction !== null}
                    onChange={handleApkFileUpload}
                    className="hidden"
                  />
                </label>

                {apkMeta?.available && (
                  <button
                    type="button"
                    disabled={busyAction !== null}
                    onClick={handleClearRelease}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#161B26] px-3 py-2 text-xs font-medium text-slate-300 hover:bg-slate-800"
                  >
                    <Trash2 className="h-3.5 w-3.5 text-red-400" />
                    Clear Hosted APK
                  </button>
                )}
              </div>

              <form onSubmit={handleLinkSubmit} className="flex flex-wrap gap-2">
                <div className="relative flex-1 min-w-[220px]">
                  <Link2 className="pointer-events-none absolute left-3 top-2.5 h-3.5 w-3.5 text-slate-500" />
                  <input
                    type="url"
                    value={linkInput}
                    onChange={(e) => setLinkInput(e.target.value)}
                    placeholder="https://github.com/.../BengaliLiveNewsTicker-v1.1.0-release.apk"
                    className="w-full rounded-lg border border-slate-700 bg-[#11151E] py-2 pl-9 pr-3 text-xs text-white placeholder:text-slate-500 focus:border-red-500 focus:outline-none"
                  />
                </div>
                <button
                  type="submit"
                  disabled={busyAction !== null || !linkInput.trim()}
                  className="rounded-lg border border-slate-700 bg-[#161B26] px-3.5 py-2 text-xs font-semibold text-slate-200 hover:bg-slate-800 disabled:opacity-50"
                >
                  {busyAction === 'link' ? 'Saving...' : 'Link HTTPS APK'}
                </button>
              </form>
            </div>
          )}

          {feedback && (
            <div
              className={`rounded-lg px-3 py-2 text-xs ${
                feedback.type === 'error'
                  ? 'border border-red-700/60 bg-red-950/50 text-red-200'
                  : 'border border-emerald-700/60 bg-emerald-950/50 text-emerald-200'
              }`}
            >
              {feedback.text}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
