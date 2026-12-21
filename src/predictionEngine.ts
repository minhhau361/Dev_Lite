export interface Prediction {
  firstPercent: number;
  secondPercent: number;
  firstText: string;
  secondText: string;
}

export const MIN_SESSIONS = 10;

export function predict(
  history: string[],
  nextBoolean: () => boolean = () => Math.random() < 0.5
): Prediction | null {
  const total = history.length;
  if (total < MIN_SESSIONS) return null;

  const lowCount = history.filter((item) => item === 'L').length;
  let first = Math.trunc((lowCount * 100) / total);
  if (first === 50) {
    first = nextBoolean() ? 53 : 47;
  }

  const second = 100 - first;

  return {
    firstPercent: first,
    secondPercent: second,
    firstText: `${first}%`,
    secondText: `${second}%`,
  };
}
