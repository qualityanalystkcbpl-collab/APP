import React, { useMemo, useState } from 'react';
import { ExternalLink, Search } from 'lucide-react';
import type { NewsArticle } from '../types/news';

interface NewsFeedPanelProps {
  articles: NewsArticle[];
  loading: boolean;
}

export const NewsFeedPanel: React.FC<NewsFeedPanelProps> = ({ articles, loading }) => {
  const [query, setQuery] = useState('');
  const [sourceFilter, setSourceFilter] = useState<string>('ALL');

  const sourceNames = useMemo(() => {
    const names = Array.from(new Set(articles.map((a) => a.sourceName)));
    return ['ALL', ...names];
  }, [articles]);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return articles.filter((a) => {
      if (sourceFilter !== 'ALL' && a.sourceName !== sourceFilter) return false;
      if (!q) return true;
      return a.title.toLowerCase().includes(q) || a.sourceName.toLowerCase().includes(q);
    });
  }, [articles, query, sourceFilter]);

  return (
    <section className="rounded-xl border border-slate-800 bg-[#11151E] p-5">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div>
          <h3 className="text-base font-semibold text-white">
            Latest Bengali Headlines ({filtered.length})
          </h3>
          <p className="text-xs text-slate-400">
            Merged, deduplicated, and sorted by publication timestamp. Click any headline to read the original article.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="relative">
            <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-slate-500" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search Bengali news..."
              className="rounded-lg border border-slate-700 bg-[#090B10] py-1.5 pl-8 pr-3 text-xs text-slate-100 placeholder:text-slate-500 focus:border-red-500 focus:outline-none"
            />
          </div>

          <select
            value={sourceFilter}
            onChange={(e) => setSourceFilter(e.target.value)}
            aria-label="Filter by news source"
            className="rounded-lg border border-slate-700 bg-[#090B10] px-2.5 py-1.5 text-xs text-slate-200 focus:border-red-500 focus:outline-none"
          >
            {sourceNames.map((name) => (
              <option key={name} value={name}>
                {name === 'ALL' ? 'All Sources' : name}
              </option>
            ))}
          </select>
        </div>
      </div>

      {loading && articles.length === 0 ? (
        <div className="space-y-2.5">
          {[1, 2, 3, 4, 5].map((idx) => (
            <div key={idx} className="h-14 animate-pulse rounded-lg bg-slate-800/50" />
          ))}
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-lg border border-slate-800 bg-[#090B10] p-6 text-center text-sm text-slate-400">
          No headlines match your current filter or enabled sources.
        </div>
      ) : (
        <div className="divide-y divide-slate-800/80">
          {filtered.map((article) => (
            <a
              key={article.id}
              href={article.url}
              target="_blank"
              rel="noopener noreferrer"
              className="group flex items-start justify-between gap-4 py-3 transition-colors hover:bg-slate-800/30 px-2 rounded-lg"
            >
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-center gap-2 text-xs text-slate-400">
                  <span className="font-medium text-slate-300">{article.sourceName}</span>
                  <span aria-hidden="true">·</span>
                  <span className="font-mono-tabular">{article.publishedDisplay}</span>
                  {article.breakingClassification !== 'NONE' && (
                    <>
                      <span aria-hidden="true">·</span>
                      <span
                        className={
                          article.breakingClassification === 'VERIFIED'
                            ? 'font-semibold text-red-400'
                            : 'font-semibold text-amber-300'
                        }
                      >
                        {article.breakingClassification === 'VERIFIED'
                          ? 'Verified Breaking'
                          : 'Breaking Candidate'}
                      </span>
                    </>
                  )}
                </div>
                <div className="mt-1 font-bengali text-sm font-medium leading-relaxed text-slate-100 group-hover:text-amber-200">
                  {article.title}
                </div>
              </div>
              <ExternalLink className="mt-1 h-4 w-4 shrink-0 text-slate-500 group-hover:text-slate-300" />
            </a>
          ))}
        </div>
      )}
    </section>
  );
};
