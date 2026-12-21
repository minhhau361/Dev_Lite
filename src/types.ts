export type Token = 'L' | 'H';

export interface BigRoadCell {
  col: number;
  row: number;
  token: Token;
  sessionIndex: number; // 1-based
  streakLength: number;
  isTurn: boolean;
  isLatest: boolean;
}

export interface BeadCell {
  col: number;
  row: number;
  token: Token;
  sessionIndex: number; // 1-based
  isLatest: boolean;
}

export interface HistoryStats {
  total: number;
  lowCount: number;
  highCount: number;
  currentStreakToken: Token | null;
  currentStreakLength: number;
  maxLowStreak: number;
  maxHighStreak: number;
  dragonRuns: number;
}
