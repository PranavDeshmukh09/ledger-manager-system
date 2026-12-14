export function formatMoney(value: number | string | null | undefined, currency: string): string {
  if (value === null || value === undefined || value === '') {
    return `0.00 ${currency}`;
  }
  const numeric = typeof value === 'string' ? Number(value) : value;
  if (Number.isNaN(numeric)) {
    return `${value} ${currency}`;
  }
  const formatted = new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 4,
  }).format(numeric);
  return `${formatted} ${currency}`;
}

export function formatUtcTimestamp(iso: string | null | undefined): string {
  if (!iso) {
    return '-';
  }
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) {
    return iso;
  }
  return date.toISOString().replace('T', ' ').slice(0, 19) + ' UTC';
}

export function shortUuid(id: string | null | undefined): string {
  if (!id) {
    return '-';
  }
  return id.length > 8 ? id.slice(0, 8) : id;
}
