import { BeadCell, BigRoadCell, HistoryStats, Token } from './types';

export const ROAD_ROWS = 6;

export function splitRawHistory(raw: string): string[] {
  return raw
    .split(/[,\s]+/)
    .map((item) => item.trim())
    .filter((item) => item.length > 0);
}

export function extractValidTokens(rawHistory: string[]): {
  tokens: Token[];
  ignoredCount: number;
} {
  const tokens: Token[] = [];
  let ignoredCount = 0;

  for (const item of rawHistory) {
    const upper = item.toUpperCase();
    if (upper === 'L' || upper === 'H') {
      tokens.push(upper);
    } else {
      ignoredCount += 1;
    }
  }

  return { tokens, ignoredCount };
}

/**
 * Authentic Big Road (Bảng Đường Rồng) layout algorithm:
 * - Consecutive identical outcomes stack vertically down a column.
 * - When hitting row 5 (bottom) or an occupied cell below, the run turns right ("dragon tail").
 * - When switching L <-> H, a new run starts at row 0 of the next free column after the previous run's origin column.
 */
export function buildBigRoad(
  tokens: Token[],
  rows: number = ROAD_ROWS
): { cells: BigRoadCell[]; columns: number } {
  if (tokens.length === 0) {
    return { cells: [], columns: 0 };
  }

  const occupied = new Set<string>();
  const cells: BigRoadCell[] = [];

  let prevToken: Token | null = null;
  let originCol = -1;
  let curCol = 0;
  let curRow = 0;
  let streakLength = 0;
  let maxCol = 0;

  const key = (c: number, r: number) => `${c},${r}`;

  tokens.forEach((token, idx) => {
    const sessionIndex = idx + 1;
    const isLatest = idx === tokens.length - 1;
    let isTurn = false;

    if (prevToken === null) {
      originCol = 0;
      curCol = 0;
      curRow = 0;
      streakLength = 1;
    } else if (token === prevToken) {
      streakLength += 1;
      const nextRow = curRow + 1;
      if (nextRow < rows && !occupied.has(key(curCol, nextRow))) {
        curRow = nextRow;
      } else {
        curCol += 1;
        isTurn = true;
      }
    } else {
      let nextOrigin = originCol + 1;
      while (occupied.has(key(nextOrigin, 0))) {
        nextOrigin += 1;
      }
      originCol = nextOrigin;
      curCol = nextOrigin;
      curRow = 0;
      streakLength = 1;
    }

    occupied.add(key(curCol, curRow));
    if (curCol > maxCol) maxCol = curCol;

    cells.push({
      col: curCol,
      row: curRow,
      token,
      sessionIndex,
      streakLength,
      isTurn,
      isLatest,
    });

    prevToken = token;
  });

  return { cells, columns: maxCol + 1 };
}

/**
 * Authentic Bead Plate (Bảng Hạt) layout algorithm:
 * Fills top-to-bottom in columns of 6 rows.
 */
export function buildBeadPlate(
  tokens: Token[],
  rows: number = ROAD_ROWS
): { cells: BeadCell[]; columns: number } {
  if (tokens.length === 0) {
    return { cells: [], columns: 0 };
  }

  const cells: BeadCell[] = tokens.map((token, idx) => ({
    col: Math.floor(idx / rows),
    row: idx % rows,
    token,
    sessionIndex: idx + 1,
    isLatest: idx === tokens.length - 1,
  }));

  return {
    cells,
    columns: Math.ceil(tokens.length / rows),
  };
}

export function computeStats(tokens: Token[]): HistoryStats {
  let lowCount = 0;
  let highCount = 0;
  let maxLowStreak = 0;
  let maxHighStreak = 0;
  let dragonRuns = 0;

  let runToken: Token | null = null;
  let runLen = 0;

  for (const token of tokens) {
    if (token === 'L') lowCount += 1;
    else highCount += 1;

    if (token === runToken) {
      runLen += 1;
    } else {
      if (runLen >= 4) dragonRuns += 1;
      runToken = token;
      runLen = 1;
    }

    if (token === 'L' && runLen > maxLowStreak) maxLowStreak = runLen;
    if (token === 'H' && runLen > maxHighStreak) maxHighStreak = runLen;
  }

  if (runLen >= 4) dragonRuns += 1;

  return {
    total: tokens.length,
    lowCount,
    highCount,
    currentStreakToken: runToken,
    currentStreakLength: runLen,
    maxLowStreak,
    maxHighStreak,
    dragonRuns,
  };
}
