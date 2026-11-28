const DATE_LOCALE = 'es-ES';
const EMPTY_VALUE = '—';

const formatters = new Map<string, Intl.DateTimeFormat>();

function getFormatter(key: string, options: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
  const cached = formatters.get(key);
  if (cached) {
    return cached;
  }

  const formatter = new Intl.DateTimeFormat(DATE_LOCALE, options);
  formatters.set(key, formatter);
  return formatter;
}

function getShortDateFormatter(withYear: boolean): Intl.DateTimeFormat {
  return getFormatter(`short-date-${withYear}`, {
    day: 'numeric',
    month: 'short',
    ...(withYear ? { year: '2-digit' } : {}),
  });
}

function getShortDateTimeFormatter(withYear: boolean): Intl.DateTimeFormat {
  return getFormatter(`short-datetime-${withYear}`, {
    day: 'numeric',
    month: 'short',
    ...(withYear ? { year: '2-digit' } : {}),
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
}

function getLongDateFormatter(): Intl.DateTimeFormat {
  return getFormatter('long-date', {
    day: 'numeric',
    month: 'long',
    year: 'numeric',
  });
}

function getTimeFormatter(): Intl.DateTimeFormat {
  return getFormatter('time', {
    hour: 'numeric',
    minute: '2-digit',
    hour12: true,
  });
}

function parseDate(value: string | null | undefined): Date | null {
  if (!value) {
    return null;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? null : date;
}

function isCurrentYear(date: Date): boolean {
  return date.getFullYear() === new Date().getFullYear();
}

function startOfDay(date: Date): number {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
}

/** Diferencia en días calendario locales (-1 = ayer, 0 = hoy, 1 = mañana). */
function getDayOffset(date: Date): number {
  return Math.round((startOfDay(date) - startOfDay(new Date())) / 86_400_000);
}

function getRelativeLabel(date: Date): string | null {
  switch (getDayOffset(date)) {
    case -1:
      return 'Ayer';
    case 0:
      return 'Hoy';
    case 1:
      return 'Mañana';
    default:
      return null;
  }
}

/** Formatea una fecha como `27 nov` (año actual) o `12 nov 25` (otro año). */
export function formatDate(value: string | null | undefined): string {
  const date = parseDate(value);
  return date ? getShortDateFormatter(!isCurrentYear(date)).format(date) : EMPTY_VALUE;
}

/** Igual que `formatDate` pero añade la hora: `27 nov, 3:04 p. m.`. */
export function formatDateTime(value: string | null | undefined): string {
  const date = parseDate(value);
  return date ? getShortDateTimeFormatter(!isCurrentYear(date)).format(date) : EMPTY_VALUE;
}

/** Versión completa para tooltips: `27 de noviembre de 2026, 3:04 p. m.`. */
export function formatFullDate(value: string | null | undefined): string {
  const date = parseDate(value);
  if (!date) {
    return EMPTY_VALUE;
  }
  return `${getLongDateFormatter().format(date)}, ${getTimeFormatter().format(date)}`;
}

/** `Hoy`, `Ayer`, `Mañana` o la fecha corta (`27 nov` / `12 nov 25`). */
export function formatRelativeDate(value: string | null | undefined): string {
  const date = parseDate(value);
  if (!date) {
    return EMPTY_VALUE;
  }
  return getRelativeLabel(date) ?? getShortDateFormatter(!isCurrentYear(date)).format(date);
}

/** `Hoy, 3:04 p. m.`, `Ayer, 9:00 a. m.` o la fecha corta con hora. */
export function formatRelativeDateTime(value: string | null | undefined): string {
  const date = parseDate(value);
  if (!date) {
    return EMPTY_VALUE;
  }
  const relative = getRelativeLabel(date);
  return relative
    ? `${relative}, ${getTimeFormatter().format(date)}`
    : getShortDateTimeFormatter(!isCurrentYear(date)).format(date);
}
