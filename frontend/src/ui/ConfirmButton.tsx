import { useState } from 'react'
import { textButton } from './styles'

type Props = {
  /** What the button says before it is pressed, and what it does: "Delete". */
  action: string
  /** Says which one, for screen readers: "Delete Dinner". */
  label: string
  onConfirm: () => void
  pending?: boolean
}

/** Asks once more, in place, before doing something that affects the whole group. */
export function ConfirmButton({ action, label, onConfirm, pending = false }: Props) {
  const [asking, setAsking] = useState(false)

  if (!asking) {
    return (
      <button
        type="button"
        aria-label={label}
        onClick={() => setAsking(true)}
        disabled={pending}
        className={`${textButton} text-red-700`}
      >
        {action}
      </button>
    )
  }

  return (
    <span className="flex gap-3">
      <button
        type="button"
        onClick={() => {
          setAsking(false)
          onConfirm()
        }}
        className={`${textButton} font-medium text-red-700`}
      >
        Yes, {action.toLowerCase()}
      </button>
      <button type="button" onClick={() => setAsking(false)} className={textButton}>
        Keep
      </button>
    </span>
  )
}
