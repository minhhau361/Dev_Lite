import { useEffect, useMemo, useRef, useState } from 'react';
import { buildBigRoad, ROAD_ROWS } from '../roadLogic';
import { BigRoadCell, Token } from '../types';

interface BigRoadBoardProps {
  tokens: Token[];
}

const MIN_VISIBLE_COLS = 18;
const RESERVED_SCROLLBAR_PX = 8;

export function BigRoadBoard({ tokens }: BigRoadBoardProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [selectedCell, setSelectedCell] = useState<BigRoadCell | null>(null);
  const [cellSize, setCellSize] = useState<number>(28);
  const [containerWidth, setContainerWidth] = useState<number>(0);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el) return;

    const updateSize = () => {
      if (el.clientWidth > 0) setContainerWidth(el.clientWidth);
      const availableH = el.clientHeight - RESERVED_SCROLLBAR_PX;
      if (availableH > 0) {
        setCellSize(Math.max(20, Math.min(44, Math.floor(availableH / ROAD_ROWS))));
      }
    };

    updateSize();
    const observer = new ResizeObserver(updateSize);
    observer.observe(el);
    return () => observer.disconnect();
  }, []);

  const { cells, columns } = useMemo(() => buildBigRoad(tokens, ROAD_ROWS), [tokens]);

  const minColsForWidth =
    containerWidth > 0 && cellSize > 0
      ? Math.max(MIN_VISIBLE_COLS, Math.floor(containerWidth / cellSize))
      : MIN_VISIBLE_COLS;
  const totalCols = Math.max(minColsForWidth, columns + 3);

  const connectors = useMemo(() => {
    const segs: {
      key: string;
      x1: number;
      y1: number;
      x2: number;
      y2: number;
      token: Token;
      isDragon: boolean;
    }[] = [];

    for (let i = 1; i < cells.length; i++) {
      const prev = cells[i - 1];
      const curr = cells[i];
      if (curr.token === prev.token && curr.streakLength > 1) {
        segs.push({
          key: `${prev.sessionIndex}-${curr.sessionIndex}`,
          x1: prev.col * cellSize + cellSize / 2,
          y1: prev.row * cellSize + cellSize / 2,
          x2: curr.col * cellSize + cellSize / 2,
          y2: curr.row * cellSize + cellSize / 2,
          token: curr.token,
          isDragon: curr.streakLength >= 4,
        });
      }
    }
    return segs;
  }, [cells, cellSize]);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el || cells.length === 0) return;
    const latest = cells[cells.length - 1];
    const targetX = (latest.col + 2) * cellSize - el.clientWidth;
    if (targetX > el.scrollLeft) {
      el.scrollLeft = Math.max(0, targetX);
    }
  }, [cells, cellSize]);

  useEffect(() => {
    if (selectedCell && selectedCell.sessionIndex > tokens.length) {
      setSelectedCell(null);
    }
  }, [tokens.length, selectedCell]);

  const activeCell =
    selectedCell ?? (cells.length > 0 ? cells[cells.length - 1] : null);
  const gridWidth = totalCols * cellSize;
  const gridHeight = ROAD_ROWS * cellSize;
  const nodePx = Math.max(14, Math.round(cellSize * 0.72));
  const fontPx = cellSize < 26 ? 9 : cellSize < 34 ? 10 : 12;

  return (
    <section
      aria-label="Bảng Đường Rồng"
      className="card flex min-h-0 flex-1 flex-col overflow-hidden px-3 py-1.5 sm:px-3.5"
    >
      <div className="mb-1 flex h-4 shrink-0 items-center justify-between gap-2 text-xs">
        <div className="flex items-center gap-2">
          <h2 className="font-bold text-[var(--text)]">Đường Rồng</h2>
          <span className="hidden text-[11px] text-[var(--text-muted)] sm:inline">
            Big Road · 6 hàng
          </span>
        </div>
        <span className="font-num text-[11px] text-[var(--text-muted)]">
          {activeCell ? (
            <>
              #{activeCell.sessionIndex}{' '}
              <strong
                style={{ color: activeCell.token === 'L' ? 'var(--low)' : 'var(--high)' }}
              >
                {activeCell.token}
              </strong>{' '}
              · ×{activeCell.streakLength}
              {activeCell.isTurn ? ' ↳' : ''}
            </>
          ) : (
            'Chờ phiên'
          )}
        </span>
      </div>

      <div
        ref={scrollRef}
        className="board-scroll relative flex min-h-0 flex-1 items-center overflow-x-auto overflow-y-hidden rounded-lg border border-[var(--border)] bg-[var(--grid-bg)]"
      >
        <div
          className="relative shrink-0"
          style={{
            width: `${gridWidth}px`,
            height: `${gridHeight}px`,
            backgroundImage:
              'linear-gradient(to right, var(--grid-line) 1px, transparent 1px), linear-gradient(to bottom, var(--grid-line) 1px, transparent 1px)',
            backgroundSize: `${cellSize}px ${cellSize}px`,
          }}
        >
          <svg
            aria-hidden="true"
            width={gridWidth}
            height={gridHeight}
            className="pointer-events-none absolute inset-0"
          >
            {connectors.map((seg) => (
              <line
                key={seg.key}
                x1={seg.x1}
                y1={seg.y1}
                x2={seg.x2}
                y2={seg.y2}
                stroke={seg.token === 'L' ? 'var(--low)' : 'var(--high)'}
                strokeOpacity={seg.isDragon ? 0.7 : 0.35}
                strokeWidth={seg.isDragon ? 2.5 : 1.5}
              />
            ))}
          </svg>

          {cells.map((cell) => {
            const isLow = cell.token === 'L';
            const isSelected = selectedCell?.sessionIndex === cell.sessionIndex;

            return (
              <button
                key={`${cell.sessionIndex}-${cell.token}`}
                type="button"
                onClick={() =>
                  setSelectedCell((prev) =>
                    prev?.sessionIndex === cell.sessionIndex ? null : cell
                  )
                }
                title={`Phiên #${cell.sessionIndex}: ${cell.token} (Chuỗi ${cell.streakLength}${
                  cell.isTurn ? ' · Rẽ đuôi rồng' : ''
                })`}
                aria-label={`Phiên ${cell.sessionIndex}, ${cell.token}, chuỗi ${cell.streakLength}`}
                className="absolute flex cursor-pointer items-center justify-center"
                style={{
                  left: `${cell.col * cellSize}px`,
                  top: `${cell.row * cellSize}px`,
                  width: `${cellSize}px`,
                  height: `${cellSize}px`,
                }}
              >
                <span
                  className="font-num flex items-center justify-center rounded-full border-2 font-bold leading-none"
                  style={{
                    width: `${nodePx}px`,
                    height: `${nodePx}px`,
                    fontSize: `${fontPx}px`,
                    borderColor: isLow ? 'var(--low)' : 'var(--high)',
                    backgroundColor: isLow ? 'var(--low-soft)' : 'var(--high-soft)',
                    color: isLow ? 'var(--low)' : 'var(--high)',
                    outline:
                      isSelected || cell.isLatest
                        ? '2px solid var(--accent)'
                        : undefined,
                    outlineOffset: isSelected || cell.isLatest ? '1px' : undefined,
                  }}
                >
                  {cell.token}
                </span>
              </button>
            );
          })}
        </div>
      </div>
    </section>
  );
}
