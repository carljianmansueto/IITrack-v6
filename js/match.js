/**
 * Smart auto-matching between Lost and Found reports.
 * Score = 2 (same category) + 2 (same location) + up to 3 (shared keywords, simple word overlap).
 * A pair is a "possible match" when score >= 4 and it shares the category or at least two keywords.
 */
const STOP = new Set(['the','and','with','for','has','have','are','was','from','that','this','near','inside','left','found','lost',
  'its','some','one','two','three','after','before','into','onto','but','not','you','your','mine','there','their','very','just','like',
  'small','big','item','items','campus','room','building']);
export const MAX_SCORE = 7;

export function keywords(item) {
  const words = `${item.name || ''} ${item.description || ''}`.toLowerCase().match(/[a-z0-9]+/g) || [];
  return new Set(words.map((w) => (w.length > 3 && w.endsWith('s') ? w.slice(0, -1) : w)).filter((w) => w.length >= 3 && !STOP.has(w)));
}

export function matchScore(a, b) {
  const kb = keywords(b), shared = [...keywords(a)].filter((w) => kb.has(w));
  const place = (i) => (i.location === 'Others' ? `others:${String(i.locationDetail || '').trim().toLowerCase()}` : i.location);
  const sameCategory = a.category === b.category, sameLocation = place(a) === place(b);
  const score = (sameCategory ? 2 : 0) + (sameLocation ? 2 : 0) + Math.min(3, shared.length);
  return { score, shared, sameCategory, sameLocation, percent: Math.round((score / MAX_SCORE) * 100) };
}

export function isMatch(result) {
  return result.score >= 4 && (result.sameCategory || result.shared.length >= 2);
}

/** Opposite type, a different student, and still open. Best matches first. */
export function findMatches(item, items) {
  if (!item || item.status !== 'Open') return [];
  return items
    .filter((other) => other.id !== item.id && other.type !== item.type && other.ownerId !== item.ownerId && other.status === 'Open')
    .map((other) => ({ item: other, ...matchScore(item, other) }))
    .filter(isMatch)
    .sort((x, y) => y.score - x.score);
}
