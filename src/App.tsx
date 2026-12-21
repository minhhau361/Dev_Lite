import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Dices, Loader2, Trash2, Undo2 } from 'lucide-react';
import { BeadPlateBoard } from './components/BeadPlateBoard';
import { BigRoadBoard } from './components/BigRoadBoard';
import { HistoryBeadStrip } from './components/HistoryBeadStrip';
import { ResultStage } from './components/ResultStage';
import { MIN_SESSIONS, predict, Prediction } from './predictionEngine';
import { computeStats, extractValidTokens, splitRawHistory } from './roadLogic';
import { Token } from './types';

const HISTORY_KEY = 'testlogic_history_v1';
const THINKING_DURATION_MS = 900;
const THINKING_STEP_MS = 300;
const THINKING_STEPS = [
  'Đang quét chuỗi L/H...',
  'Đang đối chiếu bệt...',
  'Đang tính tỷ lệ...',
];

function loadTokens(): Token[] {
  try {
    const raw = localStorage.getItem(HISTORY_KEY);
    if (!raw) return [];
    return extractValidTokens(splitRawHistory(raw)).tokens;
  } catch {
    return [];
  }
}

export default function App() {
  const [tokens, setTokens] = useState<Token[]>(loadTokens);
  const [prediction, setPrediction] = useState<Prediction | null>(null);
  const [errorText, setErrorText] = useState<string | null>(null);
  const [isThinking, setIsThinking] = useState(false);
  const [thinkingStep, setThinkingStep] = useState(0);

  const thinkingTimerRef = useRef<number | null>(null);
  const stepIntervalRef = useRef<number | null>(null);

  const clearThinkingTimers = useCallback(() => {
    if (thinkingTimerRef.current !== null) {
      window.clearTimeout(thinkingTimerRef.current);
      thinkingTimerRef.current = null;
    }
    if (stepIntervalRef.current !== null) {
      window.clearInterval(stepIntervalRef.current);
      stepIntervalRef.current = null;
    }
  }, []);

  useEffect(() => () => clearThinkingTimers(), [clearThinkingTimers]);

  useEffect(() => {
    try {
      localStorage.setItem(HISTORY_KEY, tokens.join(','));
    } catch {
      // Ignore quota errors
    }
  }, [tokens]);

  const stats = useMemo(() => computeStats(tokens), [tokens]);

  const appendToken = useCallback(
    (token: Token) => {
      if (isThinking) return;
      setTokens((prev) => [...prev, token]);
      setErrorText(null);
    },
    [isThinking]
  );

  const handleUndo = useCallback(() => {
    if (isThinking) return;
    setTokens((prev) => (prev.length === 0 ? prev : prev.slice(0, -1)));
    setErrorText(null);
  }, [isThinking]);

  const handleClear = useCallback(() => {
    clearThinkingTimers();
    setIsThinking(false);
    setThinkingStep(0);
    setTokens([]);
    setPrediction(null);
    setErrorText(null);
  }, [clearThinkingTimers]);

  const handlePredict = useCallback(() => {
    if (isThinking) return;
    clearThinkingTimers();

    if (tokens.length < MIN_SESSIONS) {
      setPrediction(null);
      setErrorText(`Cần ít nhất ${MIN_SESSIONS} phiên.`);
      return;
    }

    setErrorText(null);
    setIsThinking(true);
    setThinkingStep(0);

    stepIntervalRef.current = window.setInterval(() => {
      setThinkingStep((s) => Math.min(THINKING_STEPS.length - 1, s + 1));
    }, THINKING_STEP_MS);

    thinkingTimerRef.current = window.setTimeout(() => {
      clearThinkingTimers();
      setPrediction(predict(tokens));
      setIsThinking(false);
    }, THINKING_DURATION_MS);
  }, [isThinking, clearThinkingTimers, tokens]);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.metaKey || e.ctrlKey || e.altKey) return;
      const key = e.key.toLowerCase();
      if (key === 'l') {
        e.preventDefault();
        appendToken('L');
      } else if (key === 'h') {
        e.preventDefault();
        appendToken('H');
      } else if (key === 'backspace') {
        e.preventDefault();
        handleUndo();
      } else if (key === 'enter') {
        e.preventDefault();
        handlePredict();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [appendToken, handleUndo, handlePredict]);

  const hasData = tokens.length > 0 || !!prediction || !!errorText;

  return (
    <div className="flex h-dvh w-full flex-col overflow-hidden bg-[var(--bg)] text-[var(--text)]">
      <header className="safe-top shrink-0 border-b border-[var(--border)] bg-[var(--surface)]">
        <div className="mx-auto flex h-11 max-w-5xl items-center justify-between px-3 sm:px-4">
          <div className="flex items-baseline gap-1.5">
            <h1 className="text-base font-extrabold tracking-tight text-[var(--text)]">
              TestLogic
            </h1>
            <span className="font-num text-[11px] font-bold uppercase text-[var(--accent)]">
              Lite
            </span>
          </div>
          <span className="font-num text-xs text-[var(--text-muted)]">
            {stats.total} phiên ·{' '}
            <span className="text-[var(--low)]">{stats.lowCount}L</span>/
            <span className="text-[var(--high)]">{stats.highCount}H</span>
          </span>
        </div>
      </header>

      <main className="safe-bottom mx-auto flex min-h-0 w-full max-w-5xl flex-1 flex-col gap-2 overflow-hidden p-2 sm:p-3">
        <ResultStage
          prediction={prediction}
          errorText={errorText}
          isThinking={isThinking}
          thinkingStep={thinkingStep}
          thinkingStepText={THINKING_STEPS[thinkingStep]}
          stats={stats}
        />

        <HistoryBeadStrip tokens={tokens} />

        <div className="flex min-h-0 flex-1 flex-col gap-2 overflow-hidden">
          <BigRoadBoard tokens={tokens} />
          <BeadPlateBoard tokens={tokens} />
        </div>

        <section aria-label="Điều khiển" className="card shrink-0 p-2 sm:p-2.5">
          {/* Mobile layout */}
          <div className="flex flex-col gap-2 sm:hidden">
            <div className="grid grid-cols-2 gap-2">
              <button
                type="button"
                onClick={() => appendToken('L')}
                disabled={isThinking}
                className="btn h-12 flex-col gap-0 bg-[var(--low)] text-[var(--low-text)]"
              >
                <span className="text-base font-extrabold leading-none">Thêm L</span>
                <span className="text-[10px] font-semibold opacity-80">Thấp</span>
              </button>
              <button
                type="button"
                onClick={() => appendToken('H')}
                disabled={isThinking}
                className="btn h-12 flex-col gap-0 bg-[var(--high)] text-[var(--high-text)]"
              >
                <span className="text-base font-extrabold leading-none">Thêm H</span>
                <span className="text-[10px] font-semibold opacity-80">Cao</span>
              </button>
            </div>
            <div className="grid grid-cols-12 gap-2">
              <button
                type="button"
                onClick={handleUndo}
                disabled={tokens.length === 0 || isThinking}
                className="btn col-span-4 h-10 bg-[var(--neutral)] text-xs text-[var(--text)]"
              >
                <Undo2 className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Hoàn tác</span>
              </button>
              <button
                type="button"
                onClick={handleClear}
                disabled={!hasData}
                aria-label="Xóa toàn bộ phiên"
                className="btn col-span-3 h-10 bg-[var(--neutral)] text-xs text-[var(--text)]"
              >
                <Trash2 className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Xóa</span>
              </button>
              <button
                type="button"
                onClick={handlePredict}
                disabled={isThinking}
                className="btn col-span-5 h-10 bg-[var(--accent)] text-sm text-[var(--accent-text)]"
              >
                {isThinking ? (
                  <>
                    <Loader2 className="h-4 w-4 shrink-0 animate-spin" aria-hidden="true" />
                    <span className="text-xs">Đang tính...</span>
                  </>
                ) : (
                  <>
                    <Dices className="h-4 w-4 shrink-0" aria-hidden="true" />
                    <span>Dự đoán</span>
                  </>
                )}
              </button>
            </div>
          </div>

          {/* Tablet / Desktop layout */}
          <div className="hidden grid-cols-12 items-stretch gap-2.5 sm:grid">
            <button
              type="button"
              onClick={() => appendToken('L')}
              disabled={isThinking}
              className="btn col-span-3 h-12 flex-col gap-0 bg-[var(--low)] text-[var(--low-text)]"
            >
              <span className="text-lg font-extrabold leading-none">Thêm L</span>
              <span className="font-num text-[10px] font-semibold opacity-80">
                Thấp · Phím L
              </span>
            </button>
            <button
              type="button"
              onClick={handleUndo}
              disabled={tokens.length === 0 || isThinking}
              className="btn col-span-2 h-12 flex-col gap-0.5 bg-[var(--neutral)] text-xs text-[var(--text)]"
            >
              <Undo2 className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Hoàn tác</span>
            </button>
            <button
              type="button"
              onClick={handlePredict}
              disabled={isThinking}
              className="btn col-span-2 h-12 flex-col gap-0.5 bg-[var(--accent)] text-xs text-[var(--accent-text)]"
            >
              {isThinking ? (
                <>
                  <Loader2 className="h-4 w-4 shrink-0 animate-spin" aria-hidden="true" />
                  <span>Đang tính...</span>
                </>
              ) : (
                <>
                  <Dices className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>Dự đoán</span>
                </>
              )}
            </button>
            <button
              type="button"
              onClick={handleClear}
              disabled={!hasData}
              className="btn col-span-2 h-12 flex-col gap-0.5 bg-[var(--neutral)] text-xs text-[var(--text)]"
            >
              <Trash2 className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>Xóa hết</span>
            </button>
            <button
              type="button"
              onClick={() => appendToken('H')}
              disabled={isThinking}
              className="btn col-span-3 h-12 flex-col gap-0 bg-[var(--high)] text-[var(--high-text)]"
            >
              <span className="text-lg font-extrabold leading-none">Thêm H</span>
              <span className="font-num text-[10px] font-semibold opacity-80">
                Cao · Phím H
              </span>
            </button>
          </div>
        </section>

        <footer className="h-4 shrink-0 truncate text-center text-[10px] leading-4 text-[var(--text-subtle)]">
          Chỉ dùng để kiểm chứng logic · Không phải AI · Không đảm bảo thắng cược
        </footer>
      </main>
    </div>
  );
}
