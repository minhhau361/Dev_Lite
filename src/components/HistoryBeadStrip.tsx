import { useEffect, useRef, useState } from 'react';
import { Token } from '../types';

export const MAX_HISTORY_BEADS = 15;

interface HistoryBeadStripProps {
  tokens: Token[];
}

export function HistoryBeadStrip({ tokens }: HistoryBeadStripProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [selectedSession, setSelectedSession] = useState<number | null>(null);

  const startOffset = Math.max(0, tokens.length - MAX_HISTORY_BEADS);
  const visibleTokens = tokens.slice(startOffset);

  useEffect(() => {
    const el = scrollRef.current;
    if (el && visibleTokens.length > 0) {
      el.scrollLeft = el.scrollWidth;
    }
  }, [tokens.length, visibleTokens.length]);

  useEffect(() => {
    if (
      selectedSession !== null &&
      (selectedSession <= startOffset || selectedSession > tokens.length)
    ) {
      setSelectedSession(null);
    }
  }, [tokens.length, startOffset, selectedSession]);

  const activeSession =
    selectedSession ?? (tokens.length > 0 ? tokens.length : null);
  const activeToken =
    activeSession !== null ? (tokens[activeSession - 1] ?? null) : null;

  return (
    <section
      aria-label="15 hạt lịch sử gần nhất"
      className="card flex shrink-0 flex-col gap-1 px-3 py-1.5 sm:px-3.5"
    >
      <div className="flex h-4 items-center justify-between gap-2">
        <div className="flex items-center gap-2 text-xs">
          <h2 className="font-bold text-[var(--text)]">Lịch sử hạt</h2>
          <span className="font-num text-[11px] text-[var(--text-muted)]">
            {visibleTokens.length}/{MAX_HISTORY_BEADS}
          </span>
        </div>
        <span className="font-num text-[11px] text-[var(--text-muted)]">
          {activeSession !== null && activeToken ? (
            <>
              #{activeSession}{' '}
              <strong
                style={{ color: activeToken === 'L' ? 'var(--low)' : 'var(--high)' }}
              >
                {activeToken}
              </strong>
            </>
          ) : (
            '—'
          )}
        </span>
      </div>

      <div
        ref={scrollRef}
        className="board-scroll flex h-10 items-center gap-1.5 overflow-x-auto overflow-y-hidden rounded-lg border border-[var(--border)] bg-[var(--grid-bg)] px-2"
      >
        {visibleTokens.length === 0 ? (
          <span className="whitespace-nowrap text-[11px] text-[var(--text-subtle)]">
            Chưa có phiên nào · Tối đa {MAX_HISTORY_BEADS} hạt gần nhất
          </span>
        ) : (
          visibleTokens.map((token, idx) => {
            const sessionNumber = startOffset + idx + 1;
            const isLow = token === 'L';
            const isSelected = selectedSession === sessionNumber;

            return (
              <button
                key={`${sessionNumber}-${token}`}
                type="button"
                onClick={() =>
                  setSelectedSession((prev) =>
                    prev === sessionNumber ? null : sessionNumber
                  )
                }
                title={`Phiên #${sessionNumber}: ${token}`}
                aria-label={`Phiên ${sessionNumber}, ${token}`}
                className="flex h-7 w-7 shrink-0 cursor-pointer items-center justify-center rounded-full text-[11px] font-extrabold leading-none"
                style={{
                  backgroundColor: isLow ? 'var(--low)' : 'var(--high)',
                  color: isLow ? 'var(--low-text)' : 'var(--high-text)',
                  outline: isSelected ? '2px solid var(--accent)' : undefined,
                  outlineOffset: isSelected ? '1px' : undefined,
                }}
              >
                {token}
              </button>
            );
          })
        )}
      </div>
    </section>
  );
}
