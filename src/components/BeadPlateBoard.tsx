import { useEffect, useMemo, useRef, useState } from 'react';
import { buildBeadPlate, ROAD_ROWS } from '../roadLogic';
import { BeadCell, Token } from '../types';

interface BeadPlateBoardProps {
  tokens: Token[];
}

const MIN_VISIBLE_COLS = 18;
const RESERVED_SCROLLBAR_PX = 8;

export function BeadPlateBoard({ tokens }: BeadPlateBoardProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [selectedCell, setSelectedCell] = useState<BeadCell | null>(null);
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

  const { cells, columns } = useMemo(() => buildBeadPlate(tokens, ROAD_ROWS), [tokens]);

  const minColsForWidth =
    containerWidth > 0 && cellSize > 0
      ? Math.max(MIN_VISIBLE_COLS, Math.floor(containerWidth / cellSize))
      : MIN_VISIBLE_COLS;
  const totalCols = Math.max(minColsForWidth, columns + 2);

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
  const beadPx = Math.max(15, Math.round(cellSize * 0.76));
  const fontPx = cellSize < 26 ? 9 : cellSize < 34 ? 11 : 13;

  return (
    <section
      aria-label="Bảng Hạt"
      className="card flex min-h-0 flex-1 flex-col overflow-hidden px-3 py-1.5 sm:px-3.5"
    >
      <div className="mb-1 flex h-4 shrink-0 items-center justify-between gap-2 text-xs">
        <div className="flex items-center gap-2">
          <h2 className="font-bold text-[var(--text)]">Bảng Hạt</h2>
          <span className="hidden text-[11px] text-[var(--text-muted)] sm:inline">
            Bead Plate · Cột 6 hàng
          </span>
        </div>
        <span className="font-num text-[11px] text-[var(--text-muted)]">
          {activeCell ? (
            <>
              #{activeCell.sessionIndex}{' '}
              <strong
                style={{ color: activeCell.token === 'L' ? 'var(--low)' : 'var(--high)' }}
              >
                {activeCell.token === 'L' ? 'L (Thấp)' : 'H (Cao)'}
              </strong>
            </>
          ) : (
            '0 phiên'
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
                title={`Phiên #${cell.sessionIndex}: ${cell.token}`}
                aria-label={`Phiên ${cell.sessionIndex}, kết quả ${cell.token}`}
                className="absolute flex cursor-pointer items-center justify-center"
                style={{
                  left: `${cell.col * cellSize}px`,
                  top: `${cell.row * cellSize}px`,
                  width: `${cellSize}px`,
                  height: `${cellSize}px`,
                }}
              >
                <span
                  className="flex items-center justify-center rounded-full font-extrabold leading-none"
                  style={{
                    width: `${beadPx}px`,
                    height: `${beadPx}px`,
                    fontSize: `${fontPx}px`,
                    backgroundColor: isLow ? 'var(--low)' : 'var(--high)',
                    color: isLow ? 'var(--low-text)' : 'var(--high-text)',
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
