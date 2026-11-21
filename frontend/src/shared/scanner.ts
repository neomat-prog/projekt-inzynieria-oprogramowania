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
export function addCodes(list: string[], input: string): string[] {
  const result = [...list];
  for (const code of parseCodes(input)) {
    if (!result.includes(code)) result.push(code);
  }
  return result;
}
