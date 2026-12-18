import { useSyncExternalStore } from 'react'
import { currentTheme, saveTheme, subscribeTheme } from '../theme/theme'
import { Icon } from './Icon'

export function ThemeToggle() {
  // React re-draws every copy of this button when the theme changes, wherever it was changed
  const theme = useSyncExternalStore(subscribeTheme, currentTheme)
  const next = theme === 'dark' ? 'light' : 'dark'

  return (
    <button type="button" className="nav-item theme-toggle" aria-label={`Switch to ${next} mode`}
      onClick={() => saveTheme(next)}>
      <Icon name={next === 'dark' ? 'moon' : 'sun'} />
      <span>{next === 'dark' ? 'Dark mode' : 'Light mode'}</span>
    </button>
  )
}
