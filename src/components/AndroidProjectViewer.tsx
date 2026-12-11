import React, { useEffect, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderTree, ShieldCheck, Terminal } from 'lucide-react';
import { isSafeApkHref } from './ApkDownloadModal';
import type { AndroidProjectFile, ApkReleaseMetadata } from '../types/news';

interface AndroidProjectViewerProps {
  apkMeta: ApkReleaseMetadata | null;
  onOpenApkModal: () => void;
}

export const AndroidProjectViewer: React.FC<AndroidProjectViewerProps> = ({
  apkMeta,
  onOpenApkModal,
}) => {
  const safeApkHref = isSafeApkHref(apkMeta?.downloadUrl);
  const [files, setFiles] = useState<AndroidProjectFile[]>([]);
  const [selectedPath, setSelectedPath] = useState<string>(
    'app/src/main/java/com/bengalilivenews/ticker/service/OverlayManager.kt'
  );
  const [fileContent, setFileContent] = useState<string>('');
  const [loadingFile, setLoadingFile] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    fetch('/api/android-project/tree')
      .then((res) => res.json())
      .then((data) => {
        if (Array.isArray(data.files)) {
          setFiles(data.files);
        }
      })
      .catch(() => {});
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    setLoadingFile(true);
    fetch(`/api/android-project/file?path=${encodeURIComponent(selectedPath)}`)
      .then((res) => res.json())
      .then((data) => {
        setFileContent(typeof data.content === 'string' ? data.content : '');
      })
      .catch(() => setFileContent(''))
      .finally(() => setLoadingFile(false));
  }, [selectedPath]);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(fileContent);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore clipboard failures
    }
  };

  return (
    <div className="space-y-5">
      {/* Build & Signed Release APK Generation Instructions Banner */}
      <div className="rounded-xl border border-slate-800 bg-[#11151E] p-5 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="max-w-2xl space-y-1.5">
            <h2 className="text-base font-semibold text-white">
              Native Android Studio Project &amp; Signed Release APK Build
            </h2>
            <p className="text-xs leading-relaxed text-slate-300">
              All native Kotlin files, Gradle Kotlin DSL scripts (<code className="text-amber-300">minSdk 26</code>,{' '}
              <code className="text-amber-300">targetSdk 35</code>, <code className="text-amber-300">applicationId com.bengalilivenews.ticker</code>),
              and secure release signing configuration (<code className="text-amber-300">keystore.properties.example</code> + GitHub Actions workflow) are included. Private keystores and passwords are never stored in or distributed with this project.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2 shrink-0">
            {apkMeta?.available && safeApkHref ? (
              <a
                href={safeApkHref}
                download={apkMeta.fileName}
                className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-xs font-bold text-white hover:bg-emerald-500 transition-colors whitespace-nowrap shrink-0"
              >
                <Download className="h-4 w-4" />
                Download Signed APK ({apkMeta.versionName})
              </a>
            ) : (
              <button
                type="button"
                onClick={onOpenApkModal}
                className="inline-flex items-center gap-2 rounded-lg bg-emerald-600 px-4 py-2.5 text-xs font-bold text-white hover:bg-emerald-500 transition-colors whitespace-nowrap shrink-0"
              >
                <Download className="h-4 w-4" />
                Download / Publish APK
              </button>
            )}
            <a
              href="/api/android-project/download"
              className="inline-flex items-center gap-2 rounded-lg bg-red-600 px-4 py-2.5 text-xs font-semibold text-white hover:bg-red-500 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="h-4 w-4" />
              Download Android Studio ZIP
            </a>
          </div>
        </div>

        <div className="grid grid-cols-1 gap-3 rounded-lg border border-slate-800 bg-[#090B10] p-4 text-xs text-slate-300 md:grid-cols-2">
          <div className="space-y-1.5">
            <div className="flex items-center gap-2 font-semibold text-amber-300">
              <Terminal className="h-4 w-4 shrink-0" />
              <span>1. Build &amp; Sign Release APK Locally</span>
            </div>
            <pre className="overflow-x-auto text-[11px] leading-relaxed text-slate-300 font-mono-tabular">
{`cp keystore.properties.example keystore.properties
gradle assembleRelease
apksigner verify --verbose app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk`}
            </pre>
          </div>

          <div className="space-y-1.5">
            <div className="flex items-center gap-2 font-semibold text-emerald-400">
              <ShieldCheck className="h-4 w-4 shrink-0" />
              <span>2. Host Signed APK for Dashboard Download</span>
            </div>
            <p className="text-[11px] leading-relaxed text-slate-300">
              Place your compiled signed release APK at{' '}
              <code className="text-amber-300">android-project/release/BengaliLiveNewsTicker-v1.1.0-release.apk</code>{' '}
              (or set <code className="text-amber-300">RELEASE_APK_URL</code> from your CI release pipeline). The dashboard{' '}
              <strong>DOWNLOAD APK</strong> button automatically activates with the verified version, file size, and build date.
            </p>
          </div>
        </div>
      </div>

      {/* File Tree + Code Viewer */}
      <div className="grid grid-cols-1 gap-4 lg:grid-cols-12">
        <div className="rounded-xl border border-slate-800 bg-[#11151E] p-4 lg:col-span-4">
          <div className="mb-3 flex items-center gap-2 text-xs font-semibold text-slate-200">
            <FolderTree className="h-4 w-4 text-red-400" />
            <span>Project Files ({files.length})</span>
          </div>

          <div className="max-h-[540px] space-y-1 overflow-y-auto pr-1">
            {files.map((file) => {
              const active = file.path === selectedPath;
              const shortName = file.path.split('/').pop() || file.path;
              return (
                <button
                  key={file.path}
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`flex w-full items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-xs transition-colors ${
                    active
                      ? 'bg-red-600/20 text-amber-200 border border-red-500/40'
                      : 'text-slate-300 hover:bg-slate-800/70'
                  }`}
                >
                  <span className="truncate font-mono-tabular" title={file.path}>
                    {shortName}
                  </span>
                  <span className="shrink-0 text-[11px] text-slate-500 font-mono-tabular">
                    {(file.size / 1024).toFixed(1)}k
                  </span>
                </button>
              );
            })}
          </div>
        </div>

        <div className="rounded-xl border border-slate-800 bg-[#11151E] p-4 lg:col-span-8">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-3">
            <div className="flex items-center gap-2 min-w-0">
              <FileCode2 className="h-4 w-4 shrink-0 text-amber-300" />
              <span className="truncate text-xs font-mono-tabular text-slate-200">
                {selectedPath}
              </span>
            </div>

            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-700 bg-[#161B26] px-2.5 py-1 text-xs font-medium text-slate-200 hover:bg-slate-800 transition-colors whitespace-nowrap shrink-0"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
              {copied ? 'Copied' : 'Copy'}
            </button>
          </div>

          <pre className="max-h-[520px] overflow-auto rounded-lg bg-[#090B10] p-4 text-xs leading-relaxed text-slate-200 font-mono-tabular">
            <code>{loadingFile ? 'Loading source file...' : fileContent}</code>
          </pre>
        </div>
      </div>
    </div>
  );
};
