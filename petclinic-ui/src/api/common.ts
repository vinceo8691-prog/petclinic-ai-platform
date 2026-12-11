export interface LoadStatusProps {
  isPending: boolean
  error: Error | null
  onRetry: () => void
}

/** The route param as an id, or undefined when it is not a whole number (so no request is made). */
export function parseId(value: string | undefined): number | undefined {
  return value !== undefined && /^\d+$/.test(value) ? Number(value) : undefined
}


