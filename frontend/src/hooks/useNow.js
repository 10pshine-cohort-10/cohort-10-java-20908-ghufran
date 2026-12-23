import { useEffect, useState } from 'react'

// The current time, refreshed every minute and when the user comes back to the tab.
export function useNow(everyMs = 60000) {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    const update = () => setNow(Date.now())
    const timer = setInterval(update, everyMs)
    window.addEventListener('focus', update)
    return () => {
      clearInterval(timer)
      window.removeEventListener('focus', update)
    }
  }, [everyMs])

  return now
}
