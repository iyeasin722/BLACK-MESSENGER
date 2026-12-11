export interface PaginationQuery {
  limit: number;
  offset: number;
  before?: string;
}

export function parsePagination(limitRaw?: unknown, offsetRaw?: unknown, maxLimit = 100): PaginationQuery {
  const parsedLimit =
    typeof limitRaw === 'string'
      ? Number.parseInt(limitRaw, 10)
      : typeof limitRaw === 'number'
        ? limitRaw
        : 30;
  const parsedOffset =
    typeof offsetRaw === 'string'
      ? Number.parseInt(offsetRaw, 10)
      : typeof offsetRaw === 'number'
        ? offsetRaw
        : 0;

  const limit = Number.isFinite(parsedLimit) ? Math.min(Math.max(parsedLimit, 1), maxLimit) : 30;
  const offset = Number.isFinite(parsedOffset) ? Math.max(parsedOffset, 0) : 0;

  return { limit, offset };
}
