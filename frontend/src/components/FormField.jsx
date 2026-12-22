import { useState } from 'react'
import { Icon } from './Icon'

// A reusable label + input + error message. The values it receives from its parent are "props".
// A password box also gets an "eye" button that shows or hides what was typed.
export function FormField({ label, name, error, type, ...inputProps }) {
  const [revealed, setRevealed] = useState(false) // a password always starts hidden
  const isPassword = type === 'password'
  const errorId = `${name}-error`
  // keep any description the caller gave, and add the error message to it
  const describedBy = [inputProps['aria-describedby'], error && errorId].filter(Boolean).join(' ')

  const input = (
    // {...inputProps} passes value, onChange... straight to the input
    <input id={name} name={name} type={isPassword && revealed ? 'text' : type}
      aria-invalid={Boolean(error)} {...inputProps} aria-describedby={describedBy || undefined}
      // while visible it is a text box: stop the browser from spell-checking or capitalising the password
      {...(isPassword && { spellCheck: false, autoCapitalize: 'none', autoCorrect: 'off' })} />
  )

  return (
    <div className="field">
      <label htmlFor={name}>{label}</label>
      {isPassword ? (
        <div className="password-box">
          {input}
          {/* type="button": without it, a button inside a form would SUBMIT the form */}
          <button type="button" className="reveal" onClick={() => setRevealed((value) => !value)}
            aria-label={`${revealed ? 'Hide' : 'Show'} ${label.toLowerCase()}`}>
            <Icon name={revealed ? 'eyeOff' : 'eye'} />
          </button>
        </div>
      ) : input}
      {error && <p className="field-error" id={errorId}>{error}</p>}
    </div>
  )
}
