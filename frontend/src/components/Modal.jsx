import { useEffect, useRef } from 'react'

// A reusable popup built on the browser's own <dialog> element: it blocks the page behind it,
// keeps keyboard focus inside, and closes with the Esc key.
// busy = a request is running: the popup must not close then (its result would land on whatever is open next)
export function Modal({ title, onClose, busy = false, children }) {
  // useRef gives us direct access to the real DOM element
  const dialogRef = useRef(null)

  useEffect(() => {
    const dialog = dialogRef.current
    const opener = document.activeElement // e.g. the button that opened the popup
    if (!dialog.open) {
      dialog.showModal()
    }
    // when the popup goes away, give the keyboard back to the place the user came from
    return () => {
      dialog.close()
      if (opener?.isConnected) {
        opener.focus()
      }
    }
  }, [])

  // Some browsers close the dialog on a second Esc even if "cancel" was prevented, so stop the key itself.
  // We listen on the whole page: while saving, the focused button is disabled and focus can leave the popup.
  useEffect(() => {
    if (!busy) {
      return undefined
    }
    const stopEscape = (event) => {
      if (event.key === 'Escape') {
        event.preventDefault()
      }
    }
    document.addEventListener('keydown', stopEscape, true)
    return () => document.removeEventListener('keydown', stopEscape, true)
  }, [busy])

  function handleCancel(event) {
    event.preventDefault() // Esc key: let React (our state) close it
    if (!busy) {
      onClose()
    }
  }

  return (
    <dialog ref={dialogRef} className="modal" onCancel={handleCancel} aria-label={title}>
      <h3>{title}</h3>
      {/* "children" = whatever was written between <Modal> and </Modal> */}
      {children}
    </dialog>
  )
}
