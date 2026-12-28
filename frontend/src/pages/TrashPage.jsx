import { useEffect, useState } from 'react'
import { contactsApi } from '../api/contacts'
import { parseApiError } from '../api/errors'
import { Avatar } from '../components/Avatar'
import { ListSkeleton } from '../components/ListSkeleton'
import { useNow } from '../hooks/useNow'
import { useToast } from '../toast/useToast'

const KEEP_DAYS = 30
const DAY_MS = 24 * 60 * 60 * 1000

function daysLeft(restoreDeadline, now) {
  if (!restoreDeadline) return 0
  const remaining = (new Date(restoreDeadline).getTime() - now) / DAY_MS
  // Kept between 0 and 30: MySQL rounds the time to whole seconds, so "deleted at" can be a fraction
  // of a second in the future, which would otherwise show 31 days.
  return Math.min(KEEP_DAYS, Math.max(0, Math.ceil(remaining)))
}

export function TrashPage() {
  const showToast = useToast()
  const now = useNow()
  const [contacts, setContacts] = useState(null) // null = not loaded yet
  const [loadError, setLoadError] = useState('')
  const [message, setMessage] = useState('') // why a restore failed
  const [reloadCount, setReloadCount] = useState(0)
  const [pendingIds, setPendingIds] = useState(() => new Set())

  useEffect(() => {
    let ignore = false
    contactsApi.trash()
      .then((result) => {
        if (ignore) return
        setContacts(result)
        setLoadError('')
      })
      .catch((err) => {
        if (!ignore) setLoadError(parseApiError(err).message)
      })
    return () => {
      ignore = true
    }
  }, [reloadCount])

  async function handleRestore(id) {
    if (pendingIds.has(id)) return
    setPendingIds((prev) => new Set(prev).add(id))
    setMessage('')
    try {
      await contactsApi.restore(id)
      setContacts((prev) => (prev ? prev.filter((c) => c.id !== id) : prev))
      showToast('Contact restored')
    } catch (err) {
      setMessage(parseApiError(err).message)
    } finally {
      setPendingIds((prev) => {
        const next = new Set(prev)
        next.delete(id)
        return next
      })
    }
    setReloadCount((n) => n + 1)
  }

  return (
    <div className="page">
      <h1>Trash</h1>
      <p className="hint">Deleted contacts can be restored for {KEEP_DAYS} days, then they are removed for good.</p>
      {message && <p className="alert" role="alert">{message}</p>}
      {loadError && (
        <p className="alert" role="alert">
          {loadError}{' '}
          <button type="button" className="btn btn-small" onClick={() => {
            setLoadError('')
            setReloadCount((n) => n + 1)
          }}>Retry</button>
        </p>
      )}
      {!contacts && !loadError && <ListSkeleton rows={3} />}
      {contacts && contacts.length === 0 && !loadError && <p className="empty">The trash is empty.</p>}
      {contacts && contacts.length > 0 && (
        <ul className="trash-list">
          {contacts.map((c) => (
            <li key={c.id} className="trash-item">
              <Avatar firstName={c.firstName} lastName={c.lastName} />
              <span className="contact-info">
                <strong>{c.firstName} {c.lastName}</strong>
                <span className="contact-sub">{daysLeft(c.restoreDeadline, now)} day(s) left to restore</span>
              </span>
              <button type="button" className="btn btn-small" disabled={pendingIds.has(c.id)}
                onClick={() => handleRestore(c.id)}>
                {pendingIds.has(c.id) ? 'Restoring...' : 'Restore'}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
