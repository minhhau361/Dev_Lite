import { MIN_SESSIONS, Prediction } from '../predictionEngine';
import { HistoryStats } from '../types';

interface ResultStageProps {
  prediction: Prediction | null;
  errorText: string | null;
  isThinking: boolean;
  thinkingStep: number;
  thinkingStepText: string;
  stats: HistoryStats;
}

export function ResultStage({
  prediction,
  errorText,
  isThinking,
  thinkingStep,
  thinkingStepText,
  stats,
}: ResultStageProps) {
  const isReady = stats.total >= MIN_SESSIONS;
  const progressRatio = Math.min(100, Math.round((stats.total / MIN_SESSIONS) * 100));

  const lLeads = !!prediction && !isThinking && prediction.firstPercent > prediction.secondPercent;
  const hLeads = !!prediction && !isThinking && prediction.secondPercent > prediction.firstPercent;
  const delta = prediction ? Math.abs(prediction.firstPercent - prediction.secondPercent) : 0;

  const statusText = errorText
    ? errorText
    : prediction
      ? lLeads
        ? `Ưu tiên L (+${delta}%)`
        : hLeads
          ? `Ưu tiên H (+${delta}%)`
          : 'Cân bằng 50 / 50'
      : isReady
        ? 'Đủ 10 phiên · Nhấn Dự đoán'
        : `Cần thêm ${MIN_SESSIONS - stats.total} phiên`;

  const streakText =
    stats.currentStreakToken && stats.currentStreakLength >= 2
      ? `${stats.currentStreakLength >= 4 ? 'Rồng ' : 'Chuỗi '}${stats.currentStreakToken}×${stats.currentStreakLength}`
      : '—';

  return (
    <section aria-label="Kết quả dự đoán" className="card flex shrink-0 flex-col overflow-hidden">
      <div
        id="resultText"
        className="flex min-h-[68px] items-center gap-3 px-3.5 py-2.5 sm:min-h-[82px] sm:gap-5 sm:px-5 sm:py-3"
      >
        {isThinking ? (
          <div
            role="status"
            aria-live="polite"
            className="flex w-full flex-col items-center justify-center gap-2 py-0.5"
          >
            <div className="flex items-center gap-2 text-xs font-semibold text-[var(--accent)]">
              <span className="flex items-center gap-1" aria-hidden="true">
                <span className="lite-dot h-1.5 w-1.5 rounded-full bg-[var(--low)]" />
                <span
                  className="lite-dot h-1.5 w-1.5 rounded-full bg-[var(--accent)]"
                  style={{ animationDelay: '150ms' }}
                />
                <span
                  className="lite-dot h-1.5 w-1.5 rounded-full bg-[var(--high)]"
                  style={{ animationDelay: '300ms' }}
                />
              </span>
              <span className="font-num">{thinkingStepText}</span>
            </div>

            <div className="relative h-2 w-full max-w-md overflow-hidden rounded-full bg-[var(--grid-bg)]">
              <div className="lite-sweep h-full w-1/3 rounded-full bg-[var(--accent)]" />
            </div>

            <div className="flex items-center gap-1.5" aria-hidden="true">
              {[0, 1, 2].map((i) => (
                <span
                  key={i}
                  className="h-1 w-5 rounded-full"
                  style={{
                    backgroundColor:
                      i <= thinkingStep ? 'var(--accent)' : 'var(--border-strong)',
                  }}
                />
              ))}
            </div>
          </div>
        ) : (
          <>
            <div className="w-[74px] shrink-0 sm:w-[108px]">
              <div className="flex items-center gap-1.5 text-[11px] font-semibold text-[var(--text-muted)]">
                <span className="h-2 w-2 rounded-full bg-[var(--low)]" />
                <span>L · Thấp</span>
              </div>
              <div
                className="font-num text-2xl font-extrabold leading-tight sm:text-4xl"
                style={{ color: prediction ? 'var(--low)' : 'var(--text-subtle)' }}
              >
                {prediction ? prediction.firstText : '--%'}
              </div>
            </div>

            <div className="flex min-w-0 flex-1 flex-col gap-1.5">
              <span
                className="truncate text-center text-xs font-semibold"
                style={{
                  color: errorText
                    ? 'var(--high)'
                    : lLeads
                      ? 'var(--low)'
                      : hLeads
                        ? 'var(--high)'
                        : 'var(--text-muted)',
                }}
              >
                {statusText}
              </span>
              <div className="relative h-3 w-full overflow-hidden rounded-full bg-[var(--grid-bg)] sm:h-4">
                {prediction ? (
                  <div className="flex h-full w-full">
                    <div
                      className="h-full bg-[var(--low)]"
                      style={{ width: `${prediction.firstPercent}%` }}
                    />
                    <div
                      className="h-full bg-[var(--high)]"
                      style={{ width: `${prediction.secondPercent}%` }}
                    />
                  </div>
                ) : (
                  <div
                    className="h-full rounded-full"
                    style={{
                      width: `${progressRatio}%`,
                      backgroundColor: isReady ? 'var(--accent)' : 'var(--border-strong)',
                    }}
                  />
                )}
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute inset-y-0 left-1/2 w-[2px] -translate-x-1/2 bg-black/55"
                />
              </div>
            </div>

            <div className="w-[74px] shrink-0 text-right sm:w-[108px]">
              <div className="flex items-center justify-end gap-1.5 text-[11px] font-semibold text-[var(--text-muted)]">
                <span>H · Cao</span>
                <span className="h-2 w-2 rounded-full bg-[var(--high)]" />
              </div>
              <div
                className="font-num text-2xl font-extrabold leading-tight sm:text-4xl"
                style={{ color: prediction ? 'var(--high)' : 'var(--text-subtle)' }}
              >
                {prediction ? prediction.secondText : '--%'}
              </div>
            </div>
          </>
        )}
      </div>

      <div className="font-num flex h-7 items-center justify-between gap-2 border-t border-[var(--border)] bg-[var(--grid-bg)] px-3.5 text-[11px] text-[var(--text-muted)] sm:px-5">
        <div className="flex items-center gap-2.5 truncate">
          <span>
            Tổng <strong className="text-[var(--text)]">{stats.total}</strong>
          </span>
          <span>
            <strong className="text-[var(--low)]">{stats.lowCount}L</strong>
            {' / '}
            <strong className="text-[var(--high)]">{stats.highCount}H</strong>
          </span>
          <span className="hidden sm:inline">
            Bệt max <strong className="text-[var(--low)]">{stats.maxLowStreak}</strong>/
            <strong className="text-[var(--high)]">{stats.maxHighStreak}</strong>
          </span>
        </div>
        <div className="flex shrink-0 items-center gap-2.5">
          <span className="hidden sm:inline">
            Rồng <strong className="text-[var(--text)]">{stats.dragonRuns}</strong>
          </span>
          <span
            className="font-semibold"
            style={{
              color:
                stats.currentStreakToken && stats.currentStreakLength >= 2
                  ? stats.currentStreakToken === 'L'
                    ? 'var(--low)'
                    : 'var(--high)'
                  : 'var(--text-subtle)',
            }}
          >
            {streakText}
          </span>
        </div>
      </div>
    </section>
  );
}
