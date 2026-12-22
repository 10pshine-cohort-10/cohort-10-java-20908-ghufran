// Light / dark mode. The choice is a harmless per-browser preference, so localStorage is fine for it.
const KEY = 'cm_theme'

let chosen = null // the choice made during this visit (works even if storage is blocked)
const listeners = new Set() // everything on screen that shows the theme

export function subscribeTheme(listener) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

function readSaved() {
  try {
    return localStorage.getItem(KEY)
  } catch {
    return null // storage can be blocked (private mode)
  }
}

export function currentTheme() {
  const saved = chosen ?? readSaved()
  if (saved === 'light' || saved === 'dark') {
    return saved
  }
  // no choice yet: follow the operating system
  return globalThis.matchMedia?.('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
}

export function applyTheme(theme) {
  document.documentElement.dataset.theme = theme // CSS reads [data-theme="dark"]
}

export function saveTheme(theme) {
  chosen = theme
  applyTheme(theme)
  listeners.forEach((listener) => listener())
  try {
    localStorage.setItem(KEY, theme)
  } catch {
    // the theme still works for this visit
  }
}

// When no explicit choice is saved, keep the page and toggle in sync with OS theme changes.
const systemThemeQuery = globalThis.matchMedia?.('(prefers-color-scheme: dark)')
systemThemeQuery?.addEventListener?.('change', (event) => {
  if (chosen !== null) return
  const saved = readSaved()
  if (saved === 'light' || saved === 'dark') return
  applyTheme(event.matches ? 'dark' : 'light')
  listeners.forEach((listener) => listener())
})
// When another tab changes the saved theme, apply it here too and tell the toggle.
globalThis.addEventListener?.('storage', (event) => {
  if (event.key !== KEY) return
  if (chosen !== null) return // keep the choice made during this visit
  applyTheme(currentTheme())
  listeners.forEach((listener) => listener())
})
