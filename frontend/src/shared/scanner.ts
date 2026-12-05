/**
 * A barcode scanner works like a keyboard: it types the code and presses Enter.
 * Codes are upper-cased; spaces, commas and new lines separate several codes.
 */
export function parseCodes(input: string): string[] {
  return input
    .split(/[\s,;]+/)
    .map((c) => c.trim().toUpperCase())
    .filter((c) => c.length > 0);
}

/** Adds codes to the list without duplicates, keeping the scan order. */
export const addCodes = (list: string[], input: string): string[] => [...new Set([...list, ...parseCodes(input)])];
