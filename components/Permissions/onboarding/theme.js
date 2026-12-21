/**
 * theme.js — Break onboarding design tokens.
 * ─────────────────────────────────────────────────────────────────────────────
 * Lifted verbatim from the "Break Onboarding" handoff design (claude.ai/design)
 * so the onboarding flow matches the mockup exactly. The warm off-white palette
 * is intentionally distinct from the rest of the app's `globalStyles` — these
 * tokens are scoped to the first-run flow only.
 *
 * Colour reference (design source → token):
 *   #f4f3f1  screen background          → bg
 *   #1a1815  primary ink                → ink
 *   #161412  near-black (pills/icons)   → inkDeep
 *   #625e56  body copy                  → body   (design: #a4a09a)
 *   #6b675e  small uppercase labels     → label  (design: #9c988f)
 *   #6b675e  back / step counter        → faint  (design: #bdb9b1)
 *   #6c685f  disabled row text          → dim
 *   #fbfbfa  card surface               → card
 *   #eae8e4  card / divider border      → border
 *   #ececea  segmented track / off icon → track
 *   #ededeb  permission icon tile/chip  → tile
 *   #f0efed  reassurance card           → reassure
 *   #d2cfca  unchecked control border   → controlBorder
 *
 * body/label/faint are darker than the mockup on purpose: the original greys were
 * 1.8–2.5:1 on the background and hard to read; these clear WCAG AA (4.5:1).
 */

export const T = {
  bg: '#f4f3f1',
  ink: '#1a1815',
  inkDeep: '#161412',
  onInk: '#f6f4f1',
  iconOnInk: '#f4f3f1',
  body: '#625e56',
  label: '#6b675e',
  faint: '#6b675e',
  dim: '#6c685f',
  card: '#fbfbfa',
  border: '#eae8e4',
  track: '#ececea',
  tile: '#ededeb',
  reassure: '#f0efed',
  controlBorder: '#d2cfca',
  dotInactive: '#d6d3ce',
  accent: '#1a1815',
};
